package gasho.core.client

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.launch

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

/** Ktor で話す。WebSocket には Cookie `gasho_device` を付け、`Origin` は付けない（docs/decisions.md）。 */
class KtorHubTransport(private val http: HttpClient) : HubTransport {
    override fun api(server: GashoServer, cookie: String?): HubApi = GashoApi(http, server, cookie)

    override suspend fun open(registration: Registration): HubSocket {
        val session = http.webSocketSession(registration.server.webSocket().toString()) {
            header(HttpHeaders.Cookie, "${Registration.COOKIE_NAME}=${registration.cookie}")
        }
        val incoming = Channel<String>(Channel.UNLIMITED)
        val closeCode = CompletableDeferred<Int?>()
        session.launch {
            try {
                for (frame in session.incoming) if (frame is Frame.Text) incoming.send(frame.readText())
            } finally {
                closeCode.complete(runCatching { session.closeReason.await()?.code?.toInt() }.getOrNull())
                incoming.close()
            }
        }
        return object : HubSocket {
            override val incoming: ReceiveChannel<String> = incoming
            override val closeCode: Deferred<Int?> = closeCode

            override fun send(text: String): Boolean = session.outgoing.trySend(Frame.Text(text)).isSuccess

            override fun close() = session.cancel()
        }
    }
}
