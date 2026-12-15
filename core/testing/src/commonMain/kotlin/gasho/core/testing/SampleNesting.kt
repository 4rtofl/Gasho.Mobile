// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.testing

import gasho.core.protocol.SessionParent
import gasho.core.state.AppState

/**
 * 見本（[SampleWorld]）の worktree [children]（フォルダー）のセッションを、[parent] のフォルダーで動くセッションが始めたことにする。
 * Web の見本に入れ子の worktree は無いので、入れ子を試すときに使う。
 */
fun AppState.startedFrom(parent: String, vararg children: String): AppState = copy(
    machines = machines.map { m ->
        m.copy(
            sessions = m.sessions.map { s ->
                if (s.worktree?.path in children) s.copy(launchedBy = SessionParent(sessionId = "parent", cwd = parent)) else s
            },
        )
    },
)
