// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.visuals

import gasho.core.state.format.jsString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

// 返答の `gasho-ui` のブロック（4rtofl/Gasho.Epic#647）。エージェントが返答の Markdown に置く、中身が JSON のコードブロック。
// Web は図にするが、アプリは図を描かず、題と表で出す。

/** 返答の図のコードブロックの言語。 */
const val VISUAL_LANG = "gasho-ui"

/** 返答で使える部品と、題が無いときに出す名前（試作の `CATALOG`）。 */
val VISUAL_COMPONENTS: Map<String, String> = linkedMapOf(
    "stat-card" to "Stat Card",
    "bar-chart" to "Bar Chart",
    "donut-chart" to "Donut Chart",
    "interactive-area-chart" to "Interactive Area Chart",
    "funnel-chart" to "Funnel Chart",
    "activity-heatmap" to "Activity Heatmap",
    "traffic-card" to "Traffic Card",
    "earnings" to "Earnings",
    "candlestick-chart" to "Candlestick Chart",
    DATA_TABLE to "Data Table",
)

/** 返答の表の部品（4rtofl/Gasho.Epic#851）。Beta 機能 `reply-data-table` が有効なときだけ表にする。 */
const val DATA_TABLE = "data-table"

/** data-table の列の上限。 */
const val MAX_TABLE_COLUMNS = 8

/** data-table の行の上限。 */
const val MAX_TABLE_ROWS = 500

/** data-table のセル（行 × 列）の上限（返答の図の点の上限 `MAX_POINTS` と同じ）。 */
const val MAX_TABLE_CELLS = 2000

/** 返答の図を表にしたもの。[note] は表の下に添える 1 行（合計・どこを表にしたか）。 */
data class VisualTable(
    val head: List<String>,
    val rows: List<List<String>>,
    /** 数の列か（右に寄せる）。 */
    val numeric: List<Boolean>,
    val note: String? = null,
)

/** 読めた `gasho-ui` のブロック。題は `title`、無ければ部品の名前。 */
data class ReplyVisual(
    val component: String,
    val title: String,
    val caption: String?,
    val source: String?,
    val table: VisualTable,
)

private val json = Json

/**
 * `gasho-ui` のブロックの中身 [code] を読んで、題と表にする。次のものは読めない（null。今のコードブロックのまま出す）:
 * JSON の誤り・object でないもの・`v` が 1 でないもの・無い部品と返答で使えない部品（live-line-chart・pull-to-refresh）・
 * 表に要る項目が無いか、型が違うもの。data-table は、[dataTable]（Beta 機能 `reply-data-table`）が false のときと、
 * 形の誤りと上限の超えも読めない。
 */
fun readReplyVisual(code: String, dataTable: Boolean = false): ReplyVisual? {
    val root = try {
        json.parseToJsonElement(code)
    } catch (e: Exception) {
        return null
    } as? JsonObject ?: return null
    return try {
        val r = Reader(root)
        r.optInt("v")?.let { if (it != 1) return null }
        val component = r.str("component")
        val name = VISUAL_COMPONENTS[component] ?: return null
        if (component == DATA_TABLE && !dataTable) return null
        val format = r.optFormat("format", strict = component == DATA_TABLE)
        ReplyVisual(
            component = component,
            title = r.optText("title") ?: name,
            caption = r.optText("caption"),
            source = r.optText("source"),
            table = toTable(component, r, format),
        )
    } catch (e: Unreadable) {
        null
    }
}

/** 表に要る項目が無いか、型が違う。 */
private class Unreadable : Exception()

private fun unreadable(): Nothing = throw Unreadable()

/** JSON の object から、型を確かめながら読む。合わなければ [Unreadable]。 */
private class Reader(val o: JsonObject) {
    fun has(key: String): Boolean = o[key] != null && o[key] !is JsonNull

