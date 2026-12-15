// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import gasho.core.protocol.DeviceKind
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.close
import io.ktor.utils.io.writeStringUtf8
import kotlinx.io.IOException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class GashoApiTest {
    private val server = GashoServer.parse("100.64.0.1:7740")!!
    private val requests = mutableListOf<HttpRequestData>()

    private fun api(cookie: String? = "d1.secret", answer: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData): GashoApi {
        val engine = MockEngine { request ->
            requests += request
            answer(request)
        }
        return GashoApi(HttpClient(engine) { expectSuccess = false }, server, cookie)
    }

    private fun MockRequestHandleScope.json(text: String, status: HttpStatusCode = HttpStatusCode.OK, vararg headers: Pair<String, List<String>>) =
        respond(text, status, headersOf(HttpHeaders.ContentType to listOf("application/json"), *headers))

    @Test
    fun 登録した端末を_Cookie_を付けて読む() = runTest {
        val me = api { json("""{"id":"d1","kind":"browser","name":"iPhone","createdAt":1,"current":true}""") }.me()

        assertEquals("iPhone", me?.name)
        assertEquals("http://100.64.0.1:7740/api/me", requests.single().url.toString())
        assertEquals("gasho_device=d1.secret", requests.single().headers[HttpHeaders.Cookie])
        assertNull(requests.single().headers[HttpHeaders.Origin])
    }

    @Test
    fun 登録されていなければ_null() = runTest {
        assertNull(api(cookie = null) { json("""{"error":"not registered"}""", HttpStatusCode.Unauthorized) }.me())
    }

    @Test
    fun ほかのエラーは例外にする() = runTest {
        val e = assertFailsWith<ApiException> { api { json("""{"error":"boom"}""", HttpStatusCode.InternalServerError) }.me() }

        assertEquals(500, e.status)
        assertEquals("エラー（500）：boom", apiErrorText(e))
    }

    @Test
    fun 登録のコードを_JSON_で送り_返った_Cookie_を登録にする() = runTest {
        val paired = api(cookie = null) {
            json(
                """{"deviceId":"d9","name":"iPhone"}""",
                HttpStatusCode.OK,
                HttpHeaders.SetCookie to listOf("gasho_device=d9.abc; Path=/; HttpOnly; SameSite=Strict; Max-Age=31536000"),
            )
        }.pair("ABCD-1234", "iPhone")

        assertEquals(Registration(server, "d9.abc"), paired.registration)
        assertEquals("d9", paired.response.deviceId)
        val request = requests.single()
        assertEquals("application/json", request.body.contentType.toString())
        assertEquals("""{"code":"ABCD-1234","kind":"browser","name":"iPhone"}""", request.body.toByteArray().decodeToString())
        assertNull(request.headers[HttpHeaders.Cookie])
    }

    @Test
    fun 正しくないコードを画面の言葉にする() = runTest {
        val e = assertFailsWith<ApiException> {
            api(cookie = null) { json("""{"error":"invalid or expired code"}""", HttpStatusCode.BadRequest) }.pair("x", "iPhone")
        }

        assertEquals("コードが正しくないか、使用済みか、期限が切れています。", apiErrorText(e))
        assertEquals("試行が多すぎます。数分待ってから、もう一度入力してください。", apiErrorText(ApiException(429, "too many")))
        assertEquals("この端末は登録されていません。", apiErrorText(ApiException(401, "unauthorized")))
        assertEquals("Gasho サーバーにつながりません。", apiErrorText(IllegalStateException("refused")))
    }

    /**
     * Gasho.Web 317c3ad: 本文を最後まで読めなかった答えを空の答え（`{}`）にすると、端末の画面が一覧の代わりにそれを並べようとして
     * 画面全体が消えた。途中で切れた本文も、形の違う本文も、答えにせず失敗にして、画面は失敗の文を出す。
     */
    @Test
    fun 答えの本文が途中で切れたり形が違ったりしたら_答えにせず失敗にする() = runTest {
        val cut = api {
            val body = ByteChannel()
            body.writeStringUtf8("""[{"id":"d1","kind":"browser","name":"iPh""")
            body.close(IOException("connection reset"))
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType to listOf("application/json")))
        }
        val e = assertFailsWith<IOException> { cut.listDevices() }
        assertEquals("Gasho サーバーにつながりません。", apiErrorText(e))

        for (body in listOf("{}", "<html>Bad Gateway</html>", """[{"id":"d1"}]""")) {
            assertFailsWith<Exception>(body) { api { json(body) }.listDevices() }
        }
    }

    @Test
    fun 状態を変える呼び出しは中身が無くても_JSON_で送る() = runTest {
        api { json("{}") }.unregisterThisDevice()

        val request = requests.single()
        assertEquals("/api/logout", request.url.encodedPath)
        assertEquals("application/json", request.body.contentType.toString())
        assertEquals("{}", request.body.toByteArray().decodeToString())
    }

    @Test
    fun 登録を保存先の文字にして読み戻す() {
        val registration = Registration(server, "d1.secret")

        assertEquals(registration, Registration.decode(registration.encode()))
        assertNull(Registration.decode("壊れた値"))
        assertEquals(DeviceKind.Browser.value, "browser")
    }
}
