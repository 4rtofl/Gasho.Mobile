package gasho.core.state.worktree

// Web の `apps/web/src/lib/order.ts` の写し（Gasho.Web 26464e6）。ドラッグで並べたドロワーの worktree の並び。
// Web はブラウザーの localStorage に置き、アプリは同じキーで端末の設定に置く（読み書きは画面の側）。保存した並びが無ければ、
// 最後に使った順にする。ホームのタイルの並び（`arrangeTiles`）は回 3 で写す。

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
