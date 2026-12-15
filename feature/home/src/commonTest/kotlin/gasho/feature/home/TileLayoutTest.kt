// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** タイルの格子の置き方、線のグラフの点と曲線、数のタイルの増減。 */
class TileLayoutTest {
    /** ホームのタイルの並び（作業中・確認待ち・待機中・送った指示・セッション・通知・working server・メモリ）。 */
    private val home = listOf(
        TileSize.Stat to false, TileSize.Stat to false, TileSize.Stat to false, TileSize.Stat to false,
        TileSize.Large to false, TileSize.Small to true, TileSize.Small to false, TileSize.Small to false,
    )

    private fun place(columns: Int) = placeTiles(home.map { (size, tall) -> tileSpan(size, tall, columns) }, columns)

    @Test
    fun 列の数はホームの幅で決まる() {
        assertEquals(2, tileColumns(361.dp))
        assertEquals(3, tileColumns(662.dp))
        assertEquals(4, tileColumns(888.dp))
        assertEquals(5, tileColumns(1114.dp))
    }

    @Test
    fun _2列では数のタイルを2つずつ並べ_ほかは1つずつ() {
        assertEquals(
            listOf(GridCell(0, 0), GridCell(0, 1), GridCell(1, 0), GridCell(1, 1), GridCell(2, 0), GridCell(3, 0), GridCell(4, 0), GridCell(5, 0)),
            place(2),
        )
        assertEquals(TileSpan(2, 1), tileSpan(TileSize.Small, tall = true, columns = 2))
    }

    @Test
    fun _3列では通知が2行を取り_横の空きに次のタイルが入る() {
        assertEquals(
            listOf(GridCell(0, 0), GridCell(0, 1), GridCell(0, 2), GridCell(1, 0), GridCell(1, 1), GridCell(2, 0), GridCell(2, 1), GridCell(2, 2)),
            place(3),
        )
        assertEquals(TileSpan(1, 2), tileSpan(TileSize.Small, tall = true, columns = 3))
    }

    @Test
    fun 置けない空きには戻らない() {
        // 数のタイルの右に 2 列のタイルは入らないので次の行に置き、その次の数のタイルは、前の行の空きに戻らない。
        assertEquals(listOf(GridCell(0, 0), GridCell(1, 0), GridCell(2, 0)), placeTiles(listOf(TileSpan(1), TileSpan(2), TileSpan(1)), 2))
    }

    @Test
    fun 値がみな同じなら_線は下に並ぶ() {
        val pts = sparkPoints(List(12) { 0.0 }, width = 110f, height = 52f, padTop = 8f, padBottom = 6f)
        assertEquals(12, pts.size)
        assertTrue(pts.all { it.y == 46f })
        assertEquals(0f, pts.first().x)
        assertEquals(110f, pts.last().x)
    }

    @Test
    fun 曲線は隣の点より上や下に膨らまない() {
        val pts = sparkPoints(listOf(0.0, 5.0, 5.0, 1.0, 4.0, 0.0), width = 100f, height = 52f, padTop = 8f, padBottom = 6f)
        val curve = monotoneCurve(pts)
        assertEquals(pts.size - 1, curve.size)
        var from: Offset = pts.first()
        for (c in curve) {
            val lo = minOf(from.y, c.end.y)
            val hi = maxOf(from.y, c.end.y)
            assertTrue(c.c1.y in lo..hi && c.c2.y in lo..hi, "制御点 $c が $lo..$hi の外")
            from = c.end
        }
        // 同じ値が続く区間は、まっすぐ。
        assertEquals(curve[1].c1.y, curve[1].end.y)
    }

    @Test
    fun 増減は前の期間と比べた割合を_0_1の位に丸める() {
        assertEquals(StatDelta(200.0, null), statDelta(60.0, 20.0, GoodWhen.Neither))
        assertEquals(StatDelta(-12.3, false), statDelta(8.77, 10.0, GoodWhen.Up))
        assertEquals(StatDelta(-12.3, true), statDelta(8.77, 10.0, GoodWhen.Down))
        assertEquals(StatDelta(0.0, null), statDelta(10.0, 10.0, GoodWhen.Up))
        assertNull(statDelta(10.0, 0.0, GoodWhen.Up))
        assertNull(statDelta(10.0, null, GoodWhen.Up))
    }

    @Test
    fun 割合の文字は10より小さければ0_1の位まで() {
        assertEquals("200%", percentText(200.0))
        assertEquals("12%", percentText(12.3))
        assertEquals("3.5%", percentText(3.5))
        assertEquals("0.0%", percentText(0.0))
        assertEquals("、前の24時間と比べて 減少 12%", StatDelta(-12.3, false).spoken("前の24時間と比べて"))
        assertEquals("、変化なし 0.0%", StatDelta(0.0, null).spoken(null))
    }
}
