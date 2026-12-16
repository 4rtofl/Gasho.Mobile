// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.testing

import gasho.core.client.ApiException
import gasho.core.client.GashoServer
import gasho.core.client.HubApi
import gasho.core.client.HubSocket
import gasho.core.client.HubTransport
import gasho.core.client.Registration
import gasho.core.protocol.ClientToHub
import gasho.core.protocol.CommandResult
import gasho.core.protocol.DeviceInfo
import gasho.core.protocol.DeviceKind
import gasho.core.protocol.GashoJson
import gasho.core.protocol.HubToClient
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.PairResponse
import gasho.core.protocol.PairingCode
import gasho.core.protocol.RcMode
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel

/**
 * Gasho サーバーの偽物（Web の `apps/web/test/hub.ts` と同じ役）。`/api/…` と `/ws/client` の相手をし、
 * アプリの `HubConnection` と `AppStore` は本物が動く。テストは、Gasho サーバーが言うことを [say] で流し、
 * アプリが送ったものを [sent] で読み、[drop]・[close] で接続を切る。
 *
 * 時間は進めない。テストは `runTest` の `backgroundScope` で `AppStore` を動かし、`runCurrent`・`advanceTimeBy` で進める。
 */
class FakeHub(val server: GashoServer = GashoServer.parse("http://hub.test:7740")!!) : HubTransport {
    /** `GET /api/me` の答え。null なら 401（この端末は登録されていない）。 */
    var me: DeviceInfo? = device("d1", "iPhone")

    /** false なら `/api/…` も `/ws/client` もつながらない。 */
    var reachable: Boolean = true

    /** false なら `/ws/client` が開くのを待たせたままにする（開くまでの時間切れを見る）。 */
    var answersOpen: Boolean = true

    /** 登録のコード。これで `POST /api/pair` すると、[cookie] を返す。 */
    var pairingCode: String = "ABCD-1234"

    /** `POST /api/pairing-codes` が返すコードの期限（エポックからのミリ秒）。 */
    var pairingCodeExpiresAt: Long = 0

    /** 登録した端末の Cookie の値。ほかの値で来た `/api/me` は 401 にする。 */
    var cookie: String = "d1.secret"

    var devices: List<DeviceInfo> = listOf(device("d1", "iPhone", current = true))

    /** null でなければ、`GET /api/devices` はこれを投げる（答えの本文が途中で切れた、形が違った）。 */
    var devicesError: Exception? = null

    /** `/api/…` を呼ばれた順（`GET /api/me` など）。 */
    val calls: MutableList<String> = mutableListOf()

    /** 開いた WebSocket（古い順）。 */
    val sockets: MutableList<FakeSocket> = mutableListOf()

    /** `/ws/client` を開こうとした回数（開けなかった回も数える）。 */
    var openAttempts: Int = 0
        private set

    /** アプリが送ったもの（どの WebSocket でも、送った順）。 */
    val sent: MutableList<ClientToHub> = mutableListOf()

    /**
     * 頼まれたものに、送られたときにすぐ答える（[answer] と同じ形で）。null を返したものには答えない。答えを待つ場所は
     * 送る前にできているので、すぐ答えても取りこぼさない。
     */
    var answers: ((ClientToHub) -> CommandResult?)? = null

    /** アプリが送った、working server への操作。 */
    fun commands(): List<ClientToHub.Command> = sent.filterIsInstance<ClientToHub.Command>()

    /** 今開いている WebSocket。 */
    val socket: FakeSocket? get() = sockets.lastOrNull()?.takeIf { it.open }

    /** Gasho サーバーとして言う（今開いている WebSocket に）。 */
    fun say(message: HubToClient) {
        val socket = checkNotNull(socket) { "開いている WebSocket がありません" }
        socket.deliver(GashoJson.encodeToString(HubToClient.serializer(), message))
    }

    /** JSON をそのまま言う（知らない `type` などを流す）。 */
    fun sayRaw(json: String) {
        checkNotNull(socket) { "開いている WebSocket がありません" }.deliver(json)
    }

    /**
     * Gasho サーバーとして、頼まれたことに答える。working server への操作は `command.result`、プラグインの操作は
     * `plugin.result`、Gasho サーバー自身への頼みは `server.result` で。[request] を省くと、最後に頼まれたものに。
     */
    fun answer(result: CommandResult, request: ClientToHub? = null) {
        val asked = request ?: sent.lastOrNull { requestIdOf(it) != null } ?: error("答える頼みがありません")
        val id = requestIdOf(asked) ?: error("requestId の無いものには答えられません: $asked")
        say(
            when (asked) {
                is ClientToHub.Command -> HubToClient.CommandResult(id, asked.machine, result)
                is ClientToHub.Plugin -> HubToClient.PluginResult(id, result)
                else -> HubToClient.ServerResult(id, result)
            },
        )
    }

    /** 番号の無い切れ方で、今の WebSocket を切る（ネットワークが切れたとき）。 */
    fun drop() {
        socket?.closeWith(null)
    }

    /** Gasho サーバーとして、今の WebSocket を [code] で閉じる（4401 は登録の取り消し）。 */
    fun close(code: Int) {
        socket?.closeWith(code)
    }

    override fun api(server: GashoServer, cookie: String?): HubApi = FakeApi(server, cookie)

    override suspend fun open(registration: Registration): HubSocket {
        check(registration.server == server) { "${registration.server} は、この偽の hub（$server）ではありません" }
        openAttempts++
        if (!reachable) throw IllegalStateException("Gasho サーバーにつながりません")
        if (!answersOpen) awaitCancellation()
        return FakeSocket(registration).also { sockets += it }
    }

