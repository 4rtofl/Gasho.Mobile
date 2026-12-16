// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.visuals

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * 返答の `gasho-ui` のブロックの読み取りと、部品ごとの表、`format` の表記（試作の `common/visuals/table.ts`・`format.ts`）。
 * 見本（fixtures.json）での確かめは jvmTest の ReplyVisualFixturesTest。
 */
class ReplyVisualTest {
    private fun read(code: String): ReplyVisual = assertNotNull(readReplyVisual(code), "表にならない: $code")

    // ---- format ----

    @Test
    fun number_は小数_1_桁まで_3_桁ごとに区切り_単位を空白で付ける() {
        assertEquals("1,234.6", formatValue(1234.56, null))
        assertEquals("23 本", formatValue(23.0, VisualFormat(unit = "本")))
        assertEquals("1,234.568", formatValue(1234.5678, VisualFormat(digits = 3)))
        assertEquals("-2", formatValue(-2.0, VisualFormat(style = "number")))
        assertEquals("1.2万 件", formatValue(12_345.0, VisualFormat(compact = true, unit = "件")))
        assertEquals("1234.6", formatValue(1234.56, VisualFormat(compact = true)))
        assertEquals("3.5億", formatValue(345_000_000.0, VisualFormat(compact = true)))
    }

    @Test
    fun percent_は小数_1_桁まで() {
        assertEquals("12.3%", formatValue(12.345, VisualFormat(style = "percent")))
        assertEquals("12.35%", formatValue(12.345, VisualFormat(style = "percent", digits = 2)))
        assertEquals("100%", formatValue(100.0, VisualFormat(style = "percent")))
    }

    @Test
    fun currency_は既定が円で_円は小数を出さない() {
        assertEquals("￥4,010", formatValue(4010.0, VisualFormat(style = "currency")))
        assertEquals("-￥1,235", formatValue(-1234.5, VisualFormat(style = "currency", currency = "JPY")))
        assertEquals("￥1,234.5", formatValue(1234.5, VisualFormat(style = "currency", currency = "JPY", digits = 2)))
        assertEquals("$1,234.50", formatValue(1234.5, VisualFormat(style = "currency", currency = "USD")))
        assertEquals("$1,235", formatValue(1234.5, VisualFormat(style = "currency", currency = "USD", digits = 0)))
        assertEquals("€3.00", formatValue(3.0, VisualFormat(style = "currency", currency = "EUR")))
        assertEquals("CHF 3.00", formatValue(3.0, VisualFormat(style = "currency", currency = "CHF")))
        assertEquals("￥123.5万", formatValue(1_234_567.0, VisualFormat(style = "currency", compact = true)))
        assertEquals("$123.5万", formatValue(1_234_567.0, VisualFormat(style = "currency", currency = "USD", compact = true)))
    }

    @Test
    fun duration_は秒を_分と秒_時間と分で書く() {
        assertEquals("45 秒", formatValue(45.4, VisualFormat(style = "duration")))
        assertEquals("8 分 20 秒", formatValue(500.0, VisualFormat(style = "duration")))
        assertEquals("5 分", formatValue(300.0, VisualFormat(style = "duration")))
        assertEquals("3 時間 12 分", formatValue(11_520.0, VisualFormat(style = "duration")))
        assertEquals("2 時間", formatValue(7_200.0, VisualFormat(style = "duration")))
        // 真ん中は大きい方へ丸める（Math.round）。
        assertEquals("1 分", formatValue(59.5, VisualFormat(style = "duration")))
    }

    // ---- 部品ごとの表 ----

    @Test
    fun stat_card_は項目_値_前の値_期間_項目ごとの_format() {
        val v = read(
            """{"v":1,"component":"stat-card","format":{"unit":"本"},"stats":[
              {"label":"マージした PR","value":23,"previous":17,"period":"12/5〜12/11"},
              {"label":"所要時間","value":500,"format":{"style":"duration"}}]}""",
        )
        assertEquals("Stat Card", v.title)
        assertEquals(listOf("項目", "値", "前の値", "期間"), v.table.head)
        assertEquals(listOf(false, true, true, false), v.table.numeric)
        assertEquals(listOf(listOf("マージした PR", "23 本", "17 本", "12/5〜12/11"), listOf("所要時間", "8 分 20 秒", "", "")), v.table.rows)
    }

