// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail
import kotlin.time.Duration.Companion.seconds
import io.ktor.server.websocket.WebSockets as ServerWebSockets

/**
 * target の本物の engine（デスクトップは OkHttp、iOS は Darwin）で、Ktor のサーバーを相手に、Cookie と WebSocket を確かめる。
 * アプリは Cookie を自分で付けるので、engine が `Set-Cookie` を覚えて付け足すと、別の登録の Cookie が混ざる。
 */
class RealEngineTest {
    @Test
    fun Cookie_は付けたものだけを送り_WebSocket_の閉じた番号を受け取る() = runTest {
        withContext(Dispatchers.Default) { check() }
    }

    /** [block] を待つ。終わらなければ、どの待ちで止まったかを書いて落とす。 */
    private suspend fun <T> step(what: String, block: suspend () -> T): T =
        try {
            withTimeout(STEP) { block() }
        } catch (_: TimeoutCancellationException) {
            fail("${what}を $STEP 待っても終わらなかった")
        }

    private suspend fun check() {
        val cookies = Channel<Pair<String, String?>>(Channel.UNLIMITED)
        val hub = embeddedServer(CIO, port = 0, host = "127.0.0.1") {
            install(ServerWebSockets)
            routing {
                post("/api/pair") {
                    call.response.header(HttpHeaders.SetCookie, "gasho_device=d9.abc; Path=/; HttpOnly; SameSite=Strict; Max-Age=31536000")
                    call.respondText("""{"deviceId":"d9","name":"iPhone"}""", ContentType.Application.Json, HttpStatusCode.Created)
                }
                get("/api/me") {
                    cookies.send("me" to call.request.headers[HttpHeaders.Cookie])
                    call.respondText("""{"id":"d9","kind":"browser","name":"iPhone","createdAt":1}""", ContentType.Application.Json)
                }
                webSocket("/ws/client") {
                    cookies.send("ws" to call.request.headers[HttpHeaders.Cookie])
                    send(Frame.Text("""{"type":"pong"}"""))
                    close(CloseReason(4401, "unregistered"))
                }
            }
        }
        hub.startSuspend(wait = false)
        val http = gashoHttpClient()
        try {
            val server = GashoServer.parse("http://127.0.0.1:${hub.engine.resolvedConnectors().first().port}")!!

            val paired = step("登録") { GashoApi(http, server, cookie = null).pair("ABCD-1234", "iPhone") }
            assertEquals("d9.abc", paired.registration.cookie)

            step("登録の Cookie で /api/me") { GashoApi(http, server, "d9.abc").me() }
            assertEquals("me" to "gasho_device=d9.abc", cookies.receive())
            // 別の登録に替えても、前に受け取った Cookie を送らない。
            step("別の Cookie で /api/me") { GashoApi(http, server, "d1.other").me() }
            assertEquals("me" to "gasho_device=d1.other", cookies.receive())
            step("Cookie 無しで /api/me") { GashoApi(http, server, cookie = null).me() }
            assertEquals("me" to null, cookies.receive())

            // 閉じた番号を読みそこなうのは、まれな順番のときだけなので、何回か開いて確かめる。
            repeat(20) { i ->
                val n = "${i + 1} 本目の WebSocket"
                val socket = step("$n を開く所") { KtorHubTransport(http).open(Registration(server, "d1.other")) }
                try {
                    assertEquals("ws" to "gasho_device=d1.other", step("$n の Cookie") { cookies.receive() })
                    assertEquals("""{"type":"pong"}""", step("$n の文字") { socket.incoming.receive() })
                    assertEquals(4401, step("$n の閉じた番号") { socket.closeCode.await() })
                } finally {
                    // 開いたままだと、サーバーを止めるときに、この接続が終わるのを待つ。
                    socket.close()
                }
            }
        } finally {
            http.close()
            step("偽のサーバーを止める所") { hub.stopSuspend(gracePeriodMillis = 0, timeoutMillis = 1000) }
        }
    }

    private companion object {
        val STEP = 10.seconds
    }
}
