// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import gasho.app.AppGraph
import gasho.core.protocol.AgentKind
import gasho.core.protocol.ClientToHub
import gasho.core.protocol.CommandResult
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionCommand
import gasho.core.protocol.SessionStatus
import gasho.core.state.AppState
import gasho.core.state.AppStore
import gasho.core.state.SessionKey
import gasho.core.state.composer.notRecordedYet
import gasho.core.state.route.Navigator
import gasho.core.state.route.Route
import gasho.core.state.worktree.LaunchInitial
import gasho.core.state.worktree.SessionActionRequest
import gasho.core.state.worktree.WorktreeSessions
import gasho.core.state.worktree.endOutsideSessions
import gasho.core.state.worktree.launchAgentFor
import gasho.core.state.worktree.launchSession
import gasho.core.state.worktree.pinSession
import gasho.core.state.worktree.removeSession
import gasho.core.state.worktree.resumeConversation
import gasho.core.state.worktree.sessionHistory
import gasho.core.state.worktree.unreadOfSession
import gasho.core.state.worktree.wakeSession
import gasho.core.ui.LocalTimeZone
import gasho.core.ui.SessionHistoryActions
import gasho.core.ui.rememberNow
import gasho.feature.session.ComposerActions
import gasho.feature.session.ComposerInputs
import gasho.feature.session.SessionActions
import gasho.feature.session.SessionScreen
import gasho.feature.session.SessionUiState
import gasho.feature.session.sessionUiState
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.update

/**
 * セッションの画面（Web の `views/session.tsx` の `SessionView` と、`App.tsx` の `useReadWhileOpen`）。会話は、開いたときと
 * working server がつながったときに読む。スマホと低い窓では開くたびにヘッダーを閉じ、worktree で最後に開いたセッションを覚える。アプリが
 * 見えているあいだは、このセッションの通知を読んだことにする（来たものも）。
 */
