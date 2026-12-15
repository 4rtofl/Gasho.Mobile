// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteChannel
import io.ktor.utils.io.close
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.test.runTest
import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.readByteArray
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class MediaDownloadTest {
    private val url = "http://100.64.0.1:7740/media/m-1/s-1?path=%2Ftmp%2Fout%2Freport.zip"
    private val requests = mutableListOf<HttpRequestData>()
    private val folder = Path(SystemTemporaryDirectory, "gasho-media-test-${Random.nextLong().toULong()}").also { SystemFileSystem.createDirectories(it) }
    private val into = Path(folder, "report.zip")

    @AfterTest
    fun cleanUp() {
        if (SystemFileSystem.exists(into)) SystemFileSystem.delete(into)
        SystemFileSystem.delete(folder, mustExist = false)
    }

    private fun http(answer: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) = HttpClient(
        MockEngine { request ->
            requests += request
            answer(request)
        },
    ) { expectSuccess = false }

    private fun written(): ByteArray = SystemFileSystem.source(into).buffered().use { it.readByteArray() }

    @Test
    fun ファイルを_Cookie_を付けて読み_中身をそのまま書く() = runTest {
        // 読む単位（64 KiB）より大きく、すべてのバイトの値を含む中身。
        val bytes = Random(17).nextBytes(300_000)
        val http = http { respond(bytes, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/octet-stream")) }

        val type = downloadMedia(http, url, "d1.secret", into)

        assertContentEquals(bytes, written())
        assertEquals("application/octet-stream", type)
        assertEquals(url, requests.single().url.toString())
        assertEquals("gasho_device=d1.secret", requests.single().headers[HttpHeaders.Cookie])
    }

    @Test
    fun 種類の引数は除き_無ければ_null() = runTest {
        assertEquals("text/csv", downloadMedia(http { respond("a,b\n", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "text/csv; charset=utf-8")) }, url, null, into))
        assertNull(requests.last().headers[HttpHeaders.Cookie], "Cookie が無ければ付けない")
        assertNull(downloadMedia(http { respond("x", HttpStatusCode.OK) }, url, null, into))
        assertContentEquals("x".encodeToByteArray(), written(), "前のファイルは書き直す")
    }

    @Test
    fun 断られたら_理由の文で失敗し_ファイルを作らない() = runTest {
        val refused = http {
            respond("この会話で Claude が送ったファイルではありません。\n", HttpStatusCode.NotFound, headersOf(HttpHeaders.ContentType, "text/plain; charset=utf-8"))
        }
        val e = assertFailsWith<ApiException> { downloadMedia(refused, url, "d1.secret", into) }
        assertEquals(404, e.status)
        assertEquals("この会話で Claude が送ったファイルではありません。", e.message)
        assertFalse(SystemFileSystem.exists(into))

        val empty = assertFailsWith<ApiException> { downloadMedia(http { respond("", HttpStatusCode.BadGateway) }, url, null, into) }
        assertEquals("Bad Gateway", empty.message, "本文が無ければ、状態の説明")
    }

    @Test
    fun 途中で切れたら失敗にし_書きかけを消す() = runTest {
        val cut = http {
            val body = ByteChannel()
            body.writeFully(ByteArray(100_000) { it.toByte() })
            body.close(IOException("connection reset"))
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "video/mp4"))
        }
        assertFailsWith<IOException> { downloadMedia(cut, url, null, into) }
        assertFalse(SystemFileSystem.exists(into))
    }

    /**
     * 読み手が中身を読み終えて、次を待つ前に切れたとき。ktor-io の readAvailable は、理由つきで閉じた channel に、理由を投げずに
     * 終わり（-1）を返す。Android の CI で、上のテストがこの順になり、切れたのに取れたことになった（JVM の MockEngine は答えの
     * 中身を別の channel に写すので、この順を外から作れない。読んで書く所を直に確かめる）。
     */
    @Test
    fun 読み終えたあとに切れても失敗にする() = runTest {
        for (size in listOf(0, 1_000, 100_000)) {
            val body = ByteChannel()
            body.writeFully(ByteArray(size) { it.toByte() })
            body.close(IOException("connection reset"))
            val written = Buffer()
            assertFailsWith<IOException>("$size バイトのあとに切れた") { body.copyAllTo(written) }
        }
    }

    @Test
    fun ふつうに閉じたら全部を書く() = runTest {
        val bytes = Random(5).nextBytes(150_000)
        val body = ByteChannel()
        body.writeFully(bytes)
        body.close()
        val written = Buffer()
        body.copyAllTo(written)
        assertContentEquals(bytes, written.readByteArray())
    }
}
