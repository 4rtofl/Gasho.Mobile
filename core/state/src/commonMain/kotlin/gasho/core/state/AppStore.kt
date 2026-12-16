// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.client.ApiException
import gasho.core.client.GashoServer
import gasho.core.client.HubAuth
import gasho.core.client.HubApi
import gasho.core.client.HubConnection
import gasho.core.client.HubListener
import gasho.core.client.HubTiming
import gasho.core.client.HubTransport
import gasho.core.client.Registration
import gasho.core.client.RegistrationStore
import gasho.core.client.SentResult
import gasho.core.client.apiErrorText
import gasho.core.protocol.AgentKind
import gasho.core.protocol.ClientToHub
import gasho.core.protocol.DaemonUpdateStep
import gasho.core.protocol.EffortLevel
import gasho.core.protocol.FileContent
import gasho.core.protocol.HubToClient
import gasho.core.protocol.PluginCommand
import gasho.core.protocol.SessionCommand
import gasho.core.protocol.SessionModel
import gasho.core.protocol.SenjuPolicy
import gasho.core.protocol.WatchedSession
import gasho.core.state.worktree.UPDATE_ALL_WAIT
import gasho.core.state.worktree.UpdateOutcome
import gasho.core.state.worktree.updateOutcome
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** 会話を 1 回に読む発言の数。 */
const val PAGE_SIZE = 80

/** working server への操作の答えを待つ時間（Web と同じ）。 */
val COMMAND_TIMEOUT: Duration = 60.seconds

/** Gasho サーバー自身への頼みと、プラグインの操作の答えを待つ時間（Web と同じ）。 */
val SERVER_TIMEOUT: Duration = 20.seconds

/** ファイルを書く答えを待つ時間。Gasho サーバーが working server を待つ時間より少し長い（Web と同じ）。 */
val FILE_WRITE_TIMEOUT: Duration = 20.seconds

/**
 * 表示しなくなった会話を持っておく時間（Web と同じ）。そのあいだに開き直すと、上へ遡って読んだ分が、読み直した最新のページの上に
 * 残る。Gasho サーバーは、そのあいだに足された発言を送らない。
 */
val KEEP_HIDDEN: Duration = 60.seconds

/** 答えが来たら、始めたセッションのページを開く操作。 */
private fun SessionCommand.starts(): Boolean =
    this is SessionCommand.SessionLaunch || this is SessionCommand.SessionFork || this is SessionCommand.SessionResume

/**
 * アプリの状態を持ち、Gasho サーバーとのやり取りをまとめる（Web の `lib/store.ts`）。[state] を画面が読み、操作を画面が呼ぶ。
 *
 * [scope] は 1 本の thread で動かす（アプリでは画面の thread）。操作も、その thread から呼ぶ。
 * 登録は [registrations] に置き、Gasho サーバーとは [transport] で話す。
 */
