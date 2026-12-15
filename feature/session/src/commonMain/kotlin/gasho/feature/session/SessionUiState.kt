// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import gasho.core.client.PROMPT_TOOLS
import gasho.core.client.REPLY_DATA_TABLE
import gasho.core.client.SENJU
import gasho.core.client.SESSION_TAB_PIN
import gasho.core.protocol.AgentKind
import gasho.core.protocol.ContextWindow
import gasho.core.protocol.Hibernation
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.MachineMemory
import gasho.core.protocol.MachineUsage
import gasho.core.protocol.PrLink
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionRepo
import gasho.core.protocol.SessionStatus
import gasho.core.state.AppState
import gasho.core.state.SessionKey
import gasho.core.state.TranscriptState
import gasho.core.state.betaEnabled
import gasho.core.state.composer.PendingMessage
import gasho.core.state.composer.pendingShown
import gasho.core.state.format.MemoryLevel
import gasho.core.state.format.branchLabel
import gasho.core.state.format.formatCost
import gasho.core.state.format.githubTreeUrl
import gasho.core.state.format.memoryAmount
import gasho.core.state.format.memoryLevel
import gasho.core.state.format.memoryPercent
import gasho.core.state.format.relativeTime
import gasho.core.state.format.repoLabel
import gasho.core.state.format.waitingLabel
import gasho.core.state.isStarting
import gasho.core.state.prefs.DismissedOutside
import gasho.core.state.prefs.dismissedOf
import gasho.core.state.worktree.WorktreeSessions
import gasho.core.state.worktree.daemonAtLeast
import gasho.core.state.worktree.sessionAgent
import gasho.core.state.worktree.sessionLabel
import gasho.core.state.worktree.shownStatus
import gasho.core.state.worktree.showsAgents
import gasho.core.state.worktree.unreadSessions
import gasho.core.state.worktree.worktreeId
import gasho.core.state.worktree.worktreesByLastUse
import kotlinx.datetime.TimeZone

// Web の `views/session.tsx` の `SessionView`・`SessionNotShown` と `components/session-footer.tsx` の、画面に出す値の写し
// （Gasho.Web de26cba）。

/** セッションの画面に出すもの。 */
sealed interface SessionUiState {
    /**
     * Gasho が出さないセッションのページ（Web の `SessionNotShown`）。[starting]: この端末から始めたばかりで、working server が
     * まだ一覧に載せていない。
     */
    data class NotShown(val text: String, val starting: Boolean) : SessionUiState

    data class Shown(
        val machine: MachineInfo,
        val session: SessionInfo,
        val worktree: WorktreeSessions,
        /** Gasho サーバーにつながっているか。 */
        val connected: Boolean,
        val unread: Set<SessionKey>,
        /** セッションの名前の横に、エージェントの印を出すか（Codex を使える working server があるとき）。 */
        val marks: Boolean,
        /** タブの固定（Beta 機能 session-tab-pin）が有効か。 */
        val pins: Boolean,
        /** 返答の data-table を表で出すか（Beta 機能 reply-data-table）。 */
        val dataTable: Boolean = false,
        val header: SessionHeader,
        val transcript: TranscriptState?,
        val media: MediaSource,
        val footer: SessionFooterUi,
        /** この端末で「Gasho の外で…」の帯を閉じた会話。 */
        val dismissedOutside: List<String>,
        /** タブの行の「＋」で、この worktree にセッションを始められるか。 */
        val canLaunch: Boolean,
        val composer: ComposerUi,
        /** ここから送って、会話にまだ出ていない発言（会話の最後に出す）。 */
        val pending: List<PendingMessage> = emptyList(),
    ) : SessionUiState
}

