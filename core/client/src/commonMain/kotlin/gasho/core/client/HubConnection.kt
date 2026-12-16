// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import gasho.core.protocol.ClientFeature
import gasho.core.protocol.ClientToHub
import gasho.core.protocol.CommandResult
import gasho.core.protocol.DeviceInfo
import gasho.core.protocol.GashoJson
import gasho.core.protocol.HubToClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

/** Gasho サーバーとつなぐときの時間（Web の `lib/store.ts` と同じ）。 */
data class HubTiming(
    /** つなぎ直すまでの待ち。最初はこれで、失敗するたびに倍にする。 */
    val firstBackoff: Duration = 1.seconds,
    val maxBackoff: Duration = 15.seconds,
    /** これだけ待っても開かない WebSocket は閉じて、つなぎ直す。 */
    val openTimeout: Duration = 10.seconds,
    /** 前に出ているあいだ、これごとに `ping` を送る。 */
    val pingInterval: Duration = 25.seconds,
    /** `ping` のあと、これだけ何も届かなければ切ってつなぎ直す。 */
    val pongTimeout: Duration = 8.seconds,
    /** Gasho サーバーにつながらないとき、登録を確かめ直すまでの待ち。 */
    val unreachableRetry: Duration = 5.seconds,
)

/** 登録を確かめた結果（Web の `AuthState`）。 */
sealed interface HubAuth {
    data object Checking : HubAuth

    data class Registered(val me: DeviceInfo) : HubAuth

    data object Unregistered : HubAuth

    data object Unreachable : HubAuth
}

/** [HubConnection] が知らせること。どれも [HubConnection] の scope の上で、起きた順に呼ぶ。 */
interface HubListener {
    fun onAuth(auth: HubAuth)

    fun onConnected(connected: Boolean)

    /** つながるたびに（つなぎ直したときも）呼ぶ。切れる直前に頼んだものは失われているので、頼み直す。 */
    fun onOpen()

    fun onMessage(message: HubToClient)

    /** Gasho サーバーが 4401 で閉じた。この端末の登録は取り消されている。 */
    fun onUnregistered()
}

/** 頼んだことの答え。[unknown] は、答えの前に接続が切れたので、したかどうか分からないとき（Web の `SentResult`）。 */
data class SentResult(val result: CommandResult, val unknown: Boolean = false) {
    val ok: Boolean get() = result.ok
    val error: String? get() = result.error

    companion object {
        val notConnected = SentResult(CommandResult(ok = false, error = "Gasho サーバーにつながっていません。"))
        val noAnswer = SentResult(CommandResult(ok = false, error = "応答がありませんでした。"))
        val lost = SentResult(CommandResult(ok = false, error = "Gasho サーバーとの接続が切れたので、結果が分かりません。"), unknown = true)
    }
}

/**
 * 登録した端末として Gasho サーバーとつなぐ（Web の `lib/store.ts` の接続の部分）。`GET /api/me` で登録を確かめ、
 * `/ws/client` につなぎ、切れたらつなぎ直す。届いたメッセージは [HubListener] に渡す。
 *
 * 状態は [scope] の上でだけ変える。[scope] は 1 本の thread で動かす（アプリでは画面の thread、テストでは test の dispatcher）。
 * [request] も [scope] の上で呼ぶ。届いた JSON は [decodeContext] で読む（大きな会話を画面の thread で読まないため）。
 */
