// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.protocol.HubToClient
import gasho.core.protocol.MachineHookEvent
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionInfo

/** 持っておく event の数。 */
const val MAX_EVENTS = 300

/** 持っておく、Gasho サーバーが頼まれてしたことの記録と指示の時刻の数（Gasho サーバーが送る数の上限、store の `RecentOperations`・`SentTimes`）。 */
const val MAX_OPERATIONS = 2000

/** 持っておく通知の数。 */
const val MAX_NOTIFICATIONS = 200

/** 読めなかったときに、Gasho サーバーが理由を言わなければ出す言葉。 */
const val READ_FAILED = "読み込めませんでした。"

/** Gasho サーバーが頼まれてしたことの記録（`Gasho:` で始まる event）か。 */
fun MachineHookEvent.isOperation(): Boolean = event.startsWith("Gasho:")

/** 名前の並べ方。大文字と小文字を区別せずに比べ、それだけが違うなら小文字を先にする（Web の `localeCompare` に近づける）。 */
val NAME_ORDER: Comparator<String> = compareBy<String> { it.lowercase() }.thenByDescending { it }

/**
 * [machine] に `machine.sessions` を当てた machine（Web の `lib/store.ts` の `withSessions()`）。`ids` の順に並べ、変わらない
 * セッションは同じオブジェクトのまま残す。`sessionsSeq` が前の +1 でないか、知らないセッションの id があれば、当てられない（null）。
 */
fun withSessions(machine: MachineInfo, message: HubToClient.MachineSessions): MachineInfo? {
    if (machine.sessionsSeq != message.seq - 1) return null
    val known = HashMap<String, SessionInfo>(machine.sessions.size + message.sessions.size)
    for (s in machine.sessions) known[s.sessionId] = s
    for (s in message.sessions) known[s.sessionId] = s
    val sessions = message.ids.map { known[it] ?: return null }
    return machine.copy(sessions = sessions, sessionsSeq = message.seq)
}

/**
 * `machine.sessions` を取りこぼしたか（seq が飛んだ、知らない working server・セッションのもの）。そのときは、`AppStore` が
 * machine を頼み直す（`machine.get`）。もう持っている一覧のもの（頼み直した machine が先に届いた）は、取りこぼしではない。
 */
fun AppState.missedSessions(message: HubToClient.MachineSessions): Boolean {
    val machine = machines.find { it.id == message.machine } ?: return true
    val seq = machine.sessionsSeq
    if (seq != null && message.seq <= seq) return false
    return withSessions(machine, message) == null
}

/**
 * Gasho サーバーから届いたメッセージで、次の状態を作る（Web の `lib/store.ts` の `handle()`）。副作用は無い。
 * 頼んだことの答え（`command.result` など）は `HubConnection` が受けるので、ここでは状態を変えない。
 * [now] は、ブランチのグラフ・フォルダー・ファイルを読んだ時刻として持つ。
 */