    @Test
    fun bar_chart_は系列ごとの値_stacked_なら合計() {
        val grouped = read(
            """{"component":"bar-chart","title":"t","series":[{"key":"a","label":"A"},{"key":"b","label":"B"}],
              "data":[{"label":"x","a":1,"b":2},{"label":"y","a":3}]}""",
        )
        assertEquals(listOf("項目", "A", "B"), grouped.table.head)
        assertEquals(listOf(listOf("x", "1", "2"), listOf("y", "3", "0")), grouped.table.rows)
        val stacked = read(
            """{"component":"bar-chart","variant":"stacked","series":[{"key":"a","label":"A"},{"key":"b","label":"B"}],
              "data":[{"label":"x","a":1,"b":2}]}""",
        )
        assertEquals(listOf("項目", "A", "B", "合計"), stacked.table.head)
        assertEquals(listOf(false, true, true, true), stacked.table.numeric)
        assertEquals(listOf(listOf("x", "1", "2", "3")), stacked.table.rows)
    }

    @Test
    fun donut_chart_は値と割合と合計() {
        val v = read("""{"component":"donut-chart","format":{"unit":"件"},"data":[{"label":"a","value":1},{"label":"b","value":2}]}""")
        assertEquals(listOf(listOf("a", "1 件", "33.3%"), listOf("b", "2 件", "66.7%")), v.table.rows)
        assertEquals("合計 3 件", v.table.note)
    }

    @Test
    fun funnel_chart_は前の段階からと最初から_途中で増えても読める() {
        val v = read("""{"component":"funnel-chart","stages":[{"label":"招待","value":40},{"label":"登録","value":31},{"label":"利用","value":36}]}""")
        assertEquals(listOf("段階", "数", "前の段階から", "最初から"), v.table.head)
        assertEquals(
            listOf(listOf("招待", "40", "", "100%"), listOf("登録", "31", "77.5%", "77.5%"), listOf("利用", "36", "116.1%", "90%")),
            v.table.rows,
        )
    }

    @Test
    fun interactive_area_chart_は既定の期間の直近_14_点() {
        val points = (1..20).joinToString(",") { """{"date":"2026-01-${it.toString().padStart(2, '0')}","value":$it}""" }
        val v = read("""{"component":"interactive-area-chart","defaultRange":"30D","ranges":{"7D":[{"date":"2026-01-01","value":1}],"30D":[$points]}}""")
        assertEquals(14, v.table.rows.size)
        assertEquals(listOf("2026-01-07", "7"), v.table.rows.first())
        assertEquals(listOf("2026-01-20", "20"), v.table.rows.last())
        assertEquals("期間「30D」を表にしています（ほかに 7D）。直近の 14 点だけ（全 20 点）", v.table.note)
        // 既定の期間が無ければ最初の期間。
        val first = read("""{"component":"interactive-area-chart","defaultRange":"90D","ranges":{"7D":[{"date":"2026-01-01","value":1}]}}""")
        assertEquals(listOf(listOf("2026-01-01", "1")), first.table.rows)
        assertNull(first.table.note)
    }

    @Test
    fun activity_heatmap_は多い_7_日と合計() {
        val days = (1..9).joinToString(",") { """{"date":"d$it","value":${if (it == 2) 0 else it}}""" }
        val v = read("""{"component":"activity-heatmap","unit":"コミット","days":[$days]}""")
        assertEquals(listOf("日付", "コミット"), v.table.head)
        assertEquals(listOf("d9", "d8", "d7", "d6", "d5", "d4", "d3"), v.table.rows.map { it[0] })
        assertEquals("d1 〜 d9：合計 43、8 日に活動（多い 7 日を表にしています）", v.table.note)
    }

    @Test
    fun traffic_card_は最初の期間の区間と出どころごとの値と合計() {
        val v = read(
            """{"component":"traffic-card","channels":[{"id":"a","label":"手で"},{"id":"b","label":"自動"}],
              "ranges":[{"id":"d","label":"日","points":[{"label":"11/28","values":{"a":4,"b":3}},{"label":"11/29","values":{"a":5}}]},
                        {"id":"w","label":"週","points":[]}]}""",
        )
        assertEquals(listOf("区間", "手で", "自動", "合計"), v.table.head)
        assertEquals(listOf(listOf("11/28", "4", "3", "7"), listOf("11/29", "5", "0", "5")), v.table.rows)
        assertEquals("「日」を表にしています", v.table.note)
    }

