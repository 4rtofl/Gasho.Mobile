// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.SessionInfo

// Web の `apps/web/src/lib/format.ts` の `basename`・`sessionLabel` の写し（Gasho.Web 26464e6）。

/** パスの最後の部分（後ろの `/` は無視する）。部分が無ければ、パスそのもの。 */
fun basename(p: String): String = p.split('/').lastOrNull { it.isNotEmpty() } ?: p

/**
 * セッションの名前。Gasho から始めたセッションは、付けた名前を、Claude Code が作った題より先に出す。
 * ほかは、題、名前、フォルダーの名前、id の先頭 8 文字の順。
 */
fun sessionLabel(s: SessionInfo): String {
    if (s.managed == true) s.name.truthy()?.let { return it }
    return s.title.truthy() ?: s.name.truthy() ?: basename(s.cwd).truthy() ?: s.sessionId.take(8)
}
