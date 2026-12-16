// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.visuals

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
)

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
 * 表に要る項目が無いか、型が違うもの。
 */
fun readReplyVisual(code: String): ReplyVisual? {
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
        val format = r.optFormat("format")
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

    fun objects(key: String): List<Reader> = list(key).map { Reader(it as? JsonObject ?: unreadable()) }

    fun obj(key: String): Reader = Reader(o[key] as? JsonObject ?: unreadable())

    fun optFormat(key: String): VisualFormat? {
        if (!has(key)) return null
        val f = obj(key)
        val currency = f.optStr("currency")?.also { if (!isCurrencyCode(it)) unreadable() }
        val digits = f.optInt("digits")?.also { if (it !in 0..20) unreadable() }
        return VisualFormat(f.optStr("style"), f.optStr("unit"), currency, digits, f.optBool("compact") == true)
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
        else -> unreadable()
    }
}