    @Test
    fun earnings_は出どころ_金額_割合_前の期間から() {
        val v = read(
            """{"component":"earnings","periods":[{"id":"w","label":"7 日","previous":3980,"trend":[1,2],
              "sources":[{"id":"a","label":"Actions","amount":2310,"change":18},{"id":"b","label":"R2","amount":520,"change":-3}]}]}""",
        )
        assertEquals(listOf(listOf("Actions", "￥2,310", "81.6%", "+18%"), listOf("R2", "￥520", "18.4%", "-3%")), v.table.rows)
        assertEquals("7 日：合計 ￥2,830（前の期間 ￥3,980）", v.table.note)
    }

    @Test
    fun candlestick_chart_は直近_10_本で_通貨の既定はドル() {
        val bars = (1..12).joinToString(",") { """{"time":"t$it","open":$it,"high":${it + 1},"low":${it - 0.5},"close":${it + 0.25},"volume":1234567}""" }
        val v = read("""{"component":"candlestick-chart","symbol":"S","bars":[$bars]}""")
        assertEquals(listOf("日付", "始値", "高値", "安値", "終値", "出来高"), v.table.head)
        assertEquals(10, v.table.rows.size)
        assertEquals(listOf("t3", "$3.00", "$4.00", "$2.50", "$3.25", "1,234,567"), v.table.rows.first())
        assertEquals("直近の 10 本を表にしています（全 12 本）", v.table.note)
        val yen = read("""{"component":"candlestick-chart","symbol":"S","currency":"JPY","bars":[{"time":"t","open":2494.4,"high":2514,"low":2477,"close":2507}]}""")
        assertEquals(listOf("t", "￥2,494", "￥2,514", "￥2,477", "￥2,507", ""), yen.table.rows.single())
    }

    @Test
    fun 題が無ければ部品の名前_補足と出どころを持つ() {
        val v = read("""{"component":"funnel-chart","title":"流れ","caption":"12 月","source":"gh pr list","stages":[]}""")
        assertEquals("流れ", v.title)
        assertEquals("12 月", v.caption)
        assertEquals("gh pr list", v.source)
        assertEquals("Funnel Chart", read("""{"component":"funnel-chart","stages":[]}""").title)
    }

    // ---- 読めないもの（今のコードブロックのまま） ----

    @Test
    fun JSON_の誤りは読めない() {
        assertNull(readReplyVisual("""{"component":"donut-chart","data":[{"label":"a","value":1},]}"""))
        assertNull(readReplyVisual("""// 図\n{"component":"donut-chart","data":[]}"""))
        assertNull(readReplyVisual("""{"component":"donut-chart","data":["""))
        assertNull(readReplyVisual("""[1,2]"""))
        assertNull(readReplyVisual(""))
    }

    @Test
    fun 無い部品と返答で使えない部品は読めない() {
        assertNull(readReplyVisual("""{"data":[]}"""))
        assertNull(readReplyVisual("""{"component":"pie-chart","data":[]}"""))
        assertNull(readReplyVisual("""{"component":"live-line-chart","data":[]}"""))
        assertNull(readReplyVisual("""{"component":"pull-to-refresh"}"""))
        assertNull(readReplyVisual("""{"v":2,"component":"donut-chart","data":[]}"""))
    }

    @Test
    fun 表に要る項目が無いか_型が違えば読めない() {
        assertNull(readReplyVisual("""{"component":"donut-chart"}"""))
        assertNull(readReplyVisual("""{"component":"donut-chart","data":[{"label":"a","value":"1"}]}"""))
        assertNull(readReplyVisual("""{"component":"donut-chart","data":[{"value":1}]}"""))
        assertNull(readReplyVisual("""{"component":"stat-card","stats":{"label":"a","value":1}}"""))
        assertNull(readReplyVisual("""{"component":"bar-chart","series":[{"key":"a"}],"data":[]}"""))
        assertNull(readReplyVisual("""{"component":"interactive-area-chart","ranges":[1,2]}"""))
        assertNull(readReplyVisual("""{"component":"traffic-card","channels":[],"ranges":[]}"""))
        assertNull(readReplyVisual("""{"component":"earnings","currency":"yen","periods":[{"label":"l","sources":[]}]}"""))
        assertNull(readReplyVisual("""{"component":"candlestick-chart","symbol":"S","bars":[{"time":"t","open":1,"high":2,"low":0}]}"""))
        assertNull(readReplyVisual("""{"component":"donut-chart","format":{"digits":1.5},"data":[]}"""))
    }
}