/** ヘッダー（`border-b px-4 py-3`）に出すもの。 */
data class SessionHeader(
    /** 名前（`sessionLabel`）。幅の広い形で出す（スマホでは上のバーに出す）。 */
    val title: String,
    /** 状態（Web の `SessionState`）。null なら working server がオフライン。幅の広い形で出す。 */
    val status: SessionStatus?,
    val hibernation: Hibernation?,
    val agent: AgentKind?,
    /** 「mac-studio · /Users/me/work/…」 */
    val where: String,
    /** 確認待ちのあいだ、何を待っているか。 */
    val waiting: String?,
    val repo: HeaderRepo,
    /** ブランチ（複数のリポジトリを持つフォルダーでは出さない）と、GitHub で開く所。 */
    val branch: String?,
    val branchUrl: String?,
    /** 複数のリポジトリを持つフォルダーで、1 つを選ばずにグラフを開くか（「ブランチ…」）。 */
    val several: Boolean,
    /** 1 つだけリポジトリを持つフォルダーの、そのリポジトリ（ブランチのグラフに渡す）。 */
    val onlyRepo: String?,
    /** gasho-daemon 0.11 からは、セッションのフォルダーのファイルを読み書きできる。 */
    val files: Boolean,
    val prLinks: List<PrLink>,
    val lastActivity: String,
    val cost: String?,
)

/** ヘッダーのリポジトリ。 */
sealed interface HeaderRepo {
    /** 1 つのフォルダーに複数のリポジトリ（「複数のリポジトリ…」）。 */
    data class Several(val repos: List<SessionRepo>) : HeaderRepo

    /** GitHub のリポジトリ（押すと開く）。 */
    data class Link(val text: String, val url: String) : HeaderRepo

    data class Plain(val text: String) : HeaderRepo
}

/** 下の欄と、その詳しい表示に出すもの（Web の `SessionFooter`・`UsageDetails` のスマホの形）。 */
data class SessionFooterUi(
    /** Gasho サーバーとつながっているか。 */
    val connected: Boolean,
    val deviceName: String?,
    val machineName: String,
    val machineConnected: Boolean,
    /** working server のメモリ（オフラインなら古い値を出さない）。 */
    val memory: MemoryUi?,
    val context: ContextWindow?,
    /** 下の欄に出す上限。 */
    val limits: List<FooterLimit>,
    val details: UsageDetailsUi,
    /** 使用量を読めるか（`usage.get` を頼むか）。 */
    val canReadUsage: Boolean,
)

data class MemoryUi(val percent: Int, val level: MemoryLevel, val amount: String)

/** 下の欄の上限の 1 つ: 割合と、幅が広いときに出す、戻るまで（[shortReset]）。 */
data class FooterLimit(val row: LimitRow, val percent: Int, val reset: String?)

/** 詳しい表示の上限の欄に、上から並べるもの。 */
sealed interface LimitLine {
    data class Limit(val row: LimitRow, val percent: Int?, val reset: String?) : LimitLine

    data class Note(val text: String) : LimitLine
}

/** 詳しい表示（Web の `UsageDetails`）。 */
data class UsageDetailsUi(
    val context: ContextDetails?,
    val lines: List<LimitLine>,
    /** 上限について言うこと（まだ読んでいない、プランが無い…）。 */
    val note: String?,
    /** 読めなかった理由（黄の字）。 */
    val problem: String?,
    /** 「読み直す」を出すか。[reading] のあいだは押せない。 */
    val canRetry: Boolean,
    val reading: Boolean,
)

data class ContextDetails(val percent: Int, val tokens: String, val at: String)

/**
 * セッションの画面に出す値。[dismissed]: この端末で「Gasho の外で…」の帯を閉じた会話。[inputs]: 入力欄の下書きなど。
 * [sent]: このセッションにここから送った発言。
 */
