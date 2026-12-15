// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.MachineInfo

// Web の `apps/web/src/lib/repo-unregister.ts` の写し（Gasho.Web 26464e6）。リポジトリを working server の登録から外す
// （repo.unregister）: 外せるか、外したあとにドロワーの一覧に何が残るか。フォルダーとファイルは残り、セッションも残るので、
// その worktree の行も（登録していないものとして）残る。セッションの無い worktree は一覧から消える。ただし、この端末が
// 覚えた worktree（`RememberedWorktrees.kt`）は残る。

/** [path] のリポジトリを [machine] から外せない理由（人に見せる文）。外せるなら null。 */
fun unregisterRepoProblem(machine: MachineInfo, path: String): String? {
    if (!machine.connected) return "${machine.name} はオフラインです。"
    val repos = machine.repos ?: return "${machine.name} の gasho-daemon は古いため、リポジトリの登録を外せません。gasho-daemon を更新してください。"
    if (repos.none { it.path == path }) return "${machine.name} に登録していないリポジトリです。"
    return null
}

/** リポジトリを working server から外したあとに、ドロワーの一覧に残るものと消えるもの。 */
data class UnregisterPlan(
    /** セッションがあるので一覧に残る worktree の数。 */
    val staying: Int,
    /** その中のセッションの数。 */
    val sessions: Int,
    /** 一覧から消える worktree（セッションの無いもの）の数。 */
    val leaving: Int,
)

fun unregisterRepoPlan(machines: List<MachineInfo>, remembered: List<RememberedWorktree>, machine: String, path: String): UnregisterPlan {
    fun of(ms: List<MachineInfo>) = worktreesByLastUse(ms, remembered).filter { it.machine.id == machine && it.repoFolder == path }
    val before = of(machines)
    val after = of(machines.map { m -> m.repos?.takeIf { m.id == machine }?.let { repos -> m.copy(repos = repos.filter { it.path != path }) } ?: m })
    val staying = after.filter { it.sessions.isNotEmpty() }
    // 数の差ではない: この端末が覚えた worktree のうち、git がもう出していないものは一覧に戻ってくる。
    val leaving = before.count { b -> after.none { it.id == b.id } }
    return UnregisterPlan(staying = staying.size, sessions = staying.sumOf { it.sessions.size }, leaving = leaving)
}
