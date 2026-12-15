// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.sidebar

import gasho.core.protocol.SessionCommand
import gasho.core.state.AppStore
import gasho.core.state.prefs.WorktreeListPrefs
import gasho.core.state.route.Navigator
import gasho.core.state.route.Route
import gasho.core.state.worktree.sessionsInWorktree
import gasho.core.state.worktree.showsWorktree
import kotlin.time.Duration.Companion.seconds

/** Gasho サーバーが待つより少し長く待つ（セッションを終えてから、git がフォルダーを消す）。 */
private val REMOVE_WAIT = 160.seconds

/**
 * worktree を、中のセッションと一緒に削除する（Web の `components/worktree-menu.tsx` の `removeWorktree`）。
 * 消えたら、ドロワーが覚えた worktree から外し、今の画面がその worktree（画面・中のセッション）を出していればホームに入れ替え、
 * Gasho サーバーからの注意があれば [showNotice] で画面の上に出す。[branch] があれば、ローカルのブランチも消す。
 * [force] なら、消えてしまう変更があっても消す。
 */
suspend fun removeWorktree(
    store: AppStore,
    prefs: WorktreeListPrefs,
    navigator: Navigator,
    machine: String,
    path: String,
    branch: String?,
    force: Boolean,
    showNotice: (String) -> Unit,
): RemoveOutcome {
    // 消す前の一覧から: 消えると、中のセッションは一覧から無くなる。
    val inside = store.state.value.machines.firstOrNull { it.id == machine }
        ?.let { m -> sessionsInWorktree(m, path).map { it.sessionId } }
        .orEmpty()
    val sent = store.sendCommand(machine, SessionCommand.WorktreeRemove(path = path, branch = branch, force = force.takeIf { it }), REMOVE_WAIT)
    val result = sent.result
    if (!result.ok) {
        return RemoveOutcome.Failed(
            error = result.error ?: "削除できませんでした。",
            changes = result.changes?.let { Changes(it.uncommitted, it.unpushed) },
            ended = result.ended.orEmpty(),
        )
    }
    prefs.forget(machine, path)
    if (showsWorktree(navigator.current, machine, path, inside + result.ended.orEmpty())) navigator.go(Route.Home, replace = true)
    result.warning?.let(showNotice)
    return RemoveOutcome.Removed
}
