// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import gasho.core.protocol.EffortLevel
import gasho.core.protocol.GashoNotification
import gasho.core.protocol.Hibernation
import gasho.core.protocol.MachineHookEvent
import gasho.core.protocol.NotificationKind
import gasho.core.protocol.SessionStatus
import gasho.core.protocol.TokenUsage
import gasho.core.client.PROMPT_TOOLS
import gasho.core.client.SENJU
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.ScreenSession
import gasho.core.protocol.SenjuPolicy
import gasho.core.state.grantText
import gasho.core.state.screenSessionName
import gasho.core.state.shownPolicy
import gasho.core.state.state
import gasho.core.state.AppState
import gasho.core.state.betaEnabled
import gasho.core.state.MAX_OPERATIONS
import gasho.core.state.format.MemoryLevel
import gasho.core.state.format.branchLabel
import gasho.core.state.format.clockTime
import gasho.core.state.format.compactNumber
import gasho.core.state.format.effortName
import gasho.core.state.format.formatCost
import gasho.core.state.format.memoryAmount
import gasho.core.state.format.memoryLevel
import gasho.core.state.format.memoryPercent
import gasho.core.state.format.relativeTime
import gasho.core.state.format.repoLabel
import gasho.core.state.format.waitingText
import gasho.core.state.route.Route
import gasho.core.state.worktree.notificationShown
import gasho.core.state.worktree.sessionLabel
import gasho.core.state.worktree.shownSessions
import gasho.core.state.worktree.shownStatus
import gasho.core.state.worktree.updateTo
import kotlinx.datetime.TimeZone

/** ホームに出す値（Web の `views/home.tsx` の `HomeView`）。 */
data class HomeUiState(
    /** 見出しの下の文（「2 台の working server・9 セッション」）。 */
    val summary: String,
    val busy: StateTile,
    val waiting: StateTile,
    val idle: StateTile,
    val sent: SentTile,
    /** Gasho から始めたセッション。確認待ち・作業中・待機中・分からない状態の順に、その中は最後に動いた順に並べる。 */
    val sessions: List<SessionCard>,
    /** 読んでいない通知。 */
    val notifications: List<NotificationCard>,
    /** 過去 24 時間のトークン（「トークン」と「トークンの内訳」のタイル）。 */
    val tokens: TokenTile,
    val heatmap: TokenHeatmapState,
    /** 最近 Gasho に頼んだ操作（新しい順に 6 件まで）。 */
    val operations: List<OperationLine>,
    val machines: List<MachineLine>,
    val memory: List<MemoryLine>,
    /** 「画面を許す」で選べる Senju（Beta 機能 senju が Off のときは空）。 */
    val senju: List<SenjuChoice> = emptyList(),
)

/**
 * 「画面を許す」のダイアログの端末の 1 つ。[note] は名前の下の文（今の様子か、設定が「使わせない」なら、そのこと）。[off] なら選べない。
 * [operator] は今その端末を操作してよいセッション、[operatorName] はその名前。
 */
data class SenjuChoice(
    val id: String,
    val name: String,
    val note: String,
    val off: Boolean,
    val operator: ScreenSession?,
    val operatorName: String?,
)

/**
 * セッションのカードの下の「画面」の帯（Web の `ScreenGrants`）。Beta 機能 senju が有効で、セッションに許可
 * （`SessionInfo.screenGrants`）があるときだけ出す。[online]: working server が接続中か（やめさせる・許すを送れる）。
 */
data class ScreenStrip(
    val machine: String,
    val sessionId: String,
    val online: Boolean,
    val grants: List<GrantLine>,
)

/** 帯の 1 行（「DELL-PC・操作する」と「やめさせる」）。 */
data class GrantLine(val device: String, val deviceName: String, val text: String)

/**
 * 1 つの状態のセッションの数のタイル。[names] は数えたセッションの名前（3 件からは「a、b ほか N 件」）。
 * [total] は接続中の working server のセッションの数で、メーターは [count] / [total] を塗る。
 */
