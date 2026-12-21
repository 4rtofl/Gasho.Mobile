// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import gasho.app.AppGraph
import gasho.core.protocol.CommandResult
import gasho.core.state.AppState
import gasho.core.state.route.Route
import gasho.core.state.worktree.LaunchInitial
import gasho.core.state.worktree.SessionActionRequest
import gasho.core.state.worktree.endOutsideSessions
import gasho.core.state.worktree.pinSession
import gasho.core.state.worktree.readSavedOrder
import gasho.core.state.worktree.removeSession
import gasho.feature.worktree.WorktreeActions
import gasho.feature.worktree.WorktreeScreen
import gasho.feature.worktree.WorktreeUiState
import gasho.feature.worktree.worktreeUiState
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * worktree の画面（Web の `views/worktree.tsx` の `WorktreeView`）。セッションが入ったら、その画面を履歴に残さずにセッションを開く。
 * 「サイドバーから外す」は、この端末が覚えている worktree を忘れて、ホームへ戻る（履歴に残さない）。プラグインの画面
 * （`route.view`）は、タブの下の本文の代わりに出す。
 */
@Composable
internal fun Worktree(
    graph: AppGraph,
    state: AppState,
    route: Route.Worktree,
    onAction: (SessionActionRequest) -> Unit,
    onAskTrust: (LaunchInitial) -> Unit,
) {
    val store = graph.store
    val navigator = graph.navigator
    val machine = route.machine
    val saved by graph.worktreeList.saved.collectAsState()
    val dismissed by graph.outsideDismissed.list.collectAsState()
    val lastOpened by graph.lastOpened.collectAsState()
    val view = route.view
    val ui = remember(state, machine, route.path, saved.remembered, dismissed, lastOpened, view != null) {
        worktreeUiState(state, machine, route.path, saved.remembered, dismissed, lastOpened, view = view != null)
    }
    val openWeb = rememberOpenWeb(graph)
    WorktreeScreen(
        ui = ui,
        actions = WorktreeActions(
            onHome = { navigator.go(Route.Home) },
            onOpenSession = { id, replace -> navigator.go(Route.Session(machine, id), replace = replace) },
            onLaunch = { agent ->
                (ui as? WorktreeUiState.Shown)?.let { launchInWorktree(store, it.worktree.machine, it.worktree.path, agent, state.server?.defaultAgent) }
                    ?: CommandResult(ok = false)
            },
            onRemove = { s -> removeSession(store, navigator, machine, s.sessionId) },
            onAction = onAction,
            onPin = { s, pinned -> pinSession(store, machine, s.sessionId, pinned) },
            onTabOrder = graph.sessionTabs::setOrder,
            history = historyActions(store, navigator, machine, (ui as? WorktreeUiState.Shown)?.worktree),
            onNotice = { graph.notice.value = it },
            onDismissOutside = graph.outsideDismissed::dismiss,
            onEndOutside = { m, ids -> endOutsideSessions(store, m, ids) },
            onAskTrust = onAskTrust,
            onForget = {
                graph.worktreeList.forget(machine, route.path)
                navigator.go(Route.Home, replace = true)
            },
        ),
        view = view?.let { v -> { PluginView(graph, state, v.plugin, onOpenWeb = { openWeb(route) }) } },
        tabOrder = rememberTabOrder(graph, (ui as? WorktreeUiState.Shown)?.worktree?.id),
    )
}

/** [worktree] のタブを、この端末で並べた順（Web の `useSavedOrder(TAB_ORDER_KEY + worktree.id)`）。並べていないか worktree が無ければ null。 */
@Composable
internal fun rememberTabOrder(graph: AppGraph, worktree: String?): List<String>? {
    val saved by remember(worktree) { worktree?.let(graph.sessionTabs::watch) ?: MutableStateFlow<String?>(null) }.collectAsState()
    return readSavedOrder(saved)
}