    fun str(key: String): String = (o[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: unreadable()

    fun optStr(key: String): String? = if (has(key)) str(key) else null

    /** 題などの文字。文字でなければ無いものとする（表には要らない）。 */
    fun optText(key: String): String? = (o[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }

    fun num(key: String): Double = (o[key] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull ?: unreadable()

    fun optNum(key: String): Double? = if (has(key)) num(key) else null

    fun optInt(key: String): Int? = optNum(key)?.let { d -> d.toInt().takeIf { it.toDouble() == d } ?: unreadable() }

    fun optBool(key: String): Boolean? = if (has(key)) (o[key] as? JsonPrimitive)?.takeIf { !it.isString }?.booleanOrNull ?: unreadable() else null

    fun list(key: String): List<JsonElement> = o[key] as? JsonArray ?: unreadable()

    /** [values] のどれか。無ければ null。 */
    fun optOneOf(key: String, vararg values: String): String? = optStr(key)?.also { if (it !in values) unreadable() }

    fun objects(key: String): List<Reader> = list(key).map { Reader(it as? JsonObject ?: unreadable()) }

    fun obj(key: String): Reader = Reader(o[key] as? JsonObject ?: unreadable())

    /**
     * `format`。[strict]（data-table）なら、Gasho.Web の `check.ts` と同じく、`style` は 4 つのどれか、`unit` は 8 文字まで、
     * `digits` は 0〜6 とし、外れれば読めない。ほかの部品は、表に書けるかぎり読む。
     */
    fun optFormat(key: String, strict: Boolean = false): VisualFormat? {
        if (!has(key)) return null
        val f = obj(key)
        val style = if (strict) f.optOneOf("style", "number", "percent", "currency", "duration") else f.optStr("style")
        val unit = f.optStr("unit")?.also { if (strict && it.length > 8) unreadable() }
        val currency = f.optStr("currency")?.also { if (!isCurrencyCode(it)) unreadable() }
        val digits = f.optInt("digits")?.also { if (it !in 0..(if (strict) 6 else 20)) unreadable() }
        return VisualFormat(style, unit, currency, digits, f.optBool("compact") == true)
    }

    fun optCurrency(key: String): String? = optStr(key)?.also { if (!isCurrencyCode(it)) unreadable() }
}

/** ISO 4217 の形（大文字の 3 文字）。 */
private fun isCurrencyCode(s: String): Boolean = s.length == 3 && s.all { it in 'A'..'Z' }

/** 推移を表にするときの行の上限（直近から）。 */
private const val MAX_ROWS = 14

/** ローソク足を表にする本数（直近から）。 */
private const val MAX_BARS = 10

/** 多い日を表にする日数。 */
private const val TOP_DAYS = 7

private fun pct(part: Double, whole: Double): String = "${plainNumber(part / whole * 100)}%"

/** 試作の `toTable`。部品ごとに表にする。 */
private fun toTable(component: String, spec: Reader, format: VisualFormat?): VisualTable {
    val fmt = { n: Double -> formatValue(n, format) }
    return when (component) {
        "stat-card" -> VisualTable(
            head = listOf("項目", "値", "前の値", "期間"),
            numeric = listOf(false, true, true, false),
            rows = spec.objects("stats").map { s ->
                val f = s.optFormat("format") ?: format
                val previous = s.optNum("previous")
                listOf(s.str("label"), formatValue(s.num("value"), f), previous?.let { formatValue(it, f) } ?: "", s.optStr("period") ?: "")
            },
        )
        "bar-chart" -> {
            val total = spec.optStr("variant") == "stacked"
            val series = spec.objects("series").map { it.str("key") to it.str("label") }
            VisualTable(
                head = listOf("項目") + series.map { it.second } + (if (total) listOf("合計") else emptyList()),
                numeric = listOf(false) + series.map { true } + (if (total) listOf(true) else emptyList()),
                rows = spec.objects("data").map { d ->
                    val values = series.map { (key, _) -> d.optNum(key) ?: 0.0 }
                    listOf(d.str("label")) + values.map(fmt) + (if (total) listOf(fmt(values.sum())) else emptyList())
                },
            )
        }
        "donut-chart" -> {
            val data = spec.objects("data").map { it.str("label") to it.num("value") }
            val total = data.sumOf { maxOf(0.0, it.second) }
            VisualTable(
                head = listOf("項目", "値", "割合"),
                numeric = listOf(false, true, true),
                rows = data.map { (label, value) -> listOf(label, fmt(value), if (total != 0.0) pct(maxOf(0.0, value), total) else "") },
                note = "合計 ${fmt(total)}",
            )
        }
        "funnel-chart" -> {
            val stages = spec.objects("stages").map { it.str("label") to it.num("value") }
            val first = stages.firstOrNull()?.second ?: 0.0
            VisualTable(
                head = listOf("段階", "数", "前の段階から", "最初から"),
                numeric = listOf(false, true, true, true),
                rows = stages.mapIndexed { i, (label, value) ->
                    val prev = stages.getOrNull(i - 1)?.second
                    listOf(
                        label,
                        fmt(value),
                        if (i == 0 || prev == null || prev == 0.0) "" else pct(value, prev),
                        if (first != 0.0) pct(value, first) else "",
                    )
                },
            )
        }
        "interactive-area-chart" -> {
            val ranges = spec.obj("ranges")
            val keys = ranges.o.keys.toList()
            val all = keys.associateWith { k -> ranges.objects(k).map { it.str("date") to it.num("value") } }
            val wanted = spec.optStr("defaultRange")
            val key = if (wanted != null && wanted in all) wanted else keys.firstOrNull()
            val points = key?.let { all.getValue(it) }.orEmpty()
            val others = keys.filter { it != key }
            val notes = listOfNotNull(
                if (others.isNotEmpty()) "期間「$key」を表にしています（ほかに ${others.joinToString("・")}）" else null,
                if (points.size > MAX_ROWS) "直近の $MAX_ROWS 点だけ（全 ${points.size} 点）" else null,
            )
            VisualTable(
                head = listOf("日付", "値"),
                numeric = listOf(false, true),
                rows = points.takeLast(MAX_ROWS).map { (date, value) -> listOf(date, fmt(value)) },
                note = notes.takeIf { it.isNotEmpty() }?.joinToString("。"),
            )
        }
        "activity-heatmap" -> {
            val days = spec.objects("days").map { it.str("date") to it.num("value") }
            val total = days.sumOf { it.second }
            val active = days.count { it.second > 0 }
            val top = days.sortedByDescending { it.second }.take(TOP_DAYS)
            VisualTable(
                head = listOf("日付", spec.optStr("unit") ?: "値"),
                numeric = listOf(false, true),
                rows = top.map { (date, value) -> listOf(date, fmt(value)) },
                note = "${days.firstOrNull()?.first ?: ""} 〜 ${days.lastOrNull()?.first ?: ""}：合計 ${fmt(total)}、$active 日に活動（多い $TOP_DAYS 日を表にしています）",
            )
        }
        "traffic-card" -> {
            val channels = spec.objects("channels").map { it.str("id") to it.str("label") }
            val ranges = spec.objects("ranges")
            val range = ranges.firstOrNull() ?: unreadable()
            val label = range.str("label")
            VisualTable(
                head = listOf("区間") + channels.map { it.second } + "合計",
                numeric = listOf(false) + channels.map { true } + true,
                rows = range.objects("points").map { p ->
                    val values = p.obj("values")
                    val vals = channels.map { (id, _) -> values.optNum(id) ?: 0.0 }
                    listOf(p.str("label")) + vals.map(fmt) + fmt(vals.sum())
                },
                note = if (ranges.size > 1) "「$label」を表にしています" else null,
            )
        }
        "earnings" -> {
            val currency = spec.optCurrency("currency") ?: "JPY"
            val money = { n: Double -> formatValue(n, VisualFormat(style = "currency", currency = currency)) }
            val periods = spec.objects("periods").map { p ->
                Triple(p.str("label"), p.optNum("previous"), p.objects("sources").map { s -> Triple(s.str("label"), s.num("amount"), s.optNum("change")) })
            }
            val (label, previous, sources) = periods.firstOrNull { it.third.isNotEmpty() } ?: periods.firstOrNull() ?: unreadable()
            val total = sources.sumOf { it.second }
            VisualTable(
                head = listOf("出どころ", "金額", "割合", "前の期間から"),
                numeric = listOf(false, true, true, true),
                rows = sources.map { (name, amount, change) ->
                    listOf(
                        name,
                        money(amount),
                        if (total != 0.0) pct(amount, total) else "",
                        change?.let { "${if (it > 0) "+" else ""}${plainNumber(it)}%" } ?: "",
                    )
                },
                note = "$label：合計 ${money(total)}" + (previous?.let { "（前の期間 ${money(it)}）" } ?: ""),
            )
        }
        "candlestick-chart" -> {
            val currency = spec.optCurrency("currency") ?: "USD"
            val price = { n: Double -> currencyNumber(n, currency, if (currency == "JPY") 0 else 2) }
            val bars = spec.objects("bars").map { b ->
                listOf(b.str("time"), price(b.num("open")), price(b.num("high")), price(b.num("low")), price(b.num("close")), b.optNum("volume")?.let(::plainNumber) ?: "")
            }
            VisualTable(
                head = listOf("日付", "始値", "高値", "安値", "終値", "出来高"),
                numeric = listOf(false, true, true, true, true, true),
                rows = bars.takeLast(MAX_BARS),
                note = if (bars.size > MAX_BARS) "直近の $MAX_BARS 本を表にしています（全 ${bars.size} 本）" else null,
            )
        }
        DATA_TABLE -> dataTable(spec, format)
        else -> unreadable()
    }
}

/** data-table の列。[format] は number と sparkline の列のもの（無ければブロックの `format`）。 */
private class TableColumn(val key: String, val label: String, val type: String, val format: VisualFormat?)

/** data-table のセル。値の無いセルは null。 */
private sealed interface TableCell {
    class Text(val text: String) : TableCell

    class Number(val value: Double) : TableCell

    class Series(val values: List<Double>) : TableCell
}

/**
 * data-table（4rtofl/Gasho.Epic#851。形は Gasho.Web の `check.ts`）。`columns` を見出しに、`rows` を `defaultSort` の並びで
 * 行にする。`number` は列の `format`（無ければブロックの `format`）で書き、`sparkline` は「最初 → 最後」、`delta` は「+3.2%」。
 * 列は 1〜[MAX_TABLE_COLUMNS]、行は 1〜[MAX_TABLE_ROWS]、セルは [MAX_TABLE_CELLS] まで。key の重複・無い型・セルの型の違い・
 * `format` と `goodWhen` の誤りは読めない。`defaultSort` の列が無いか sparkline なら、`defaultSort` を使わない。
 */
private fun dataTable(spec: Reader, block: VisualFormat?): VisualTable {
    val columns = spec.objects("columns").map { c ->
        c.optBool("primary")
        val type = c.optOneOf("type", "text", "number", "sparkline", "delta") ?: unreadable()
        // format と goodWhen は、どの列に置いても形を確かめる。使うのは、format は number と sparkline、goodWhen は delta。
        val format = c.optFormat("format", strict = true)
        c.optOneOf("goodWhen", "up", "down", "neither")
        val key = c.str("key").ifEmpty { unreadable() }
        val label = c.str("label").ifEmpty { unreadable() }
        TableColumn(key, label, type, if (type == "number" || type == "sparkline") format ?: block else null)
    }
    if (columns.isEmpty() || columns.size > MAX_TABLE_COLUMNS) unreadable()
    if (columns.map { it.key }.toSet().size != columns.size) unreadable()
    val rows = spec.objects("rows")
    if (rows.isEmpty() || rows.size > MAX_TABLE_ROWS || rows.size * columns.size > MAX_TABLE_CELLS) unreadable()
    val cells = rows.map { r -> columns.map { c -> cell(r, c) } }
    val sort = if (spec.has("defaultSort")) spec.obj("defaultSort") else null
    val desc = sort?.optOneOf("dir", "asc", "desc") == "desc"
    val at = sort?.str("key")?.let { key -> columns.indexOfFirst { it.key == key && it.type != "sparkline" } } ?: -1
    return VisualTable(
        head = columns.map { it.label },
        numeric = columns.map { it.type != "text" },
        rows = (if (at >= 0) sortRows(cells, at, desc) else cells).map { row -> row.mapIndexed { i, cell -> cellText(cell, columns[i]) } },
    )
}

/** 行 [r] の列 [c] のセル。型が列と合わなければ読めない。text の列の数は、JavaScript の `String(数)` の文字にする。 */
private fun cell(r: Reader, c: TableColumn): TableCell? {
    if (!r.has(c.key)) return null
    return when (c.type) {
        "text" -> {
            val p = r.o[c.key] as? JsonPrimitive ?: unreadable()
            TableCell.Text(if (p.isString) p.content else jsString(p.doubleOrNull ?: unreadable()))
        }
        "sparkline" -> TableCell.Series(
            r.list(c.key).map { (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.doubleOrNull ?: unreadable() },
        )
        else -> TableCell.Number(r.num(c.key))
    }
}

/** [at] の列で並べる（同じ値は元の順）。text は自然な順、number と delta は値。値の無い行は、どちらの向きでも最後。 */
private fun sortRows(rows: List<List<TableCell?>>, at: Int, desc: Boolean): List<List<TableCell?>> {
    val (present, missing) = rows.partition { it[at] != null }
    val order = Comparator<List<TableCell?>> { a, b ->
        val x = a[at]
        val y = b[at]
        if (x is TableCell.Number && y is TableCell.Number) x.value.compareTo(y.value) else naturalCompare((x as TableCell.Text).text, (y as TableCell.Text).text)
    }
    return present.sortedWith(if (desc) order.reversed() else order) + missing
}

/**
 * 文字の自然な順（数字の並びは数として比べる。`Intl.Collator(…, { numeric: true })` のように「2」は「10」より前）。
 * 数字でない部分は、大文字と小文字を分けずに比べ、同じなら文字のまま比べる。
 */
internal fun naturalCompare(a: String, b: String): Int {
    val x = chunks(a)
    val y = chunks(b)
    for (i in 0 until minOf(x.size, y.size)) {
        val p = x[i]
        val q = y[i]
        val c = if (p[0].isAsciiDigit() && q[0].isAsciiDigit()) {
            val pt = p.trimStart('0')
            val qt = q.trimStart('0')
            if (pt.length != qt.length) pt.length.compareTo(qt.length) else pt.compareTo(qt)
        } else {
            p.compareTo(q, ignoreCase = true)
        }
        if (c != 0) return c
    }
    if (x.size != y.size) return x.size.compareTo(y.size)
    return a.compareTo(b)
}

private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'

/** 数字の並びと、それ以外の並びに分ける。 */
private fun chunks(s: String): List<String> {
    val out = mutableListOf<String>()
    var i = 0
    while (i < s.length) {
        val digit = s[i].isAsciiDigit()
        var j = i
        while (j < s.length && s[j].isAsciiDigit() == digit) j++
        out += s.substring(i, j)
        i = j
    }
    return out
}

/** セルの文字。number は列の `format`、sparkline は「最初 → 最後」、delta は「+3.2%」。 */
private fun cellText(cell: TableCell?, c: TableColumn): String = when (cell) {
    null -> ""
    is TableCell.Text -> cell.text
    is TableCell.Series -> when (cell.values.size) {
        0 -> ""
        1 -> formatValue(cell.values.first(), c.format)
        else -> "${formatValue(cell.values.first(), c.format)} → ${formatValue(cell.values.last(), c.format)}"
    }
    is TableCell.Number -> if (c.type == "delta") deltaText(cell.value) else formatValue(cell.value, c.format)
}

/** 増減を、小数 1 桁までで符号を付けて書く（+3.2%・-1.5%・0%）。 */
internal fun deltaText(n: Double): String {
    val text = plainNumber(n)
    return when {
        text == "0" || text == "-0" -> "0%"
        n > 0 -> "+$text%"
        else -> "$text%"
    }
}