fun reduce(state: AppState, message: HubToClient, now: Long): AppState = when (message) {
    is HubToClient.Plugins -> state.copy(plugins = message.plugins)
    is HubToClient.Server -> state.copy(server = message.server)
    is HubToClient.PluginCatalog -> state.copy(catalog = message.catalog)
    is HubToClient.Push -> state.copy(push = message.push)
    is HubToClient.Latest -> state.copy(latest = message.latest)
    is HubToClient.Beta -> state.copy(beta = message.beta)
    is HubToClient.Senju -> state.copy(senju = message.devices)
    is HubToClient.Snapshot -> message.machines.fold(state) { s, m -> s.forgetStarting(m) }.copy(
        push = message.push,
        machines = message.machines,
        memory = message.memory.orEmpty(),
        usage = message.usage.orEmpty(),
        notifications = message.notifications,
        events = message.events.takeLast(MAX_EVENTS),
        operations = (message.operations ?: message.events.filter { it.isOperation() }).takeLast(MAX_OPERATIONS),
        sent = message.sentAt?.takeLast(MAX_OPERATIONS),
        plugins = message.plugins.orEmpty(),
        catalog = message.catalog,
        latest = message.latest,
        synced = true,
        server = message.server,
        beta = message.beta,
        senju = message.senju.orEmpty(),
    )
    is HubToClient.Machine -> state.forgetStarting(message.machine).copy(
        machines = (state.machines.filter { it.id != message.machine.id } + message.machine).sortedWith(compareBy(NAME_ORDER) { it.name }),
    )
    // 当てられないもの（もう持っている・取りこぼした）は捨てる。取りこぼしたときは、AppStore が machine を頼み直す。
    // 名前は変わらないので、並びはそのまま。
    is HubToClient.MachineSessions -> {
        val i = state.machines.indexOfFirst { it.id == message.machine }
        val after = state.machines.getOrNull(i)?.let { withSessions(it, message) }
        if (after == null) {
            state
        } else {
            state.forgetStarting(after).copy(machines = state.machines.toMutableList().also { it[i] = after })
        }
    }
    is HubToClient.MachineMemory -> state.copy(
        memory = message.memory?.let { state.memory + (message.machine to it) } ?: (state.memory - message.machine),
    )
    is HubToClient.MachineUsage -> state.copy(
        usage = message.usage?.let { state.usage + (message.machine to it) } ?: (state.usage - message.machine),
    )
    is HubToClient.TokenDays -> state.copy(tokenDays = message.days, tokenDaysReported = message.reported)
    // ホームの画面が頼むまでは、足す先が無い。頼んだときに、ほかと一緒に届く。
    is HubToClient.TokenDaysUpdate -> state.tokenDays?.let { days ->
        state.copy(
            tokenDays = days + (message.machine to mergeTokenDays(days[message.machine].orEmpty(), message.days)),
            tokenDaysReported = true,
        )
    } ?: state
    is HubToClient.MachineRemoved -> {
        val id = message.id
        state.copy(
            machines = state.machines.filter { it.id != id },
            memory = state.memory - id,
            usage = state.usage - id,
            tokenDays = state.tokenDays?.let { it - id },
            transcripts = state.transcripts.filterKeys { it.machine != id },
            graphs = state.graphs.filterKeys { it.machine != id },
            dirs = state.dirs.filterKeys { it.machine != id },
            files = state.files.filterKeys { it.machine != id },
        )
    }
    is HubToClient.TranscriptPage -> {
        val key = SessionKey(message.machine, message.sessionId)
        val cur = state.transcripts[key]
        val next = if (message.error != null) {
            (cur ?: TranscriptState()).copy(loading = false, error = message.error)
        } else {
            takePage(cur, message.page)
        }
        state.copy(transcripts = state.transcripts + (key to next))
    }
    is HubToClient.TranscriptAppend -> {
        val key = SessionKey(message.machine, message.sessionId)
        val cur = state.transcripts[key]
        val add = cur?.let { message.entries.filter { e -> cur.entries.none { sameEntry(it, e) } } }.orEmpty()
        if (cur == null || add.isEmpty()) {
            state
        } else {
            state.copy(transcripts = state.transcripts + (key to cur.copy(entries = cur.entries + add, total = cur.total + add.size)))
        }
    }
    is HubToClient.Notification -> state.copy(notifications = (listOf(message.notification) + state.notifications).take(MAX_NOTIFICATIONS))
    is HubToClient.NotificationRead -> {
        val ids = message.ids.toSet()
        state.copy(notifications = state.notifications.map { if (it.id in ids && !it.read) it.copy(read = true) else it })
    }
    is HubToClient.Event -> state.copy(
        events = (state.events + message.event).takeLast(MAX_EVENTS),
        operations = if (message.event.isOperation()) (state.operations + message.event).takeLast(MAX_OPERATIONS) else state.operations,
        sent = if (message.event.event == "Gasho:session.input") state.sent?.let { (it + message.event.at).takeLast(MAX_OPERATIONS) } else state.sent,
    )
    // 読めなかったときは、前に読んだものを、理由と一緒に出し続ける。
    is HubToClient.GitGraph -> {
        val key = GraphKey(message.machine, message.sessionId, message.repo.orEmpty())
        val next = message.graph?.let { GraphState(graph = it, at = now) }
            ?: (state.graphs[key] ?: GraphState()).copy(loading = false, error = message.error ?: READ_FAILED)
        state.copy(graphs = state.graphs + (key to next))
    }
    is HubToClient.Dir -> {
        val key = FileKey(message.machine, message.sessionId, message.path)
        val next = message.dir?.let { DirState(dir = it, at = now) }
            ?: (state.dirs[key] ?: DirState()).copy(loading = false, error = message.error ?: READ_FAILED)
        state.copy(dirs = state.dirs + (key to next))
    }
    is HubToClient.File -> {
        val key = FileKey(message.machine, message.sessionId, message.path)
        val next = message.file?.let { FileState(file = it, at = now) }
            ?: (state.files[key] ?: FileState()).copy(loading = false, error = message.error ?: READ_FAILED)
        state.copy(files = state.files + (key to next))
    }
    is HubToClient.ServerResult,
    is HubToClient.PluginResult,
    is HubToClient.CommandResult,
    is HubToClient.PluginResponse,
    is HubToClient.PluginEvent,
    HubToClient.Pong,
    is HubToClient.Unknown,
    -> state
}
