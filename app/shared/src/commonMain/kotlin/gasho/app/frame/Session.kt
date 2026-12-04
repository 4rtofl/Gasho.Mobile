package gasho.app.frame

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import gasho.app.AppGraph
import gasho.core.protocol.ClientToHub
import gasho.core.state.AppState
import gasho.core.state.route.Route
import gasho.core.state.worktree.endOutsideSessions
import gasho.core.state.worktree.launchAgentFor
import gasho.core.state.worktree.launchSession
import gasho.core.state.worktree.removeSession
import gasho.core.state.worktree.unreadOfSession
import gasho.core.ui.LocalTimeZone
import gasho.core.ui.rememberNow
import gasho.feature.session.SessionActions
import gasho.feature.session.SessionScreen
import gasho.feature.session.SessionUiState
import gasho.feature.session.sessionUiState
import kotlinx.coroutines.flow.update

/**
 * セッションの画面（Web の `views/session.tsx` の `SessionView` と、`App.tsx` の `useReadWhileOpen`）。会話は、開いたときと
 * working server がつながったときに読む。開くたびにヘッダーを閉じ、worktree で最後に開いたセッションを覚える。アプリが
 * 見えているあいだは、このセッションの通知を読んだことにする（来たものも）。
 */
@Composable
internal fun Session(graph: AppGraph, state: AppState, route: Route.Session) {
    val store = graph.store
    val navigator = graph.navigator
    val machine = route.machine
    val sessionId = route.sessionId
    val now = rememberNow()
    val zone = LocalTimeZone.current
    val dismissed by graph.outsideDismissed.list.collectAsState()
    val headerShown by graph.sessionHeaderShown.collectAsState()
    val life by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val visible = life.isAtLeast(Lifecycle.State.STARTED)
    val ui = remember(state, machine, sessionId, dismissed, now, zone) { sessionUiState(state, machine, sessionId, dismissed, now, zone) }
    val shown = ui as? SessionUiState.Shown
    val online = shown?.machine?.connected == true

    LaunchedEffect(machine, sessionId, online) {
        if (online) store.loadTranscript(machine, sessionId)
    }
    LaunchedEffect(machine, sessionId) { graph.sessionHeaderShown.value = false }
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
        actions = SessionActions(
            onHome = { navigator.go(Route.Home) },
            onOpenSession = { id -> navigator.go(Route.Session(machine, id)) },
            // 開いているパネルは、履歴に積まずに入れ替える。
            onOpenPanel = { p -> navigator.go(route.copy(panel = p), replace = route.panel != null) },
            onLoadOlder = { store.loadTranscript(machine, sessionId, older = true) },
            onRetry = { store.loadTranscript(machine, sessionId) },
            onReadUsage = { maxAgeMs -> store.send(ClientToHub.UsageGet(machine, maxAgeMs)) },
            onLaunch = {
                val m = store.state.value.machines.first { it.id == machine }
                launchSession(store, machine, shown?.worktree?.path.orEmpty(), launchAgentFor(m, store.state.value.server?.defaultAgent))
            },
            onRemove = { s -> removeSession(store, navigator, machine, s.sessionId) },
            onNotice = { graph.notice.value = it },
            onDismissOutside = graph.outsideDismissed::dismiss,
            onEndOutside = { m, ids -> endOutsideSessions(store, m, ids) },
        ),
    )
}
