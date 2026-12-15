// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** タイルを動かしたときの行き先（Web の `sortable.test.ts` の格子の 2 つのテスト）。マスは 100 × 100、間は無し。 */
class GridIndexTest {
    /** Web のテストのホームのタイル（列・行）: 4 列の画面。 */
    private val desktop = linkedMapOf(
        "busy" to TileSpan(1), "waiting" to TileSpan(1), "idle" to TileSpan(1), "sent" to TileSpan(1),
        "sessions" to TileSpan(3), "notifications" to TileSpan(1, 2), "tokens" to TileSpan(1),
        "tokenBreakdown" to TileSpan(2), "operations" to TileSpan(2), "github" to TileSpan(1), "machines" to TileSpan(1),
    )

    /** 2 列の画面: 数のタイルが 1 列、ほかは 2 列。 */
    private val phone = desktop.mapValues { (id, _) -> if (id in setOf("busy", "waiting", "idle", "sent")) TileSpan(1) else TileSpan(2) }

    private val tiles = desktop.keys.toList()

    private fun place(order: List<String>, spans: Map<String, TileSpan>, columns: Int): List<Rect> {
        val s = order.map { spans.getValue(it) }
        return placeTiles(s, columns).mapIndexed { i, c ->
            Rect(c.column * 100f, c.row * 100f, (c.column + s[i].columns) * 100f, (c.row + s[i].rows) * 100f)
        }
    }

    @Test
    fun 指の下のタイルの前半なら前に_後半なら後ろに入る() {
        val rects = place(tiles, desktop, 4)
        // 「作業中」を「確認待ち」の左半分に持っていっても動かず、真ん中を越えると後ろに入る。
        assertEquals(0, gridIndex(rects, 0, Offset(120f, 50f), 400f))
        assertEquals(1, gridIndex(rects, 0, Offset(180f, 50f), 400f))
        // 「送った指示」を「作業中」の左半分に持っていくと先頭に、「作業中」を「セッション」の右半分に持っていくとその後ろに入る。
        assertEquals(0, gridIndex(rects, 3, Offset(20f, 50f), 400f))
        assertEquals(4, gridIndex(rects, 0, Offset(290f, 150f), 400f))
        // 自分の場所の上なら元の場所、空いたマスの上なら並びを変えない。
        assertEquals(2, gridIndex(rects, 2, Offset(250f, 50f), 400f))
        assertNull(gridIndex(rects, 0, Offset(450f, 50f), 400f))
        // スマホでは、格子の幅いっぱいのタイルは上半分と下半分で分ける。
        val p = place(tiles, phone, 2)
        assertEquals(3, gridIndex(p, 0, Offset(150f, 220f), 200f))
        assertEquals(4, gridIndex(p, 0, Offset(50f, 280f), 200f))
    }

    @Test
    fun 行き先は動かし始めたときの場所で決め_指を止めれば並びは行き来しない() {
        // 「作業中」を 3 行目の右に止める。今の場所で決めると、「通知」の前に入ると指の下に「トークンの内訳」が来て、その後ろに入り、
        // また「通知」の前に入り、を繰り返す。
        val p = Offset(305f, 205f)
        var order = tiles
        val seen = mutableListOf<String>()
        repeat(6) {
            val from = order.indexOf("busy")
            val to = gridIndex(place(order, desktop, 4), from, p, 400f)
            if (to == null || to == from) return@repeat
            order = order.toMutableList().apply { add(to, removeAt(from)) }
            seen += order.joinToString(" ")
        }
        assertTrue(seen.toSet().size < seen.size, "今の場所で決めると、並びが行き来する: $seen")
        // 動かし始めたときの場所で決めれば、行き先は指の位置だけで決まる。
        assertEquals(4, gridIndex(place(tiles, desktop, 4), 0, p, 400f))
    }
}
