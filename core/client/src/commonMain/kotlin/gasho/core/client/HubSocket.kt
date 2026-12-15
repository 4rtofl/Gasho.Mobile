// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** `/ws/client` の 1 本の WebSocket。アプリでは [KtorHubSockets] が、テストでは偽の hub が作る。 */
interface HubSocket {
    /** 届いた文字。閉じたら終わる。 */
    val incoming: ReceiveChannel<String>

    /** 閉じたときの番号（4401 など）。番号の無い切れ方は null。[incoming] が終わったあとに決まる。 */
    val closeCode: Deferred<Int?>

    /** 送る。開いていなければ false。 */
    fun send(text: String): Boolean

    /** こちらから閉じる。 */
    fun close()
}

/**
 * Gasho サーバーと話す道具: `/api/…` と `/ws/client`。アプリでは [KtorHubTransport]、テストでは偽の hub（core/testing の FakeHub）。
 */
interface HubTransport {
    /** [server] の `/api/…`。[cookie] があれば付ける。 */
    fun api(server: GashoServer, cookie: String?): HubApi

    /** `/ws/client` を開く。開けなければ例外を出す。 */
    suspend fun open(registration: Registration): HubSocket
}

/** 届いた文字が終わってから、閉じた番号を待つ長さ。Ktor の OkHttp は、握手の答えが 401 のときは、番号を入れずに終える。 */
private val CLOSE_REASON_WAIT = 5.seconds

/** Ktor で話す。WebSocket には Cookie `gasho_device` を付け、`Origin` は付けない（docs/decisions.md）。 */
class KtorHubTransport(private val http: HttpClient) : HubTransport {
    override fun api(server: GashoServer, cookie: String?): HubApi = GashoApi(http, server, cookie)

    override suspend fun open(registration: Registration): HubSocket {
        val session = http.webSocketSession(registration.server.webSocket().toString()) {
            header(HttpHeaders.Cookie, "${Registration.COOKIE_NAME}=${registration.cookie}")
        }
        val incoming = Channel<String>(Channel.UNLIMITED)
        val closeCode = CompletableDeferred<Int?>()
        // 読む処理は session の coroutine の外で動かす。Ktor は、閉じる返事を送ると呼び出しを終えて session の coroutine を止めるので、
        // その中で読むと、OkHttp が閉じた番号を入れる前に止まり、4401 を読めないことがある。番号は、届いた文字が終わる前に入る。
        val reader = CoroutineScope(Dispatchers.Default).launch {
            try {
                for (frame in session.incoming) if (frame is Frame.Text) incoming.send(frame.readText())
            } finally {
                val reason = runCatching { withTimeoutOrNull(CLOSE_REASON_WAIT) { session.closeReason.await() } }.getOrNull()
                closeCode.complete(reason?.code?.toInt())
                incoming.close()
            }
        }
        return object : HubSocket {
            override val incoming: ReceiveChannel<String> = incoming
            override val closeCode: Deferred<Int?> = closeCode

            override fun send(text: String): Boolean = session.outgoing.trySend(Frame.Text(text)).isSuccess

            override fun close() {
                reader.cancel()
                session.cancel()
            }
        }
    }
}