@Composable
internal fun Session(
    graph: AppGraph,
    state: AppState,
    route: Route.Session,
    headerShown: Boolean,
    headerToggle: (@Composable () -> Unit)?,
    onAction: (SessionActionRequest) -> Unit,
    onAskTrust: (LaunchInitial) -> Unit,
) {
    val store = graph.store
    val navigator = graph.navigator
    val machine = route.machine
    val sessionId = route.sessionId
    val now = rememberNow()
    val zone = LocalTimeZone.current
    val dismissed by graph.outsideDismissed.list.collectAsState()
    val life by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val visible = life.isAtLeast(Lifecycle.State.STARTED)
    val composer = graph.composer
    val key = SessionKey(machine, sessionId)
    val drafts by composer.drafts.drafts.collectAsState()
    val sent by composer.pending.lists.collectAsState()
    val skills by composer.skills.skills.collectAsState()
    val backgroundSaved by graph.backgroundList.saved.collectAsState()
    // 下書きは、入力欄を出す前に作っておく（打ち始めてから作ると、入力欄が作り直されて、変換中の文字が切れる）。
    val draft = drafts[key] ?: remember(key) { composer.drafts.of(key) }
    val inputs = ComposerInputs(draft = draft, skills = skills[key], backgroundOpen = backgroundSaved != "hidden")
    val ui = remember(state, machine, sessionId, dismissed, now, zone, inputs, sent[key]) {
        sessionUiState(state, machine, sessionId, dismissed, now, zone, inputs, sent[key].orEmpty())
    }
    val shown = ui as? SessionUiState.Shown
    val online = shown?.machine?.connected == true
    val session = shown?.session

    // セッションで待っていた発言は、待っているものが無くなったら打ち込まれた。シェルのコマンドと、作業中に打った発言は、作業の
    // あいだセッションで待つ（Claude Code は、あとで記録する）。
    LaunchedEffect(key, session?.pendingInputs) { if ((session?.pendingInputs ?: 0) == 0) composer.pending.noneWaiting(key) }
    LaunchedEffect(key, session?.status) { if (session != null) composer.pending.sessionWorking(key, session.status == SessionStatus.Busy) }
    // セッションが選んだもので動くようになったら、選んだものを外してセッションに付いていく。
    val c = shown?.composer
    LaunchedEffect(key, c?.current, c?.effortCurrent, c?.ultracodeCurrent, c?.fastCurrent, draft.picks) {
        if (c != null) composer.followSession(key, c.current, c.effortCurrent, c.ultracodeCurrent, c.fastCurrent)
    }
    // 結果が来なかった発言のうち、送ったとおりに会話に出たものは、セッションに打ち込まれていた。
    val transcript = shown?.transcript
    LaunchedEffect(key, transcript) {
        val t = transcript ?: return@LaunchedEffect
        composer.drafts.update(key) { d -> if (d.unsent.isEmpty()) d else d.copy(unsent = notRecordedYet(d.unsent, t.entries, t.start, zone)) }
    }

    // 会話を読む前に、表示していると知らせる。読んだあとに足された発言が、このアプリに届く。
    val managed = shown != null
    DisposableEffect(machine, sessionId, managed) {
        val end = if (managed) store.showTranscript(machine, sessionId) else null
        onDispose { end?.invoke() }
    }
    LaunchedEffect(machine, sessionId, online) {
        if (online) store.loadTranscript(machine, sessionId)
    }
    LaunchedEffect(machine, sessionId) { graph.sessionHeader.closeSmall() }
    val worktree = shown?.worktree?.id
    LaunchedEffect(worktree, sessionId) {
        if (worktree != null) graph.lastOpened.update { it + (worktree to sessionId) }
    }
    LaunchedEffect(visible, machine, sessionId, state.notifications, state.machines) {
        if (!visible) return@LaunchedEffect
        val ids = unreadOfSession(state.notifications, state.machines, machine, sessionId).map { it.id }
        if (ids.isNotEmpty()) store.markRead(ids)
    }

    SessionScreen(
        ui = ui,
        headerShown = headerShown,
        visible = visible,
        headerToggle = headerToggle,
        tabOrder = rememberTabOrder(graph, worktree),
        actions = SessionActions(
            onHome = { navigator.go(Route.Home) },
            onOpenSession = { id -> navigator.go(Route.Session(machine, id)) },
            // 開いているパネルは、履歴に積まずに入れ替える。
            onOpenPanel = { p -> navigator.go(route.copy(panel = p), replace = route.panel != null) },
            onLoadOlder = { store.loadTranscript(machine, sessionId, older = true) },
            onRetry = { store.loadTranscript(machine, sessionId) },
            onReadUsage = { maxAgeMs -> store.send(ClientToHub.UsageGet(machine, maxAgeMs)) },
            onLaunch = { agent -> shown?.let { launchInWorktree(store, it.machine, it.worktree.path, agent, state.server?.defaultAgent) } ?: CommandResult(ok = false) },
            onRemove = { s -> removeSession(store, navigator, machine, s.sessionId) },
            onAction = onAction,
            onPin = { s, pinned -> pinSession(store, machine, s.sessionId, pinned) },
            onTabOrder = graph.sessionTabs::setOrder,
            history = historyActions(store, navigator, machine, shown?.worktree),
            onNotice = { graph.notice.value = it },
            onDismissOutside = graph.outsideDismissed::dismiss,
            onEndOutside = { m, ids -> endOutsideSessions(store, m, ids) },
            onAskTrust = onAskTrust,
            composer = ComposerActions(
                onTyped = composer.drafts::typed,
                onDraft = composer.drafts::update,
                onSend = composer::send,
                // Claude がサブエージェントを待っているだけなら、バックグラウンドのタスクの一覧から 1 つずつ止める: Gasho サーバーが
                // 待つより少し長く待つ。
                onStop = { k -> store.sendCommand(k.machine, SessionCommand.SessionInterrupt(k.sessionId), STOP_WAIT).result },
                onAnswer = { k, id, reply ->
                    val r = store.sendCommand(
                        k.machine,
                        SessionCommand.PermissionAnswer(k.sessionId, id, reply.decision, reply.answers, reply.mode, reply.message),
                    )
                    if (r.ok) null else r.error ?: "答えられませんでした。"
                },
                onStopTask = { k, id -> store.sendCommand(k.machine, SessionCommand.SessionStopTask(k.sessionId, id), STOP_WAIT).result },
                onPutBack = composer::putBack,
                onLoadSkills = { k -> composer.skills.load(k.machine, k.sessionId) },
                onToggleBackground = graph.backgroundList::toggle,
                onWake = { k -> wakeSession(store, k.machine, k.sessionId) },
            ),
        ),
    )
}

/** 作業とバックグラウンドのタスクを止めるのを待つ長さ（Gasho サーバーが working server を待つより少し長い）。 */
private val STOP_WAIT = 70.seconds

/**
 * working server [machine] の worktree の一番上のフォルダー [path] で、[agent]（null なら [defaultAgent] か、その working server で
 * 使えるもの）のセッションを始める。
 */
internal suspend fun launchInWorktree(store: AppStore, machine: MachineInfo, path: String, agent: AgentKind?, defaultAgent: AgentKind?): CommandResult =
    launchSession(store, machine.id, path, agent ?: launchAgentFor(machine, defaultAgent))

/** タブの左の過去の会話: [worktree] の会話の一覧を読み、選んだものを開き直す（[worktree] が null なら読めない）。 */
internal fun historyActions(store: AppStore, navigator: Navigator, machine: String, worktree: WorktreeSessions?) = SessionHistoryActions(
    load = { worktree?.let { sessionHistory(store, it) } ?: CommandResult(ok = false) },
    resume = { id -> resumeConversation(store, machine, id) },
    open = { id -> navigator.go(Route.Session(machine, id)) },
)