    private fun requestIdOf(message: ClientToHub): String? = when (message) {
        is ClientToHub.Command -> message.requestId
        is ClientToHub.Plugin -> message.requestId
        is ClientToHub.HubUpdate -> message.requestId
        is ClientToHub.DefaultAgentSet -> message.requestId
        is ClientToHub.DefaultEffortSet -> message.requestId
        is ClientToHub.DefaultModelSet -> message.requestId
        is ClientToHub.WorktreeName -> message.requestId
        is ClientToHub.PluginRequest -> message.requestId
        is ClientToHub.SenjuPolicySet -> message.requestId
        else -> null
    }

    private inner class FakeApi(private val server: GashoServer, private val cookie: String?) : HubApi {
        private fun call(name: String) {
            calls += name
            if (!reachable) throw IllegalStateException("Gasho サーバーにつながりません")
        }

        private fun registered(): DeviceInfo {
            if (cookie != this@FakeHub.cookie) throw ApiException(401, "unauthorized")
            return me ?: throw ApiException(401, "unauthorized")
        }

        override suspend fun me(): DeviceInfo? {
            call("GET /api/me")
            return if (cookie == this@FakeHub.cookie) me else null
        }

        override suspend fun pair(code: String, name: String): HubApi.Paired {
            call("POST /api/pair")
            if (code != pairingCode) throw ApiException(400, "invalid or expired code")
            val device = device(this@FakeHub.cookie.substringBefore('.'), name)
            me = device
            return HubApi.Paired(PairResponse(device.id, name), Registration(server, this@FakeHub.cookie))
        }

        override suspend fun listDevices(): List<DeviceInfo> {
            call("GET /api/devices")
            registered()
            devicesError?.let { throw it }
            return devices
        }

        override suspend fun createPairingCode(): PairingCode {
            call("POST /api/pairing-codes")
            registered()
            return PairingCode(pairingCode, expiresAt = pairingCodeExpiresAt)
        }

        override suspend fun renameDevice(id: String, name: String) {
            call("PATCH /api/devices/$id")
            registered()
            devices = devices.map { if (it.id == id) it.copy(name = name) else it }
        }

        override suspend fun revokeDevice(id: String) {
            call("DELETE /api/devices/$id")
            registered()
            devices = devices.filter { it.id != id }
        }

        override suspend fun unregisterThisDevice() {
            call("POST /api/logout")
            registered()
            me = null
        }
    }

    /** 偽の hub の WebSocket の 1 本。 */
    inner class FakeSocket internal constructor(val registration: Registration) : HubSocket {
        private val channel = Channel<String>(Channel.UNLIMITED)
        private val closed = CompletableDeferred<Int?>()

        /** アプリが、この WebSocket で送ったもの。 */
        val received: MutableList<ClientToHub> = mutableListOf()

        var open: Boolean = true
            private set

        override val incoming: ReceiveChannel<String> get() = channel
        override val closeCode: Deferred<Int?> get() = closed

        override fun send(text: String): Boolean {
            if (!open) return false
            val message = GashoJson.decodeFromString(ClientToHub.serializer(), text)
            received += message
            sent += message
            answers?.invoke(message)?.let { answer(it, message) }
            return true
        }

        /** アプリが閉じた。 */
        override fun close() = closeWith(1000)

        internal fun deliver(text: String) {
            check(open) { "閉じた WebSocket には言えません" }
            channel.trySend(text)
        }

        internal fun closeWith(code: Int?) {
            if (!open) return
            open = false
            closed.complete(code)
            channel.close()
        }
    }

    companion object {
        fun device(id: String, name: String, current: Boolean? = null): DeviceInfo =
            DeviceInfo(id = id, kind = DeviceKind.Browser, name = name, createdAt = 1_700_000_000_000, current = current)

        fun machine(id: String, name: String = id, sessions: List<SessionInfo> = emptyList(), connected: Boolean = true): MachineInfo =
            MachineInfo(id = id, name = name, connected = connected, lastSeen = 1_700_000_000_000, sessions = sessions)

        fun session(sessionId: String, cwd: String = "/Users/me/work/$sessionId", status: SessionStatus = SessionStatus.Idle): SessionInfo =
            SessionInfo(sessionId = sessionId, cwd = cwd, status = status, rcMode = RcMode.Server, prLinks = emptyList())

        /**
         * 当てたあとの一覧が [machine] になる `machine.sessions`（`features` で `machine.sessions` を言った画面に、gasho-hub が
         * machine の代わりに送るもの）。[changed] は足したか変わったセッションの id。[seq] は、当てたあとの `sessionsSeq`。
         */
        fun machineSessions(machine: MachineInfo, vararg changed: String, seq: Long = checkNotNull(machine.sessionsSeq)): HubToClient.MachineSessions =
            HubToClient.MachineSessions(
                machine = machine.id,
                seq = seq,
                ids = machine.sessions.map { it.sessionId },
                sessions = changed.map { id -> machine.sessions.first { it.sessionId == id } },
            )

        /** 最初に届く `snapshot`。 */
        fun snapshot(vararg machines: MachineInfo, heartbeat: Boolean = true): HubToClient.Snapshot =
            HubToClient.Snapshot(machines = machines.toList(), notifications = emptyList(), events = emptyList(), heartbeat = heartbeat)
    }
}