fun sessionUiState(
    state: AppState,
    machine: String,
    sessionId: String,
    dismissed: List<DismissedOutside>,
    now: Long,
    zone: TimeZone,
    inputs: ComposerInputs = ComposerInputs(),
    sent: List<PendingMessage> = emptyList(),
): SessionUiState {
    val m = state.machines.firstOrNull { it.id == machine }
    val s = m?.sessions?.firstOrNull { it.sessionId == sessionId }
    // Gasho は、自分で始めたセッションだけを出す。
    if (m == null || s == null || s.managed != true) return notShown(state, m, machine, sessionId, listed = s != null, now = now)
    val worktree = worktreesByLastUse(listOf(m)).first { it.id == worktreeId(machine, s) }
    val marks = showsAgents(state.machines)
    val transcript = state.transcripts[SessionKey(machine, sessionId)]
    return SessionUiState.Shown(
        machine = m,
        session = s,
        worktree = worktree,
        connected = state.connected,
        unread = unreadSessions(state.notifications),
        marks = marks,
        pins = state.betaEnabled(SESSION_TAB_PIN),
        dataTable = state.betaEnabled(REPLY_DATA_TABLE),
        header = sessionHeader(m, s, marks, now, zone),
        transcript = transcript,
        media = MediaSource(machine, sessionId, online = m.connected, connected = state.connected, origin = state.hub?.toString().orEmpty()),
        footer = sessionFooter(state, m, s, now, zone),
        dismissedOutside = dismissed.dismissedOf(worktree.id),
        canLaunch = m.connected && m.canLaunch == true,
        composer = composerUi(m, s, transcript, inputs, now, zone, tools = state.betaEnabled(PROMPT_TOOLS), screens = state.betaEnabled(SENJU), machines = state.machines),
        pending = sent.filter { pendingShown(it, transcript?.entries.orEmpty(), transcript?.start ?: 0, s.pendingInputs ?: 0, now) },
    )
}

private fun notShown(state: AppState, m: MachineInfo?, machine: String, sessionId: String, listed: Boolean, now: Long): SessionUiState.NotShown {
    val starting = !listed && m?.connected == true && state.isStarting(machine, sessionId, now)
    val text = when {
        starting -> "セッションを起動しています。まもなく表示されます。"
        listed -> "このセッションは Gasho から起動したものではないので、表示しません。"
        else -> "このセッションは見つかりません。終了したか、${m?.name ?: "この working server"} の gasho-daemon が接続していません。"
    }
    return SessionUiState.NotShown(text, starting)
}

private fun sessionHeader(m: MachineInfo, s: SessionInfo, marks: Boolean, now: Long, zone: TimeZone): SessionHeader {
    // リポジトリではないが複数を持つフォルダーは「複数のリポジトリ…」と「ブランチ…」。ちょうど 1 つを持つフォルダーは、そのリポジトリで
    // 作業しているように出す。
    val repos = s.repos.orEmpty()
    val several = repos.size >= 2
    val only = repos.singleOrNull()
    val github = if (only != null) only.github else s.github
    val branch = if (only != null) only.branch else branchLabel(s)
    val repoText = when {
        github != null -> "${github.owner}/${github.name}"
        only != null -> only.path
        else -> repoLabel(s)
    }
    return SessionHeader(
        title = sessionLabel(s),
        status = if (m.connected) shownStatus(s) else null,
        hibernation = s.hibernation,
        agent = if (marks) sessionAgent(s) else null,
        where = "${m.name} · ${s.cwd}",
        waiting = if (s.status == SessionStatus.Waiting) waitingLabel(s.waitingFor) ?: "確認待ち" else null,
        repo = when {
            several -> HeaderRepo.Several(repos)
            github != null -> HeaderRepo.Link(repoText, github.url)
            else -> HeaderRepo.Plain(repoText)
        },
        branch = if (several) null else branch,
        branchUrl = if (!several && branch != null && github != null) githubTreeUrl(github, branch) else null,
        several = several,
        onlyRepo = only?.path,
        files = daemonAtLeast(m, 0, 11),
        prLinks = s.prLinks,
        lastActivity = "最終更新 ${relativeTime(s.lastActivityAt, now, zone)}",
        cost = formatCost(s.costUSD)?.let { "費用 $it" },
    )
}