class HubConnection(
    private val registration: Registration,
    private val transport: HubTransport,
    private val scope: CoroutineScope,
    private val listener: HubListener,
    private val timing: HubTiming = HubTiming(),
    private val decodeContext: CoroutineContext = EmptyCoroutineContext,
    private val clock: Clock = Clock.System,
) {
    /** 1 回のつなぎ方。開くまでは [socket] が無い。 */
    private class Attempt {
        var socket: HubSocket? = null
        var job: Job? = null
    }

    private class Retry(val run: () -> Unit, val job: Job)

    private var current: Attempt? = null
    private var backoff = timing.firstBackoff
    private var retry: Retry? = null
    private var heartbeat = false
    private var pongTimer: Job? = null
    private var pinging: Job? = null
    private var visible = true
    private var stopped = false
    private val waits = LinkedHashMap<String, CompletableDeferred<SentResult>>()

    /** 登録を確かめ、登録されていればつなぐ。 */
    fun start() {
        stopped = false
        if (pinging == null) {
            pinging = scope.launch {
                while (true) {
                    delay(timing.pingInterval)
                    if (visible) checkAlive()
                }
            }
        }
        scope.launch { check() }
    }

    /** つなぐのをやめ、答えを待っている要求を終える。 */
    fun stop() {
        stopped = true
        cancelRetry()
        pinging?.cancel()
        pinging = null
        heard()
        val attempt = current
        current = null
        attempt?.job?.cancel()
        attempt?.socket?.close()
        endWaits()
    }

    /**
     * 画面が見えているか。見えたら、つなぎ直しを待たずにすぐ試す（スマホは裏に回ったアプリの接続をよく切る）。
     * Gasho サーバーには `presence` で知らせる（Web と同じ）。
     */
    fun setVisible(visible: Boolean) {
        this.visible = visible
        send(ClientToHub.Presence(visible))
        if (visible) retryNow()
    }

    /** つなぎ直しを待っていれば、すぐ試す。つながっていれば、まだ生きているかを確かめる（ネットワークが戻ったときにも呼ぶ）。 */
    fun retryNow() {
        if (!visible || stopped) return
        val waiting = retry
        if (waiting == null) {
            checkAlive()
            return
        }
        cancelRetry()
        backoff = timing.firstBackoff
        waiting.run()
    }

    /** 送る。つながっていなければ false。 */
    fun send(message: ClientToHub): Boolean {
        val socket = current?.socket ?: return false
        return socket.send(GashoJson.encodeToString(ClientToHub.serializer(), message))
    }

    /**
     * `requestId` を付けて送り、`command.result`・`server.result`・`plugin.result` の答えを待つ。
     * つながっていない、[timeout] までに答えが無い、答えの前に切れた、のどれかなら、その [SentResult] を返す。
     */
    suspend fun request(timeout: Duration, make: (requestId: String) -> ClientToHub): SentResult {
        val id = requestId()
        val wait = CompletableDeferred<SentResult>()
        waits[id] = wait
        if (!send(make(id))) {
            waits.remove(id)
            return SentResult.notConnected
        }
        return withTimeoutOrNull(timeout) { wait.await() } ?: run {
            waits.remove(id)
            SentResult.noAnswer
        }
    }

    private suspend fun check() {
        listener.onAuth(HubAuth.Checking)
        val me = try {
            transport.api(registration.server, registration.cookie).me()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            listener.onAuth(HubAuth.Unreachable)
            if (!stopped) retryLater(timing.unreachableRetry) { scope.launch { check() } }
            return
        }
        if (stopped) return
        if (me == null) {
            listener.onAuth(HubAuth.Unregistered)
            return
        }
        listener.onAuth(HubAuth.Registered(me))
        if (current == null) connect()
    }

    private fun connect() {
        if (current != null || stopped) return
        val attempt = Attempt()
        current = attempt
        heartbeat = false
        heard()
        attempt.job = scope.launch { run(attempt) }
    }

    private suspend fun run(attempt: Attempt) {
        val socket = try {
            withTimeoutOrNull(timing.openTimeout) { transport.open(registration) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        if (current !== attempt) {
            socket?.close()
            return
        }
        if (socket == null) {
            closed(attempt, code = null)
            return
        }
        attempt.socket = socket
        backoff = timing.firstBackoff
        listener.onConnected(true)
        send(ClientToHub.Presence(visible))
        // 会話を頼む前に（Gasho サーバーは順に受ける）。`machine.sessions` を言うと、セッションが変わるたびに machine 全体の
        // 代わりに変わったセッションだけが届く。知っている Beta 機能を言うと、`beta` が届く。
        send(ClientToHub.Features(features = listOf(ClientFeature.MachineSessions), beta = BETA_FEATURES))
        listener.onOpen()
        for (text in socket.incoming) {
            if (current !== attempt) return
            heard()
            val message = withContext(decodeContext) {
                runCatching { GashoJson.decodeFromString(HubToClient.serializer(), text) }.getOrNull()
            } ?: continue
            handle(message)
        }
        closed(attempt, socket.closeCode.await())
    }

    private fun handle(message: HubToClient) {
        when (message) {
            is HubToClient.Snapshot -> heartbeat = message.heartbeat == true
            is HubToClient.CommandResult -> waits.remove(message.requestId)?.complete(SentResult(message.result))
            is HubToClient.ServerResult -> waits.remove(message.requestId)?.complete(SentResult(message.result))
            is HubToClient.PluginResult -> waits.remove(message.requestId)?.complete(SentResult(message.result))
            else -> Unit
        }
        listener.onMessage(message)
    }

    private fun closed(attempt: Attempt, code: Int?) {
        if (current !== attempt) return
        current = null
        heartbeat = false
        heard()
        endWaits()
        if (code == CLOSE_UNAUTHORIZED) {
            stop()
            listener.onUnregistered()
            return
        }
        listener.onConnected(false)
        retryLater(backoff) { connect() }
        backoff = minOf(backoff * 2, timing.maxBackoff)
    }

    /**
     * `ping` を送り、[HubTiming.pongTimeout] までに何も届かなければ、切ってすぐつなぎ直す。
     * 切れた接続は、そう言わないことがある（閉じたノートパソコン、裏に回したアプリ、変わったネットワーク）。
     */
    private fun checkAlive() {
        val attempt = current ?: return
        val socket = attempt.socket ?: return
        if (!heartbeat || pongTimer != null) return
        pongTimer = scope.launch {
            delay(timing.pongTimeout)
            pongTimer = null
            if (current === attempt) dropped(attempt)
        }
        socket.send(GashoJson.encodeToString(ClientToHub.serializer(), ClientToHub.Ping))
    }

    private fun heard() {
        pongTimer?.cancel()
        pongTimer = null
    }

    /** 答えない接続を捨てて、すぐつなぎ直す（閉じるのに時間がかかることがあるので待たない）。 */
    private fun dropped(attempt: Attempt) {
        attempt.job?.cancel()
        attempt.socket?.close()
        if (current !== attempt) return
        current = null
        heartbeat = false
        heard()
        endWaits()
        listener.onConnected(false)
        backoff = timing.firstBackoff
        connect()
    }

    private fun retryLater(after: Duration, run: () -> Unit) {
        cancelRetry()
        lateinit var job: Job
        job = scope.launch {
            delay(after)
            if (retry?.job === job) retry = null
            run()
        }
        retry = Retry(run, job)
    }

    private fun cancelRetry() {
        retry?.job?.cancel()
        retry = null
    }

    /** 接続が切れたら、答えを待つのをやめる（Gasho サーバーは、要求が来た接続で答え、接続と一緒に忘れる）。 */
    private fun endWaits() {
        val done = waits.values.toList()
        waits.clear()
        for (wait in done) wait.complete(SentResult.lost)
    }

    /** Web と同じ形の id（時刻と 8 文字の乱数、36 進）。 */
    private fun requestId(): String = buildString {
        append(clock.now().toEpochMilliseconds().toString(36))
        append('-')
        repeat(8) { append(BASE36[Random.nextInt(36)]) }
    }

    private companion object {
        /** この端末が登録されていない（取り消された）ときに、Gasho サーバーが WebSocket を閉じる番号。 */
        const val CLOSE_UNAUTHORIZED = 4401
        const val BASE36 = "0123456789abcdefghijklmnopqrstuvwxyz"
    }
}
