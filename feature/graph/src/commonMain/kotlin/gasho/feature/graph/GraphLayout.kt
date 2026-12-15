// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.graph

import gasho.core.protocol.GitCommit

// Web の `lib/graph-layout.ts` の写し（Gasho.Web de26cba）。ブランチのグラフの、commit を線に置く。commit は新しい順で、
// 子は親より前に来る（git log --topo-order）。線はそれぞれ 1 つの commit を待つ。commit は、それを待つ一番左の線に置き、
// 線は終わるまで同じ列にいて、空いた列は次の新しい線が使う。

/** 1 行（1 つの commit）の線。 */
data class GraphRow(
    /** commit の点の列。 */
    val col: Int,
    /** 点に触れずにこの行を通る線。 */
    val through: List<Int>,
    /** 上から点で終わる線（commit の子）。上に子があれば [col] も入る。 */
    val into: List<Int>,
    /** 点から下へ、親に向かう線。最初の親は [col] のまま。 */
    val out: List<Int>,
)

/** 並べた行と、一番広い行の線の数。 */
data class GraphLayout(val rows: List<GraphRow>, val width: Int)

fun layoutGraph(commits: List<GitCommit>): GraphLayout {
    val lanes = mutableListOf<String?>()
    val rows = mutableListOf<GraphRow>()
    var width = 1
    fun freeLane(): Int = lanes.indexOf(null).let { if (it == -1) lanes.size else it }
    fun put(k: Int, hash: String) {
        if (k == lanes.size) lanes.add(hash) else lanes[k] = hash
    }

    for (c in commits) {
        val into = mutableListOf<Int>()
        val through = mutableListOf<Int>()
        lanes.forEachIndexed { i, h ->
            if (h == c.hash) into.add(i) else if (h != null) through.add(i)
        }
        val col = into.firstOrNull() ?: freeLane()
        for (i in into) lanes[i] = null

        val out = mutableListOf<Int>()
        c.parents.forEachIndexed { n, p ->
            val k = if (n == 0) {
                col
            } else {
                // マージ: この親を待っている線に合わせる。無ければ新しい線を開く。
                lanes.indexOf(p).let { if (it == -1) freeLane() else it }
            }
            put(k, p)
            if (k !in out) out.add(k)
        }
        while (lanes.isNotEmpty() && lanes.last() == null) lanes.removeAt(lanes.lastIndex)

        width = maxOf(width, col + 1, (out.maxOrNull() ?: -1) + 1, (through.maxOrNull() ?: -1) + 1)
        rows.add(GraphRow(col, through, into, out))
    }
    return GraphLayout(rows, width)
}