private fun sessionFooter(state: AppState, m: MachineInfo, s: SessionInfo, now: Long, zone: TimeZone): SessionFooterUi {
    val known = state.usage[m.id]
    val view = limitsView(known?.usage, latestStatusLineLimits(m))
    val memory = if (m.connected) state.memory[m.id]?.let(::memoryUi) else null
    val limits = footerRows(view).mapNotNull { row ->
        shownPercent(row.window, now)?.let { FooterLimit(row, it, row.window.resetsAt?.let { at -> shortReset(row.kind, at, now, zone) }) }
    }
    return SessionFooterUi(
        connected = state.connected,
        deviceName = state.me?.name,
        machineName = m.name,
        machineConnected = m.connected,
        memory = memory,
        context = s.context,
        limits = limits,
        details = usageDetails(m, s, view, known, now, zone),
        canReadUsage = m.connected && m.canReadUsage == true,
    )
}

private fun memoryUi(memory: MachineMemory): MemoryUi {
    val percent = memoryPercent(memory)
    return MemoryUi(percent, memoryLevel(percent), memoryAmount(memory))
}

/** 詳しい表示の、コンテキストと上限の欄（Web の `UsageDetails`）。 */
internal fun usageDetails(m: MachineInfo, s: SessionInfo, view: LimitsView?, known: MachineUsage?, now: Long, zone: TimeZone): UsageDetailsUi {
    val data = known?.usage
    val reading = known?.reading == true
    val outdated = m.connected && m.canReadUsage != true
    val problem = if (outdated) "この working server の gasho-daemon は古いため、モデルごとの週の上限を読めません。" else known?.error
    val shown = view as? LimitsView.Shown
    // status line より古い get_usage の行は、そのあとに、読んだ時刻を 1 回だけ添えて並べる。
    val older = shown?.rows?.filter { it.at != null }.orEmpty()
    val hasUsage = shown != null && (shown.source == LimitsView.Source.Usage || older.isNotEmpty())
    val modelsNote = when {
        hasUsage || problem != null -> null
        data != null && !data.available -> "この working server の Claude Code のログインでは、モデルごとの週の上限を読めません。"
        reading -> "モデルごとの週の上限を読んでいます…"
        else -> null
    }
    val note = when (view) {
        null -> when {
            problem != null -> null
            reading -> "使用量の上限を読んでいます…"
            else -> "使用量の上限は、Claude.ai のプランで使っているとき、最初の返答のあとに出ます。"
        }
        LimitsView.None -> "この working server の Claude Code は Claude.ai のプランで使っていないので、使用量の上限はありません。"
        else -> modelsNote
    }
    fun limit(row: LimitRow) = LimitLine.Limit(row, shownPercent(row.window, now), row.window.resetsAt?.let { resetLabel(it, now, zone) })
    val lines = buildList {
        if (shown == null) return@buildList
        shown.rows.filter { it.at == null }.forEach { add(limit(it)) }
        if (older.isEmpty() || older.size < shown.rows.size) {
            val at = relativeTime(shown.at, now, zone)
            add(LimitLine.Note(if (shown.source == LimitsView.Source.Usage) "Claude.ai から読んだ値（$at）" else "最後の返答の時点（$at）"))
        }
        older.forEach { add(limit(it)) }
        older.firstOrNull()?.at?.let { add(LimitLine.Note("Claude.ai から読んだ値（${relativeTime(it, now, zone)}）")) }
    }
    val context = s.context?.let {
        ContextDetails(clampPercent(it.percent.toDouble()), "${tokens(it.used)} / ${tokens(it.size)} トークン", "最後の返答の時点（${relativeTime(it.at, now, zone)}）")
    }
    val suffix = if (shown != null && !hasUsage && !outdated) " モデルごとの週の上限は出せません。" else ""
    return UsageDetailsUi(
        context = context,
        lines = lines,
        note = note,
        problem = problem?.let { it + suffix },
        canRetry = known?.error != null && !outdated && m.connected,
        reading = reading,
    )
}
