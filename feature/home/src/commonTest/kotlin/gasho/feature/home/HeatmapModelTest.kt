// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import gasho.core.protocol.TokenDay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ヒートマップの週の数・マスの大きさ・まとめ・月の名前・マスの場所（Web の `token-heatmap.test.tsx` の、絵に描く前の計算）。 */
class HeatmapModelTest {
    private fun model(width: Float, data: List<TokenDay>, end: String = "2026-11-18"): HeatmapModel {
        val cols = heatmapColumns(width)
        return heatmapModel(data, end, cols, heatmapCell(width, cols))
    }

    @Test
    fun 幅が広いと_1年分を並べ_まとめと今日のマスの説明を日本語で書く() {
        val m = model(900f, listOf(TokenDay("2026-11-18", 76_000)))
        assertEquals(53, m.cols)
        assertEquals("過去1年", m.span)
        assertEquals(76_000.0, m.total)
        assertTrue(m.months.any { it.second == "11月" }, "月の名前: ${m.months}")
        // 今日（水曜日）は、いちばん右の週の上から 4 つ目。
        val today = assertNotNull(m.at(m.cols - 1, 3))
        assertEquals("2026年11月18日(水)", today.title)
        assertEquals(76_000.0, today.v)
        assertEquals(today, m.best)
        // 今日より後の日は描かない。
        assertNull(m.at(m.cols - 1, 4))
    }

    @Test
    fun 幅が狭いと_古い週を省き_今日を残す() {
        val m = model(300f, listOf(TokenDay("2026-11-18", 5)))
        assertTrue(m.cols < 53)
        assertTrue(m.cells.size < 53 * 7)
        assertTrue(m.x(m.cols - 1) + m.cell <= 300f, "右の端: ${m.x(m.cols - 1) + m.cell}")
        assertEquals(1, m.cells.count { m.level(it.v) != 0 })
        assertEquals("過去 ${(m.cols / 4.345).let { kotlin.math.round(it).toInt() }} か月", m.span)
    }

    @Test
    fun マスの大きさは_16dp_まで_週は_11dp_のマスが入るだけ() {
        assertEquals(16f, heatmapCell(2_000f, heatmapColumns(2_000f)))
        // 曜日の名前の 20dp を除いた幅に、11dp のマスと 3dp の間が 22 個入るのは 325dp から。
        assertEquals(22, heatmapColumns(325f))
        assertEquals(21, heatmapColumns(324f))
    }

    @Test
    fun 押した所のマスを探す_マスの間や今日より後は無い() {
        val m = model(900f, listOf(TokenDay("2026-11-18", 76_000)))
        val c = m.cols - 1
        assertEquals("2026年11月18日(水)", m.locate(m.x(c) + m.cell / 2, m.y(3) + m.cell / 2)?.title)
        assertNull(m.locate(m.x(c) + m.cell / 2, m.y(5) + m.cell / 2), "今日より後")
        assertNull(m.locate(5f, m.y(3)), "曜日の名前の所")
    }

    @Test
    fun 量の色は_使った日の_4_分位で分ける() {
        val days = (1..8).map { TokenDay("2026-11-${it + 10}", it * 10L) }
        val m = model(900f, days)
        assertEquals(0, m.level(0.0))
        assertEquals(1, m.level(10.0))
        assertEquals(4, m.level(80.0))
    }

    @Test
    fun 月の繰り上がりも_Date_UTC_と同じに読む() {
        assertEquals(heatDayOf("2026-12-01"), heatDayOf("2026-11-31"))
        assertNull(heatDayOf("2026/11/18"))
    }
}
