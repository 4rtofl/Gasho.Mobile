// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.graph

import gasho.core.protocol.GitCommit
import kotlin.test.Test
import kotlin.test.assertEquals

// Web の `test/graph-layout.test.ts` の写し（Gasho.Web de26cba）。
class GraphLayoutTest {
    private fun c(hash: String, vararg parents: String) = GitCommit(hash = hash, parents = parents.toList(), subject = "", author = "", at = 0, refs = emptyList())

    private fun row(col: Int, through: List<Int>, into: List<Int>, out: List<Int>) = GraphRow(col, through, into, out)

    @Test
    fun 一本の履歴は_一つの線に収まる() {
        val (rows, width) = layoutGraph(listOf(c("c3", "c2"), c("c2", "c1"), c("c1")))
        assertEquals(1, width)
        assertEquals(listOf(row(0, listOf(), listOf(), listOf(0)), row(0, listOf(), listOf(0), listOf(0)), row(0, listOf(), listOf(0), listOf())), rows)
    }

    @Test
    fun マージは二つ目の親に線を開き_共通の親でまた合わさる() {
        val (rows, width) = layoutGraph(listOf(c("m", "a", "b"), c("a", "base"), c("b", "base"), c("base")))
        assertEquals(2, width)
        assertEquals(
            listOf(
                row(0, listOf(), listOf(), listOf(0, 1)),
                row(0, listOf(1), listOf(0), listOf(0)),
                row(1, listOf(0), listOf(1), listOf(1)),
                row(0, listOf(), listOf(0, 1), listOf()),
            ),
            rows,
        )
    }

    @Test
    fun 同じ親の二つの先端は別の線になり_空いた線はまた使う() {
        val (rows) = layoutGraph(listOf(c("x", "base"), c("y", "base"), c("base", "root"), c("z", "root"), c("root")))
        assertEquals(listOf(0, 1, 0, 1, 0), rows.map { it.col })
        assertEquals(row(0, listOf(), listOf(0, 1), listOf(0)), rows[2])
        // z は、base が空けた線 1 から始まる。
        assertEquals(row(1, listOf(0), listOf(), listOf(1)), rows[3])
    }

    @Test
    fun 親を待っている線へのマージは_その線に合わさる() {
        val (rows) = layoutGraph(listOf(c("m", "a", "base"), c("b", "base"), c("a", "base"), c("base")))
        // m の二つ目の親が線 1 を開き、b は線 2 の新しい先端で、三つの線が base で合わさる。
        assertEquals(row(0, listOf(), listOf(), listOf(0, 1)), rows[0])
        assertEquals(row(2, listOf(0, 1), listOf(), listOf(2)), rows[1])
        assertEquals(row(0, listOf(), listOf(0, 1, 2), listOf()), rows[3])
    }

    @Test
    fun 一覧より先の親の線は_下まで続く() {
        val (rows, width) = layoutGraph(listOf(c("m", "a", "old"), c("a", "older")))
        assertEquals(2, width)
        assertEquals(row(0, listOf(1), listOf(0), listOf(0)), rows[1])
    }
}