class AppStore(
    private val registrations: RegistrationStore,
    private val transport: HubTransport,
    internal val scope: CoroutineScope,
    private val timing: HubTiming = HubTiming(),
    private val decodeContext: CoroutineContext = EmptyCoroutineContext,
    private val clock: Clock = Clock.System,
) {
    private val mutableState = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = mutableState.asStateFlow()

    private var connection: HubConnection? = null
    private var visible = true

    /** 表示している会話と、それを表示している部分の数。 */
    private val shown = mutableMapOf<SessionKey, Int>()

    /** 表示しなくなった会話を、[KEEP_HIDDEN] たってから消すもの。 */
    private val hidden = mutableMapOf<SessionKey, Job>()

    /** `machine.sessions` を取りこぼして頼み直した（`machine.get`）working server。machine か snapshot が届くまで頼み直さない。 */
    private val askedMachines = mutableSetOf<String>()

    internal fun now(): Long = clock.now().toEpochMilliseconds()

    /** 置いてある登録を読み、あれば Gasho サーバーに確かめてつなぐ。無ければ登録の画面を出す。 */
    fun start() {
        scope.launch {
            val registration = registrations.read()
            if (registration == null) {
                mutableState.value = AppState(auth = Auth.Unregistered)
            } else {
                connect(registration)
            }
        }
    }

    /**
     * 登録のコードで、この端末を [server] に登録し、つなぐ（Web の登録の画面）。
     * 登録できなければ、画面に出す言葉を返す。
     */
    suspend fun pair(server: GashoServer, code: String, name: String): String? {
        val paired = try {
            transport.api(server, cookie = null).pair(code.trim(), name.trim())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return apiErrorText(e)
        }
        registrations.write(paired.registration)
        connect(paired.registration)
        return null
    }

    /** この端末の登録を取り消す（端末の一覧の画面）。取り消せなければ、画面に出す言葉を返す。 */
    suspend fun unregister(): String? {
        val registration = registrations.read()
        if (registration == null) {
            becomeUnregistered()
            return null
        }
        try {
            transport.api(registration.server, registration.cookie).unregisterThisDevice()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return apiErrorText(e)
        }
        registrations.clear()
        becomeUnregistered()
        return null
    }

    /**
     * 今の登録で、Gasho サーバーの `/api/…` を呼ぶ（端末の画面。Web の `lib/api.ts`）。登録が無ければ、登録されていないとき（401）と
     * 同じく失敗する。つながらないときと、答えの本文を読めないときも例外を出すので、画面は [apiErrorText] で言葉にする。
     */
    suspend fun api(): HubApi {
        val registration = registrations.read() ?: throw ApiException(401, "unauthorized")
        return transport.api(registration.server, registration.cookie)
    }

    /**
     * 「すべて更新」が始めた、working server [machine] の gasho-daemon の [version] への更新を、終わるか、失敗するか、working server が
     * 無くなるまで待つ（Web の `daemon-updates.tsx` の `waitForUpdate`）。[UPDATE_ALL_WAIT] たっても終わらなければ null。
     * [failedBefore] は、始める前に行が出していた失敗の時刻。
     */
    suspend fun awaitDaemonUpdate(machine: String, version: String, failedBefore: Long?): UpdateOutcome? {
        var seen = false
        return withTimeoutOrNull(UPDATE_ALL_WAIT) {
            state.map { s ->
                val m = s.machines.find { it.id == machine }
                val progress = m?.update?.progress
                if (progress != null && progress.version == version && progress.step != DaemonUpdateStep.Trial) seen = true
                updateOutcome(m, version, failedBefore, seen)
            }.first { it != UpdateOutcome.Running }
        }
    }

    /**
     * 登録が終わったあと、すべてを忘れる。置いてある登録は残す（次に起動したときも確かめ、登録の画面に Gasho サーバーの
     * アドレスを入れておくため）。
     */
    fun becomeUnregistered() {
        connection?.stop()
        connection = null
        hidden.values.forEach { it.cancel() }
        hidden.clear()
        mutableState.value = AppState(auth = Auth.Unregistered, hub = mutableState.value.hub)
    }

    /**
     * つなぐのをやめて、登録の画面を出す（つながらないときの「接続先を変える」）。置いた登録は残すので、
     * 別の Gasho サーバーに登録しなければ、[start] で前の Gasho サーバーにつなぎ直せる。
     */
    fun changeServer() = becomeUnregistered()

    /** アプリが前に出たか、裏に回ったか。前に出たら、待たずにつなぎ直す。 */
    fun setVisible(visible: Boolean) {
        this.visible = visible
        connection?.setVisible(visible)
    }

    /** ネットワークが戻ったとき。待たずにつなぎ直す。 */
    fun retryNow() {
        connection?.retryNow()
    }

    private fun connect(registration: Registration) {
        connection?.stop()
        mutableState.update {
            // 同じ Gasho サーバーなら、読み込んだものを残す（つなぎ直したあとに頼み直す）。
            if (it.hub == registration.server) it.copy(auth = Auth.Checking, connected = false) else AppState(auth = Auth.Checking, hub = registration.server)
        }
        val next = HubConnection(registration, transport, scope, Listener(), timing, decodeContext, clock)
        connection = next
        next.setVisible(visible)
        next.start()
    }

    private inner class Listener : HubListener {
        override fun onAuth(auth: HubAuth) {
            mutableState.update {
                when (auth) {
                    HubAuth.Checking -> it.copy(auth = Auth.Checking)
                    is HubAuth.Registered -> it.copy(auth = Auth.Registered, me = auth.me)
                    HubAuth.Unregistered -> it.copy(auth = Auth.Unregistered, me = null)
                    HubAuth.Unreachable -> it.copy(auth = Auth.Unreachable)
                }
            }
        }

        override fun onConnected(connected: Boolean) {
            mutableState.update { it.copy(connected = connected) }
        }

        override fun onOpen() = askAgain()

        override fun onMessage(message: HubToClient) {
            when (message) {
                is HubToClient.Snapshot -> askedMachines.clear()
                is HubToClient.Machine -> askedMachines.remove(message.machine.id)
                is HubToClient.MachineSessions -> if (state.value.missedSessions(message)) {
                    askMachine(message.machine)
                    return
                }
                else -> Unit
            }
            mutableState.update { reduce(it, message, now()) }
        }

        override fun onUnregistered() = becomeUnregistered()
    }

    /**
     * つないだ直後に頼み直す。表示している会話を知らせ、その会話は最新のページを読み直す（切れているあいだの発言を取りこぼしたかも
     * しれない）。知らせを先に送るので、読み直したあとに足された発言は届く。切れる直前に頼んだグラフ・フォルダー・ファイルは
     * 失われているので、頼み直す。
     */
    private fun askAgain() {
        sendWatch()
        val s = state.value
        for (key in shown.keys) if (key in s.transcripts) requestPage(key, before = null)
        for ((key, g) in s.graphs) if (g.loading) send(ClientToHub.GitGraphGet(key.machine, key.sessionId, key.repo.ifEmpty { null }))
        for ((key, d) in s.dirs) if (d.loading) send(ClientToHub.DirGet(key.machine, key.sessionId, key.path))
        for ((key, f) in s.files) if (f.loading && key.path.isNotEmpty()) send(ClientToHub.FileGet(key.machine, key.sessionId, key.path))
    }

    /** `machine.sessions` を取りこぼした working server を、1 回だけ頼み直す（Web の `askAgain()`）。 */
    private fun askMachine(machine: String) {
        if (machine in askedMachines) return
        if (send(ClientToHub.MachineGet(machine))) askedMachines += machine
    }

    /** 送る。つながっていなければ送らずに false。 */
    fun send(message: ClientToHub): Boolean = connection?.send(message) ?: false

    /**
     * 会話を画面に出す。返した関数を呼ぶまで、Gasho サーバーはこの会話に足された発言を送る。会話を読む前に呼ぶ。
     * 表示しなくなった会話は、[KEEP_HIDDEN] たったら消す（そのあいだに出し直せば残す）。
     */
    fun showTranscript(machine: String, sessionId: String): () -> Unit {
        val key = SessionKey(machine, sessionId)
        hidden.remove(key)?.cancel()
        val parts = shown[key] ?: 0
        shown[key] = parts + 1
        if (parts == 0) sendWatch()
        var ended = false
        return end@{
            if (ended) return@end
            ended = true
            val left = (shown[key] ?: 1) - 1
            if (left > 0) {
                shown[key] = left
                return@end
            }
            shown.remove(key)
            sendWatch()
            hidden[key] = scope.launch {
                delay(KEEP_HIDDEN)
                hidden.remove(key)
                mutableState.update { it.copy(transcripts = it.transcripts - key) }
            }
        }
    }

    /** 表示している会話を Gasho サーバーに知らせる。その会話に足された発言だけが届く。 */
    private fun sendWatch() {
        send(ClientToHub.TranscriptWatch(shown.keys.map { WatchedSession(it.machine, it.sessionId) }))
    }

    /** 最新のページを読む。[older] なら、読み込んである発言より前のページを読む。 */
    fun loadTranscript(machine: String, sessionId: String, older: Boolean = false) {
        val key = SessionKey(machine, sessionId)
        val cur = state.value.transcripts[key]
        if (cur?.loading == true) return
        if (older) {
            if (cur == null || cur.start == 0) return
            requestPage(key, before = cur.start)
        } else {
            requestPage(key, before = null)
        }
    }

    /** ページを頼む。つながっていなければ、つながったときに [askAgain] が頼む。 */
    private fun requestPage(key: SessionKey, before: Int?) {
        mutableState.update {
            val cur = it.transcripts[key] ?: TranscriptState()
            it.copy(transcripts = it.transcripts + (key to cur.copy(loading = true, error = null)))
        }
        send(ClientToHub.TranscriptGet(key.machine, key.sessionId, before, PAGE_SIZE))
    }

    /** セッションのリポジトリ（フォルダーの中の [repo]）のブランチのグラフを読み直す。 */
    fun loadGraph(machine: String, sessionId: String, repo: String = "") {
        val key = GraphKey(machine, sessionId, repo)
        val cur = state.value.graphs[key] ?: GraphState()
        if (cur.loading) return
        val sent = send(ClientToHub.GitGraphGet(machine, sessionId, repo.ifEmpty { null }))
        val next = if (sent) cur.copy(loading = true, error = null) else cur.copy(loading = false, error = NOT_CONNECTED)
        mutableState.update { it.copy(graphs = it.graphs + (key to next)) }
    }

    /** セッションのフォルダーの中のフォルダーを読み直す（[path] が空ならフォルダーそのもの）。 */
    fun loadDir(machine: String, sessionId: String, path: String) {
        val key = FileKey(machine, sessionId, path)
        val cur = state.value.dirs[key] ?: DirState()
        if (cur.loading) return
        val sent = send(ClientToHub.DirGet(machine, sessionId, path))
        val next = if (sent) cur.copy(loading = true, error = null) else cur.copy(loading = false, error = NOT_CONNECTED)
        mutableState.update { it.copy(dirs = it.dirs + (key to next)) }
    }

    /** セッションのフォルダーの中のファイルを読み直す。 */
    fun loadFile(machine: String, sessionId: String, path: String) {
        val key = FileKey(machine, sessionId, path)
        val cur = state.value.files[key] ?: FileState()
        if (cur.loading) return
        val sent = send(ClientToHub.FileGet(machine, sessionId, path))
        val next = if (sent) cur.copy(loading = true, error = null) else cur.copy(loading = false, error = NOT_CONNECTED)
        mutableState.update { it.copy(files = it.files + (key to next)) }
    }

    /**
     * セッションのフォルダーの中のテキストのファイルを書く（[create] なら作る）。書けたら、書いた中身をそのファイルとして持つ
     * （この版の上にもう一度書けるように）。
     */
    suspend fun saveFile(
        machine: String,
        sessionId: String,
        path: String,
        content: String,
        baseHash: String? = null,
        create: Boolean? = null,
    ): SentResult {
        val result = sendCommand(machine, SessionCommand.FileWrite(sessionId, path, content, baseHash, create), FILE_WRITE_TIMEOUT)
        val written = result.result.written
        if (result.ok && written != null) {
            val key = FileKey(machine, sessionId, path)
            // 今書いたので、書ける。画像・バイナリ・大きすぎるファイルだったとしても、今はテキストのファイル。
            val file = FileContent(path, written.size, written.mtime, written.hash, text = content, writable = true)
            mutableState.update { it.copy(files = it.files + (key to FileState(file = file, at = now()))) }
        }
        return result
    }

    /** working server に、Gasho サーバーを通して操作を送り、答えを待つ。 */
    suspend fun sendCommand(machine: String, command: SessionCommand, timeout: Duration = COMMAND_TIMEOUT): SentResult {
        val connection = connection ?: return SentResult.notConnected
        val result = connection.request(timeout) { id -> ClientToHub.Command(id, machine, command) }
        val sessionId = result.result.sessionId
        if (result.ok && sessionId != null && command.starts()) {
            mutableState.update { s ->
                val listed = s.machines.find { it.id == machine }?.sessions?.any { it.sessionId == sessionId } == true
                if (listed) s else s.rememberStarting(machine, sessionId, now())
            }
        }
        return result
    }

    /**
     * プラグインを入れる・更新する・消す、有効にする・止める、daemon の部分を動かす working server を選ぶ、設定を変える、
     * Web の部分がブラウザーのあいだで分ける値を置く。
     */
    suspend fun sendPluginCommand(command: PluginCommand, timeout: Duration = SERVER_TIMEOUT): SentResult =
        ask(timeout) { id -> ClientToHub.Plugin(id, command) }

    /** Gasho サーバーを [version] に更新する、か戻す（`hub.update`）。答えは、始めたかどうか。 */
    suspend fun updateServer(version: String, timeout: Duration = SERVER_TIMEOUT): SentResult =
        ask(timeout) { id -> ClientToHub.HubUpdate(id, version) }

    /** 新しいセッションを始める agent を、すべての端末について変える。 */
    suspend fun setDefaultAgent(agent: AgentKind, timeout: Duration = SERVER_TIMEOUT): SentResult =
        ask(timeout) { id -> ClientToHub.DefaultAgentSet(id, agent) }

    /** 新しい Claude Code のセッションのモデルを、すべての端末について変える（`default` は Claude Code の既定）。 */
    suspend fun setDefaultModel(model: SessionModel, timeout: Duration = SERVER_TIMEOUT): SentResult =
        ask(timeout) { id -> ClientToHub.DefaultModelSet(id, model.takeIf { it != SessionModel.Default }) }

    /** 新しい Claude Code のセッションの effort を、すべての端末について変える（null は Claude Code の既定）。 */
    suspend fun setDefaultEffort(effort: EffortLevel?, timeout: Duration = SERVER_TIMEOUT): SentResult =
        ask(timeout) { id -> ClientToHub.DefaultEffortSet(id, effort) }

    /** worktree に、すべての端末で出す名前を付ける。[name] が空なら名前を外し、ブランチを出す。 */
    suspend fun setWorktreeName(machine: String, path: String, name: String, timeout: Duration = SERVER_TIMEOUT): SentResult {
        val given = name.trim()
        return ask(timeout) { id -> ClientToHub.WorktreeName(id, machine, path, given.ifEmpty { null }) }
    }

    /**
     * Senju の端末の設定（聞かずに何をさせるか）を変える（`senju.policy.set`）。受けると、Gasho サーバーが `senju` を送り直す。
     */
    suspend fun setSenjuPolicy(device: String, policy: SenjuPolicy, timeout: Duration = SERVER_TIMEOUT): SentResult =
        ask(timeout) { id -> ClientToHub.SenjuPolicySet(id, device, policy) }

    private suspend fun ask(timeout: Duration, make: (requestId: String) -> ClientToHub): SentResult =
        connection?.request(timeout, make) ?: SentResult.notConnected

    /** 去年からの日ごとのトークンを頼む。 */
    fun requestTokenDays() {
        send(ClientToHub.TokenDaysGet)
    }

    /** プラグインのカタログを読み直してもらう。10 分より古ければ、か、[refresh] なら今。 */
    fun requestCatalog(refresh: Boolean = false) {
        send(ClientToHub.PluginCatalogGet(refresh.takeIf { it }))
    }

    /** 公開された最新の版を、Gasho サーバーに今調べてもらう。 */
    fun checkLatest() {
        send(ClientToHub.LatestCheck)
    }

    /** 通知を読んだことにする（すべての端末で）。 */
    fun markRead(ids: List<String>) {
        if (ids.isNotEmpty()) send(ClientToHub.NotificationRead(ids))
    }

    private companion object {
        val NOT_CONNECTED = SentResult.notConnected.error
    }
}