data class StateTile(val count: Int, val names: String, val total: Int)

/**
 * 「送った指示」のタイル: 過去 24 時間に Gasho から送った指示の数と、2 時間ごとの 12 の数（古い順）、その時間帯の名前
 * （「10:00〜12:00」）。[previous] はその前の 24 時間の数で、手元の操作の記録が 48 時間前まで届いているときだけ持つ。
 */
data class SentTile(val total: Int, val trend: List<Int>, val labels: List<String>, val previous: Int?)

/** セッションのカード（Web の `SessionCard`）。 */
data class SessionCard(
    /** 一覧の中で 1 つに決まる名前（working server の id とセッションの id）。 */
    val key: String,
    val open: Route.Session,
    /** 状態の札に出す状態。working server がオフラインなら null（「オフライン」と書く）。 */
    val status: SessionStatus?,
    val hibernation: Hibernation?,
    /** 最後に動いた時刻（「3 分前」）。 */
    val time: String,
    val title: String,
    /** 「リポジトリ · ブランチ · working server」。 */
    val place: String,
    /** 確認を待っているときの文（「質問への回答を待っています」）。 */
    val waiting: String?,
    val chips: List<SessionChip>,
    /** これまでに使ったトークン（「258万 トークン」）。 */
    val tokens: String?,
    /** これまでにかかった費用（「$1.25」）。 */
    val cost: String?,
    /** 「画面」の帯。出さないときは null。 */
    val screen: ScreenStrip? = null,
)

/** カードの下の小さな札（モデル・effort・Ultracode・Fast・送信待ちの数）。 */
data class SessionChip(val text: String, val kind: ChipKind = ChipKind.Plain)

/** 札の色: ふつう（灰）、Ultracode（紫）、Fast（水色）、送信待ち（橙）。 */
enum class ChipKind { Plain, Ultracode, Fast, Pending }

/** 通知の絵（Web の `NotificationItem` の `type`）: 終わった（チェック）、確認が要る（!）、そのほか（i）。 */
enum class NotificationType { Success, Warning, Info }

/** 通知のカード。押すと既読にして [open] のセッションを開く。 */
data class NotificationCard(
    val id: String,
    val title: String,
    val description: String,
    val type: NotificationType,
    /** 通知が来た時刻（「3 分前」）。 */
    val time: String,
    val open: Route.Session,
)

/** working server の行（Web の `Machines`）。[text] は名前の下の文。 */
data class MachineLine(val id: String, val name: String, val connected: Boolean, val text: String)

/** メモリの行（Web の `MemoryMeters`）。[meter] が無ければ、名前の右に [note]（「オフライン」「未対応」）を書く。 */
data class MemoryLine(val id: String, val name: String, val meter: MemoryMeter?, val note: String?)

/** 使っているメモリの割合（0〜100）と段階、量の文（「41.0 / 64.0 GB」）。 */
data class MemoryMeter(val percent: Int, val level: MemoryLevel, val amount: String)

/** 「すべて表示」を押す前に出すセッションの数（Web の `SESSIONS_SHOWN`）。 */
const val SESSIONS_SHOWN = 9

private const val HOUR = 3_600_000L

/** 確認待ち（答えが要る）、作業中、待機中、分からない状態の順（Web の `STATUS_ORDER`）。 */
private fun statusOrder(status: SessionStatus): Int = when (status) {
    SessionStatus.Waiting -> 0
    SessionStatus.Busy -> 1
    SessionStatus.Idle -> 2
    else -> 3
}

