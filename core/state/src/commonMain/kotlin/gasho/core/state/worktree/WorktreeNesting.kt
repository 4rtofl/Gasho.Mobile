// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

// Web の `apps/web/src/lib/worktree-nesting.ts` の写し（Gasho.Web 26464e6）。
// ドロワーの worktree を、それを始めた worktree の下に入れる（4rtofl/Gasho.Legacy#301）。worktree を作ってセッションを始めた
// セッション（`gasho-daemon session launch`、#300）が、そのセッションの親（`SessionInfo.launchedBy`）で、親のフォルダー
// （`launchedBy.cwd`）がある worktree が、新しい worktree の親になる。孫も入れる。親が一覧に無い（消えた、絞り込みで外れた）
// worktree は、入れ子にしないときの場所に出す。入れ子にするかと畳んだ親は `NestingPrefs.kt`、セッションが無くなったあとの
// 親は `RememberedWorktrees.kt` が持つ。プラグインの分け方の中での入れ子（`nestCategories`）は、アプリではプラグインを
// 動かさないので写さない。

/** [path] が [folder] か、その中か。 */
private fun within(path: String, folder: String): Boolean =
    path == folder || path.startsWith(if (folder.endsWith("/")) folder else "$folder/")

/**
 * worktree のセッションを始めたフォルダー（セッションの `launchedBy.cwd`、始めた順で最初のもの）を、worktree の key ごとに。
 * そのようなセッションが無い worktree は入れない。
 */
fun launchFolders(worktrees: List<WorktreeSessions>): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    for (w in worktrees) {
        val cwd = w.sessions.firstNotNullOfOrNull { it.launchedBy?.cwd.truthy() }
        if (cwd != null) out[w.id] = cwd
    }
    return out
}

/**
 * 各 worktree を始めた worktree を、key ごとに: 同じ working server の worktree のうち、フォルダーが [folders]（[launchFolders]
 * と、この端末が覚えたもの）の cwd であるもの、またはそれを中に持つもの（git の worktree。中のフォルダーでもセッションが
 * 動く。いちばん深いもの）。自分は自分の親にならない。親をたどって輪になる（git では作れないが、フォルダーが使い回されると
 * 起きうる）ときは、輪のどこか 1 か所で切る。
 */
fun worktreeParents(worktrees: List<WorktreeSessions>, folders: Map<String, String>): Map<String, String> {
    val parents = LinkedHashMap<String, String>()
    for (w in worktrees) {
        val cwd = folders[w.id].truthy() ?: continue
        var best: WorktreeSessions? = null
        for (x in worktrees) {
            if (x === w || x.machine.id != w.machine.id) continue
            if (x.path != cwd && !(x.subfolders && within(cwd, x.path))) continue
            if (best == null || x.path.length > best.path.length) best = x
        }
        if (best != null) parents[w.id] = best.id
    }
    for (id in parents.keys.toList()) {
        val seen = hashSetOf(id)
        var at = parents[id]
        while (at != null && at !in seen) {
            seen += at
            at = parents[at]
        }
        // 輪の中の worktree だけ: 親をたどると輪に入る worktree は親を残し、輪は自分の所で切る。
        if (at == id) parents.remove(id)
    }
    return parents
}

/** 一覧の worktree の木: 一番上のものと、それぞれの子（一覧の順）。 */
data class WorktreeTree(
    val roots: List<String>,
    val children: Map<String, List<String>>,
)

/**
 * 出す順の [keys] を [parents]（[worktreeParents]）で入れ子にする: 親が [keys] にある worktree はその下に、ほかは一番上に。
 * 子どうしは [keys] の順のまま。
 */
fun nestWorktrees(keys: List<String>, parents: Map<String, String>): WorktreeTree {
    val present = keys.toHashSet()
    val children = LinkedHashMap<String, MutableList<String>>()
    val roots = mutableListOf<String>()
    for (k in keys) {
        val p = parents[k]
        if (p != null && p in present) children.getOrPut(p) { mutableListOf() }.add(k) else roots.add(k)
    }
    return WorktreeTree(roots, children)
}

/** worktree の子孫の key を、出す順（深さを先に）。 */
fun descendants(key: String, children: Map<String, List<String>>): List<String> =
    children[key].orEmpty().flatMap { listOf(it) + descendants(it, children) }

/** 畳んだ親（[key]）の下にまだ出す子: [open]（開いている worktree）がその中にあれば、そこへ行く途中の子。 */
fun shownWhileFolded(key: String, children: Map<String, List<String>>, open: String?): List<String> =
    children[key].orEmpty().filter { it == open || (open ?: "\u0000") in descendants(it, children) }
