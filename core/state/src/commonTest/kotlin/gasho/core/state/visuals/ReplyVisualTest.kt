// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.visuals

import gasho.core.state.format.jsString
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

    // ---- data-table（4rtofl/Gasho.Epic#851） ----

    private val products = """{"component":"data-table","title":"売れ筋の商品","source":"見本",
        "columns":[
          {"key":"name","label":"商品","type":"text","primary":true},
          {"key":"revenue","label":"売上","type":"number","format":{"style":"currency"}},
          {"key":"trend","label":"14 日","type":"sparkline"},
          {"key":"change","label":"増減","type":"delta","goodWhen":"up"}
        ],
        "rows":[
          {"name":"A","revenue":1200,"trend":[3,5,4],"change":3.2},
          {"name":"B","revenue":3400,"trend":[8,6],"change":-1.54},
          {"name":"C","trend":[],"change":0},
          {"name":"D","revenue":800,"trend":[2]}
        ],
        "defaultSort":{"key":"revenue","dir":"desc"}}"""

    private fun table(columns: String, rows: String, extra: String = "") =
        """{"component":"data-table","columns":$columns,"rows":$rows$extra}"""

    @Test
    fun data_table_は_Beta_機能が_Off_なら読めない() {
        assertNull(readReplyVisual(products))
        assertNull(readReplyVisual(products, dataTable = false))
    }

    @Test
    fun data_table_は列を見出しに_行を_defaultSort_の並びで_4_種類の列を文字にする() {
        val v = assertNotNull(readReplyVisual(products, dataTable = true))
        assertEquals("data-table", v.component)
        assertEquals("売れ筋の商品", v.title)
        assertEquals("見本", v.source)
        assertEquals(listOf("商品", "売上", "14 日", "増減"), v.table.head)
        assertEquals(listOf(false, true, true, true), v.table.numeric)
        assertEquals(
            listOf(
                listOf("B", "￥3,400", "8 → 6", "-1.5%"),
                listOf("A", "￥1,200", "3 → 4", "+3.2%"),
                listOf("D", "￥800", "2", ""),
                // 値の無い行は、並べる向きによらず最後。
                listOf("C", "", "", "0%"),
            ),
            v.table.rows,
        )
        assertNull(v.table.note)
    }

    @Test
    fun data_table_の題が無ければ部品の名前_defaultSort_が無ければ書いた順() {
        val v = assertNotNull(readReplyVisual(table("""[{"key":"n","label":"名前","type":"text"}]""", """[{"n":"b"},{"n":"a"}]"""), dataTable = true))
        assertEquals("Data Table", v.title)
        assertEquals(listOf(listOf("b"), listOf("a")), v.table.rows)
    }

    @Test
    fun data_table_は文字を自然な順で_数と増減を値で並べ_同じ値は元の順() {
        val cols = """[{"key":"n","label":"名前","type":"text"},{"key":"v","label":"値","type":"number"},{"key":"s","label":"推移","type":"sparkline"},{"key":"d","label":"増減","type":"delta"}]"""
        val rows = """[{"n":"b","v":2,"s":[1,9],"d":-1},{"n":"c","v":10,"s":[5,1],"d":3},{"n":"a","v":2,"s":[9,5],"d":0.5}]"""
        fun names(sort: String) = assertNotNull(readReplyVisual(table(cols, rows, ""","defaultSort":$sort"""), dataTable = true)).table.rows.map { it[0] }
        assertEquals(listOf("a", "b", "c"), names("""{"key":"n"}"""))
        assertEquals(listOf("c", "b", "a"), names("""{"key":"n","dir":"desc"}"""))
        assertEquals(listOf("b", "a", "c"), names("""{"key":"v","dir":"asc"}"""))
        assertEquals(listOf("c", "b", "a"), names("""{"key":"v","dir":"desc"}"""))
        assertEquals(listOf("b", "a", "c"), names("""{"key":"d"}"""))
        // sparkline の列と、無い列では並べない（書いた順）。
        assertEquals(listOf("b", "c", "a"), names("""{"key":"s"}"""))
        assertEquals(listOf("b", "c", "a"), names("""{"key":"x","dir":"desc"}"""))
    }

    @Test
    fun 文字の自然な順は_数字の並びを数として比べる() {
        val sorted = listOf("file10", "File2", "file1", "a", "file02b", "file2a").sortedWith(::naturalCompare)
        assertEquals(listOf("a", "file1", "File2", "file2a", "file02b", "file10"), sorted)
    }

    @Test
    fun data_table_の_text_の列の数は_JavaScript_の_String_の文字() {
        val cols = """[{"key":"n","label":"名前","type":"text"}]"""
        val v = assertNotNull(readReplyVisual(table(cols, """[{"n":1200},{"n":1.23456},{"n":10},{"n":2}]""", ""","defaultSort":{"key":"n"}"""), dataTable = true))
        assertEquals(listOf(listOf("1.23456"), listOf("2"), listOf("10"), listOf("1200")), v.table.rows)
    }

    @Test
    fun JavaScript_の_String_と同じ文字にする() {
        assertEquals("1200", jsString(1200.0))
        assertEquals("1.23456", jsString(1.23456))
        assertEquals("0.30000000000000004", jsString(0.1 + 0.2))
        assertEquals("-0.5", jsString(-0.5))
        assertEquals("0", jsString(-0.0))
        assertEquals("0.000001", jsString(0.000001))
        assertEquals("1e-7", jsString(0.0000001))
        assertEquals("100000000000000000000", jsString(1e20))
        assertEquals("1e+21", jsString(1e21))
        assertEquals("1.5e+22", jsString(1.5e22))
    }

    @Test
    fun data_table_の_number_と_sparkline_は列の_format_無ければブロックの_format() {
        val cols = """[{"key":"v","label":"件数","type":"number"},{"key":"s","label":"推移","type":"sparkline","format":{"style":"percent"}},{"key":"t","label":"名前","type":"text","format":{"unit":"本"}},{"key":"d","label":"増減","type":"delta","format":{"unit":"本"}}]"""
        val v = assertNotNull(readReplyVisual(table(cols, """[{"v":1234,"s":[12.34,56.78],"t":"x","d":1}]""", ""","format":{"unit":"件"}"""), dataTable = true))
        assertEquals(listOf(listOf("1,234 件", "12.3% → 56.8%", "x", "+1%")), v.table.rows)
    }

    @Test
    fun data_table_の_delta_は百分率で_小数_1_桁まで符号を付ける() {
        val cols = """[{"key":"v","label":"件数","type":"number"},{"key":"s","label":"推移","type":"sparkline","format":{"style":"percent"}},{"key":"d","label":"増減","type":"delta","goodWhen":"neither"}]"""
        val v = assertNotNull(readReplyVisual(table(cols, """[{"v":1234,"s":[12.34,56.78],"d":12.04}]"""), dataTable = true))
        assertEquals(listOf(listOf("1,234", "12.3% → 56.8%", "+12%")), v.table.rows)
        assertEquals("+3.2%", deltaText(3.2))
        assertEquals("-1.5%", deltaText(-1.5))
        assertEquals("0%", deltaText(0.0))
        assertEquals("0%", deltaText(-0.04))
    }

    @Test
    fun data_table_の上限は列_8_つ_行_500_セル_2000() {
        fun cols(n: Int) = (1..n).joinToString(",", "[", "]") { """{"key":"c$it","label":"c$it","type":"number"}""" }
        fun rows(n: Int, cols: Int) = (1..n).joinToString(",", "[", "]") { r -> (1..cols).joinToString(",", "{", "}") { """"c$it":$r""" } }
        assertNotNull(readReplyVisual(table(cols(8), rows(1, 8)), dataTable = true))
        assertNull(readReplyVisual(table(cols(9), rows(1, 9)), dataTable = true))
        assertNotNull(readReplyVisual(table(cols(4), rows(500, 4)), dataTable = true))
        assertNull(readReplyVisual(table(cols(1), rows(501, 1)), dataTable = true))
        assertNotNull(readReplyVisual(table(cols(5), rows(400, 5)), dataTable = true))
        assertNull(readReplyVisual(table(cols(5), rows(401, 5)), dataTable = true))
    }

    @Test
    fun data_table_の形の誤りは読めない() {
        val text = """[{"key":"n","label":"名前","type":"text"}]"""
        val one = """[{"n":"a"}]"""
        val bad = listOf(
            table("[]", one), // 列が無い
            table(text, "[]"), // 行が無い
            table("""[{"key":"n","label":"a","type":"text"},{"key":"n","label":"b","type":"number"}]""", one), // key の重複
            table("""[{"key":"n","label":"a","type":"chart"}]""", one), // 無い型
            table("""[{"key":"n","label":"a"}]""", one), // 型が無い
            table("""[{"key":"","label":"a","type":"text"}]""", one), // 空の key
            table("""[{"key":"n","type":"text"}]""", one), // 見出しが無い
            table("""[{"key":"n","label":"","type":"text"}]""", one), // 空の見出し
            table("""[{"key":"n","label":"a","type":"text","goodWhen":"left"}]""", one), // 使わない列でも goodWhen の誤り
            table("""[{"key":"n","label":"a","type":"text","format":{"digits":-1}}]""", one), // 使わない列でも format の誤り
            table(text, """[{"n":true}]"""), // 文字の列に真偽
            table("""[{"key":"d","label":"a","type":"delta","goodWhen":"left"}]""", one), // goodWhen の誤り
            table("""[{"key":"v","label":"a","type":"number","format":{"digits":21}}]""", one), // format の誤り
            table("""[{"key":"v","label":"a","type":"number"}]""", """[{"v":"1"}]"""), // 数の列に文字
            table("""[{"key":"s","label":"a","type":"sparkline"}]""", """[{"s":[1,"2"]}]"""), // 推移に文字
            table("""[{"key":"s","label":"a","type":"sparkline"}]""", """[{"s":3}]"""), // 推移が並びでない
            table(text, """["a"]"""), // 行が object でない
            table(text, one, ""","defaultSort":{"key":"n","dir":"up"}"""), // 向きの誤り
            """{"component":"data-table","columns":$text}""", // 行が無い
        )
        assertNotNull(readReplyVisual(table(text, one), dataTable = true))
        for (code in bad) assertNull(readReplyVisual(code, dataTable = true), "表にした: $code")
    }

    @Test
    fun data_table_の値の無いセルと_null_は空() {
        val cols = """[{"key":"n","label":"名前","type":"text"},{"key":"v","label":"値","type":"number"}]"""
        val v = assertNotNull(readReplyVisual(table(cols, """[{"n":null},{"v":1}]"""), dataTable = true))
        assertEquals(listOf(listOf("", ""), listOf("", "1")), v.table.rows)
    }
}
