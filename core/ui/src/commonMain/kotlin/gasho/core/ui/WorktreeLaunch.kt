// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import gasho.core.protocol.CommandResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * worktree の一番上のフォルダーでセッションを始めて開く途中か、始められなかった理由（Web の `components/session-tabs.tsx` の
 * `useWorktreeLaunch`、Gasho.Web de26cba）。セッションの画面と worktree の画面のタブの行が使う。始まったセッションは、
 * 頼んだ画面が出ているあいだだけ開く（出ていなければ、頼んだ処理が止まる）。
 */
@Stable
class WorktreeLaunch internal constructor(private val scope: CoroutineScope) {
    var launching by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /**
     * [run] でセッションを始め、始まったら [onLaunched]。Claude Code がフォルダーを信頼するか聞いたら [onAskTrust]
     * （信頼のダイアログで聞き直す）。[onAskTrust] が無ければ、始められなかった理由として出す。
     */
    fun launch(run: suspend () -> CommandResult, onLaunched: (sessionId: String) -> Unit, onAskTrust: ((warnings: List<String>) -> Unit)?) {
        if (launching) return
        launching = true
        error = null
        scope.launch {
            val r = run()
            launching = false
            val id = r.sessionId
            when {
                r.ok && id != null -> onLaunched(id)
                r.needsTrust == true && onAskTrust != null -> onAskTrust(r.trustWarnings.orEmpty())
                else -> error = r.error ?: "起動できませんでした。"
            }
        }
    }
}

/** [worktreeId] の worktree で始める [WorktreeLaunch]。worktree が変わったら、前の途中と理由は捨てる。 */
@Composable
fun rememberWorktreeLaunch(worktreeId: String): WorktreeLaunch {
    val scope = rememberCoroutineScope()
    return remember(worktreeId) { WorktreeLaunch(scope) }
}
