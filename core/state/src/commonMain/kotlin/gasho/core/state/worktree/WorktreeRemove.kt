// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionInfo
import gasho.core.state.route.Route

// Web の `apps/web/src/lib/worktree-remove.ts` の写し（Gasho.Web 26464e6）。worktree をセッションごと消す（worktree.remove）:
// 消せるか、一緒に終わるセッション、画面がそれを出しているか（出していればホームへ移る）。ドロワーの worktree の行のメニューが使う。

/**
 * worktree を消せない理由（人に見せる文）。消せるなら null。[repo] はリポジトリのフォルダー。
 * Web の `worktree-menu.tsx` は、git の worktree（[WorktreeSessions.subfolders]）のときだけ [WorktreeSessions.repoFolder] を渡し、
 * ほかは null を渡す。
 */
fun removeWorktreeProblem(machine: MachineInfo, path: String, repo: String?): String? {
    if (repo.truthy() == null) return "git のリポジトリの外のフォルダーは、Gasho からは削除できません。"
    if (path == repo) return "リポジトリの main の worktree（リポジトリのフォルダーそのもの）は削除できません。"
    if (!machine.connected) return "${machine.name} はオフラインです。"
    if (machine.canRemoveWorktree != true) return "${machine.name} の gasho-daemon は古いため、worktree を削除できません。gasho-daemon を更新してください。"
    return null
}

/** [dir] が [root] か、その中か。 */
fun isInsideFolder(dir: String, root: String): Boolean = dir == root || dir.startsWith(if (root.endsWith("/")) root else "$root/")

/** worktree と一緒に終わるセッション: フォルダーがその中にあるもの（Gasho から始めたものも、外で始めたものも）。 */
fun sessionsInWorktree(machine: MachineInfo, path: String): List<SessionInfo> = machine.sessions.filter { isInsideFolder(it.cwd, path) }

/** [route] が worktree を出しているか: その画面かプラグインのタブの画面、または [sessions]（消える前に中にあったセッション）のどれか。 */
fun showsWorktree(route: Route, machine: String, path: String, sessions: List<String>): Boolean = when (route) {
    is Route.Worktree -> route.machine == machine && route.path == path
    is Route.Session -> route.machine == machine && route.sessionId in sessions
    else -> false
}
