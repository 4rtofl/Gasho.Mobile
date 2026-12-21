// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

// Web の `apps/web/src/lib/order.ts` の写し（Gasho.Web 6eaa88c。[arrangeTabs] は 4e567f7）。ドラッグで並べたドロワーの worktree の並び、
// ホームのタイルの並びと、タブを固定したときに並べたセッションのタブの並び。
// Web はブラウザーの localStorage に置き、アプリは同じキーで端末の設定に置く（`gasho.core.state.prefs`）。保存した並びが無ければ、
// worktree は最後に使った順、タイルは既定の順、タブは始めた順にする。

/** ドロワーの worktree をドラッグで並べた並びを保存するキー（Web の `App.tsx` の `WORKTREE_ORDER_KEY`）。中身は worktree の id の JSON の配列。 */
const val WORKTREE_ORDER_KEY = "gasho.worktreeOrder"

/** 保存する並びの id の数の上限（終わったセッションの id から落とす）。 */
const val MAX_SAVED = 200

/** 保存した並びを読む。文字列だけの JSON の配列でなければ、保存した並びは無い（null）。 */
fun readSavedOrder(saved: String?): List<String>? = saved?.let(::parseSaved).stringList()

/** 保存する文字列。null は、保存した並びを消す（最後に使った順に戻す）。 */
fun writeSavedOrder(ids: List<String>?): String? = ids?.let(::jsonOfStrings)

/**
 * 保存した並びにした id。保存した並びに無いもの（そのあとに始めた、またはセッションを初めて持った worktree）は、
 * 渡した順（最後に使った順）で先に置く。今無い id は出さない。
 */
fun arrangeSessions(ids: List<String>, saved: List<String>?): List<String> {
    if (saved == null) return ids.toList()
    val shown = ids.toHashSet()
    val placed = saved.toHashSet()
    return ids.filter { it !in placed } + saved.filter { it in shown }.distinct()
}

/**
 * 保存した並びにした worktree のタブ（Web の `arrangeTabs`）。保存した並びに無いタブ（そのあとに始めた、またはフォークしたセッション）は、
 * 渡した順（始めた順）で後ろ（「＋」の前）に置く。今無い id は出さない。
 */
fun arrangeTabs(ids: List<String>, saved: List<String>?): List<String> {
    if (saved == null) return ids.toList()
    val shown = ids.toHashSet()
    val placed = saved.toHashSet()
    return saved.filter { it in shown }.distinct() + ids.filter { it !in placed }
}

/**
 * [id] を [before] の場所に戻した [ids]（Web の `putBack`）: [before] で [id] の後ろにあったもののうち、[ids] にある最初のものの前に置く。
 * 1 つも無ければ最後。ほかは、[before] のあとにどう動いても [ids] の順のまま。
 */
fun putBack(ids: List<String>, id: String, before: List<String>): List<String> {
    val followed = before.drop(before.indexOf(id) + 1).toHashSet()
    val rest = ids.filter { it != id }
    val at = rest.indexOfFirst { it in followed }
    return if (at < 0) rest + id else rest.take(at) + id + rest.drop(at)
}

/**
 * 出している id を [ids] の順に並べたあとに保存する並び: その順のあとに、保存した並びのうち今出していないものを、合わせて
 * [MAX_SAVED] まで。出しているものは全部残す（落とすと、次に [arrangeSessions] で先頭に来るため）。
 */
fun rememberSessions(ids: List<String>, saved: List<String>?): List<String> {
    val shown = ids.toHashSet()
    return ids + saved.orEmpty().filter { it !in shown }.take(maxOf(0, MAX_SAVED - ids.size))
}

/**
 * 一覧の一部（1 つのリポジトリに絞り込んだもの）を [ids] の順に並べたときの、一覧の全部の並び: 出しているものは、
 * 出しているものの場所に順に入り、ほかはその場に残る。
 */
fun reorderShown(all: List<String>, ids: List<String>): List<String> {
    val shown = ids.toHashSet()
    var next = 0
    return all.map { id -> if (id in shown) ids.getOrNull(next++) ?: id else id }
}

/** [a] と [b] が、同じ id を同じ順に持つ（Web の `sameOrder`）。 */
fun sameOrder(a: List<String>, b: List<String>): Boolean = a == b

/**
 * 保存した並び [saved] にしたタイル（Web の `arrangeTiles`）。保存した並びに無いタイル（あとから Gasho が足したもの）は、
 * 既定の並び [defaults] でその前にあるタイルのすぐ後ろに置く（前に無ければ先頭）。もうタイルでない id と、2 度目の id は外す。
 */
fun arrangeTiles(defaults: List<String>, saved: List<String>?): List<String> {
    if (saved == null) return defaults.toList()
    val known = defaults.toHashSet()
    val result = saved.filter { it in known }.distinct().toMutableList()
    defaults.forEachIndexed { i, id ->
        if (id in result) return@forEachIndexed
        val before = defaults.subList(0, i).lastOrNull { it in result }
        result.add(if (before == null) 0 else result.indexOf(before) + 1, id)
    }
    return result
}