/** ホームに出す値を作る。[now] は今の時刻、[zone] は「昨日」と時刻を数える時間帯。 */
fun homeUiState(state: AppState, now: Long, zone: TimeZone): HomeUiState {
    val rows = state.machines
        .flatMap { m -> shownSessions(m).map { SessionRow(m, it) } }
        .sortedWith(
            compareBy<SessionRow> { statusOrder(if (it.machine.connected) shownStatus(it.s) else SessionStatus.Unknown) }
                .thenByDescending { it.s.lastActivityAt ?: 0L },
        )
    val online = rows.filter { it.machine.connected }
    fun tile(status: SessionStatus): StateTile {
        val labels = online.filter { shownStatus(it.s) == status }.map { sessionLabel(it.s) }
        return StateTile(count = labels.size, names = names(labels), total = online.size)
    }
    return HomeUiState(
        summary = "${state.machines.size} 台の working server・${rows.size} セッション",
        busy = tile(SessionStatus.Busy),
        waiting = tile(SessionStatus.Waiting),
        idle = tile(SessionStatus.Idle),
        sent = sentTile(state.operations, state.sent, now, zone),
        sessions = rows.map { sessionCard(it, now, zone, tools = state.betaEnabled(PROMPT_TOOLS), screens = state.betaEnabled(SENJU)) },
        tokens = tokenTile(rows, now, zone),
        heatmap = tokenHeatmap(state, now),
        operations = operationLines(state.operations, state.machines, now, zone, screen = state.betaEnabled(SENJU)),
        notifications = state.notifications
            .filter { !it.read && notificationShown(it, state.machines) }
            .map { notificationCard(it, now, zone) },
        machines = state.machines.map { m ->
            MachineLine(
                id = m.id,
                name = m.name,
                connected = m.connected,
                text = if (m.connected) {
                    buildString {
                        append("接続中・セッション ${shownSessions(m).size}")
                        m.daemonVersion?.takeIf { it.isNotEmpty() }?.let { append("・gasho-daemon $it") }
                        if (!updateTo(m, state.latest).isNullOrEmpty()) append("（更新できます）")
                    }
                } else {
                    "オフライン・最後の接続 ${relativeTime(m.lastSeen, now, zone)}"
                },
            )
        },
        memory = state.machines.map { m ->
            val known = if (m.connected) state.memory[m.id] else null
            if (known == null) {
                MemoryLine(m.id, m.name, meter = null, note = if (m.connected) "未対応" else "オフライン")
            } else {
                val percent = memoryPercent(known)
                MemoryLine(m.id, m.name, MemoryMeter(percent, memoryLevel(percent), memoryAmount(known)), note = null)
            }
        },
        senju = if (state.betaEnabled(SENJU)) senjuChoices(state.senju, state.machines) else emptyList(),
    )
}

/** 数えたセッションの名前: 無ければ「なし」、2 件までは「、」でつなぎ、3 件からは「a、b ほか N 件」。 */
private fun names(labels: List<String>): String = when {
    labels.isEmpty() -> "なし"
    labels.size <= 2 -> labels.joinToString("、")
    else -> "${labels.take(2).joinToString("、")} ほか ${labels.size - 2} 件"
}

/**
 * 過去 24 時間に Gasho から送った指示（`Gasho:session.input` の操作）を、2 時間ごとに数える（Web の `sentTrend`）。
 * 指示の時刻は、Gasho サーバーが送ったもの（[sentAt]）を使い、送らない古い Gasho サーバーなら操作の記録から拾う。
 * 前の 24 時間の数は、手元の時刻（または操作の記録）が [MAX_OPERATIONS] 件より少ないか、いちばん古いものが 48 時間より前のときだけ数える
 * （そうでなければ、落ちた分があるかもしれない）。
 */
internal fun sentTile(operations: List<MachineHookEvent>, sentAt: List<Long>?, now: Long, zone: TimeZone): SentTile {
    val sent = sentAt ?: operations.filter { it.event == "Gasho:session.input" }.map { it.at }
    val start = now - 24 * HOUR
    val step = 2 * HOUR
    val trend = List(12) { i ->
        val from = start + i * step
        sent.count { it >= from && it < from + step }
    }
    val labels = List(12) { i -> "${clockTime(start + i * step, zone)}〜${clockTime(start + (i + 1) * step, zone)}" }
    val kept = sentAt ?: operations.map { it.at }
    val oldest = kept.firstOrNull() ?: now
    val covered = kept.size < MAX_OPERATIONS || oldest <= now - 48 * HOUR
    val previous = if (covered) sent.count { it >= now - 48 * HOUR && it < start } else null
    return SentTile(total = trend.sum(), trend = trend, labels = labels, previous = previous)
}

