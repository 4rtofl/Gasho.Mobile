// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.worktree

import gasho.core.client.SESSION_TAB_PIN
import gasho.core.state.AppState
import gasho.core.state.betaEnabled
import gasho.core.state.SessionKey
import gasho.core.state.prefs.DismissedOutside
import gasho.core.state.prefs.dismissedOf
import gasho.core.state.worktree.RememberedWorktree
import gasho.core.state.worktree.WorktreeSessions
import gasho.core.state.worktree.sessionToOpen
import gasho.core.state.worktree.showsAgents
import gasho.core.state.worktree.unreadSessions
import gasho.core.state.worktree.worktreeKey
import gasho.core.state.worktree.worktreesByLastUse

/** worktree の画面（Web の `views/worktree.tsx` の `WorktreeView`）に出すもの。 */
sealed interface WorktreeUiState {
    /** サイドバーに無い worktree。[loading]: Gasho サーバーの最初の snapshot の前で、まだどの worktree も分からない。 */
    data class NotFound(val loading: Boolean) : WorktreeUiState

    /** セッションのある worktree。代わりにセッション [sessionId] を開く（ここで始めたものも、ほかで始めたものも）。 */
    data class Redirect(val sessionId: String) : WorktreeUiState

    /** セッションの無い worktree。[dismissedOutside]: この端末で「Gasho の外で…」の帯を閉じた会話。 */
    data class Shown(
        val worktree: WorktreeSessions,
        val connected: Boolean,
        val unread: Set<SessionKey>,
        val marks: Boolean,
        /** タブの固定（Beta 機能 session-tab-pin）が有効か。 */
        val pins: Boolean,
        val dismissedOutside: List<String>,
        val canLaunch: Boolean,
    ) : WorktreeUiState
}

/**
 * working server [machine] のフォルダー [path] の worktree の画面。セッションの無い worktree は、この端末が覚えたもの
 * （[remembered]）も探す。セッションがあれば、最後に開いたもの（[lastOpened]）か最後に使ったものを開く。プラグインの画面
 * （[view]）を出すときは、セッションを開かない。
 */
fun worktreeUiState(
    state: AppState,
    machine: String,
    path: String,
    remembered: List<RememberedWorktree>,
    dismissed: List<DismissedOutside>,
    lastOpened: Map<String, String>,
    view: Boolean = false,
): WorktreeUiState {
    val w = worktreesByLastUse(state.machines, remembered).firstOrNull { it.id == worktreeKey(machine, path) }
        ?: return WorktreeUiState.NotFound(loading = !state.synced)
    if (!view) sessionToOpen(w, lastOpened)?.let { return WorktreeUiState.Redirect(it.sessionId) }
    return WorktreeUiState.Shown(
        worktree = w,
        connected = state.connected,
        unread = unreadSessions(state.notifications),
        marks = showsAgents(state.machines),
        pins = state.betaEnabled(SESSION_TAB_PIN),
        dismissedOutside = dismissed.dismissedOf(w.id),
        canLaunch = w.machine.connected && w.machine.canLaunch == true,
    )
}