/** 「画面を許す」で選べる Senju（Web の `GrantDialog` の端末の一覧）。 */
private fun senjuChoices(devices: List<gasho.core.protocol.SenjuInfo>, machines: List<MachineInfo>): List<SenjuChoice> = devices.map { d ->
    val off = d.shownPolicy() == SenjuPolicy.Off
    SenjuChoice(
        id = d.id,
        name = d.name,
        note = if (off) "端末の設定が「使わせない」です" else d.state().text,
        off = off,
        operator = d.operator,
        operatorName = d.operator?.let { screenSessionName(it, machines) },
    )
}

/**
 * [tools]: Beta 機能 prompt-tools が有効か（Fast の札は、そのときだけ出す）。[screens]: Beta 機能 senju が有効か（「画面」の帯は、
 * そのときだけ出す）。
 */
private fun sessionCard(row: SessionRow, now: Long, zone: TimeZone, tools: Boolean, screens: Boolean = false): SessionCard {
    val (machine, s) = row
    val waiting = machine.connected && s.status == SessionStatus.Waiting
    val tokens = s.tokens?.let(::sumUsage)?.takeIf { it > 0 }
    val chips = buildList {
        s.model?.let { add(SessionChip(it.replace(DEFAULT_SUFFIX, ""))) }
        // 知らない段は出さない（Web の `EFFORTS.find(...)?.name`）。
        s.effort?.takeIf { it in EffortLevel.known }?.let { add(SessionChip(effortName(it))) }
        if (s.ultracode == true) add(SessionChip("Ultracode", ChipKind.Ultracode))
        if (tools && s.fast == true) add(SessionChip("Fast", ChipKind.Fast))
        s.pendingInputs?.takeIf { it > 0 }?.let { add(SessionChip("送信待ち $it", ChipKind.Pending)) }
    }
    return SessionCard(
        key = "${machine.id}/${s.sessionId}",
        open = Route.Session(machine.id, s.sessionId),
        status = if (machine.connected) shownStatus(s) else null,
        hibernation = s.hibernation,
        time = relativeTime(s.lastActivityAt, now, zone),
        title = sessionLabel(s),
        place = listOfNotNull(repoLabel(s), branchLabel(s), machine.name).joinToString(" · "),
        waiting = if (waiting) waitingText(s) else null,
        chips = chips,
        tokens = tokens?.let { "${compactNumber(it)} トークン" },
        cost = formatCost(s.costUSD),
        screen = s.screenGrants?.takeIf { screens && it.isNotEmpty() }?.let { grants ->
            ScreenStrip(
                machine = machine.id,
                sessionId = s.sessionId,
                online = machine.connected,
                grants = grants.map { GrantLine(it.device, it.deviceName, grantText(it)) },
            )
        },
    )
}

/** モデルの名前の後ろの「(default)」（Web の `/\s*\(default\)\s*$/i`）。 */
private val DEFAULT_SUFFIX = Regex("""\s*\(default\)\s*$""", RegexOption.IGNORE_CASE)

private fun sumUsage(u: TokenUsage): Long = u.input + u.output + u.cacheWrite + u.cacheRead

private fun notificationCard(n: GashoNotification, now: Long, zone: TimeZone): NotificationCard = NotificationCard(
    id = n.id,
    title = n.title,
    description = n.body.orEmpty(),
    type = when (n.kind) {
        NotificationKind.Done -> NotificationType.Success
        NotificationKind.Permission, NotificationKind.Error -> NotificationType.Warning
        else -> NotificationType.Info
    },
    time = relativeTime(n.at, now, zone),
    open = Route.Session(n.machine, n.sessionId),
)
