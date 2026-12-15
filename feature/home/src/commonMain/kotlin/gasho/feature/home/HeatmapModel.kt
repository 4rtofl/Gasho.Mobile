// SPDX-FileCopyrightText: 2026 4rtofl
// SPDX-FileCopyrightText: 2026 Suraj Maurya
//
// SPDX-License-Identifier: MIT
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import gasho.core.protocol.TokenDay
import kotlinx.datetime.LocalDate
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Web の `components/ui/activity-heatmap.tsx`（EasyUI の Activity Heatmap を Gasho 向けに変えたもの）の、マスの並びと段階の計算。
// 長さの単位は dp（Web の px）。

/** 曜日の名前の幅（`LABEL_WIDTH`）。マスはその右から並べる。 */
internal const val HEAT_LABEL_WIDTH = 20f

/** 月の名前の高さ（`TOP`）。マスはその下から並べる。 */
internal const val HEAT_TOP = 18f

/** マスの間（`GAP`）。 */
internal const val HEAT_GAP = 3f

/** 1 日のマス。[c] は週（左から）、[r] は曜日（0 が日曜）、[day] は 1970-01-01 からの日数、[v] はその日の量、[title] は「2026年11月18日(水)」。 */
internal data class HeatCell(val c: Int, val r: Int, val day: Int, val v: Double, val title: String)

/** マスの段階（0 は使っていない日、1〜4 は使った日の 4 分位）と、要約の文。 */
internal class HeatmapModel(
    val cols: Int,
    /** マスの一辺。 */
    val cell: Float,
    val cells: List<HeatCell>,
    /** 左の週の日曜日。 */
    val first: Int,
    private val thresholds: Triple<Double, Double, Double>,
    /** いちばん多い日（同じ量なら古い日）。1 日も使っていなければ null。 */
    val best: HeatCell?,
    val total: Double,
    /** 月の名前と、その週（左から）。 */
    val months: List<Pair<Int, String>>,
    /** 「過去 5 か月」。 */
    val span: String,
) {
    private val byKey = cells.associateBy { it.c to it.r }

    fun at(c: Int, r: Int): HeatCell? = byKey[c to r]

    fun level(v: Double): Int {
        val (t1, t2, t3) = thresholds
        return when {
            v <= 0 -> 0
            v <= t1 -> 1
            v <= t2 -> 2
            v <= t3 -> 3
            else -> 4
        }
    }

    /** 週 [c] の左端（`gx`）。 */
    fun x(c: Int): Float = HEAT_LABEL_WIDTH + c * (cell + HEAT_GAP)

    /** 曜日 [r] の上端（`gy`）。 */
    fun y(r: Int): Float = HEAT_TOP + r * (cell + HEAT_GAP)

    /** 図の高さ（`svgH`）。 */
    val height: Float get() = HEAT_TOP + 7 * cell + 6 * HEAT_GAP + 2

    /**
     * 図の上の位置 ([px], [py]) にあるマス（Web の `locate`）。マスを並べた所の外と、今日より後の日は null。
     * マスの間は、その左・上のマスに入れる。
     */
    fun locate(px: Float, py: Float): HeatCell? {
        if (px < HEAT_LABEL_WIDTH || py < HEAT_TOP) return null
        val c = floor((px - HEAT_LABEL_WIDTH) / (cell + HEAT_GAP)).toInt()
        val r = floor((py - HEAT_TOP) / (cell + HEAT_GAP)).toInt()
        return at(c, r)
    }
}

/**
 * 幅 [width] に入る週の数（Web の `cols`）。いちばん小さいマス [minCell] で入らない古い週から外し、4 週より少なくはしない。
 * 393dp の画面のホームでは 22 週。
 */
internal fun heatmapColumns(width: Float, weeks: Int = 53, minCell: Float = 11f): Int {
    val inner = max(40f, width - HEAT_LABEL_WIDTH)
    return min(weeks, floor((inner + HEAT_GAP) / (minCell + HEAT_GAP)).toInt()).coerceIn(4, weeks)
}

/** 幅 [width] に [cols] 週を並べるときのマスの一辺（16 まで）。 */
internal fun heatmapCell(width: Float, cols: Int): Float {
    val inner = max(40f, width - HEAT_LABEL_WIDTH)
    return min((inner - (cols - 1) * HEAT_GAP) / cols, 16f)
}

/** 幅 [width] のときの図の高さ（`svgH`）。 */
internal fun heatmapHeight(width: Float): Float = HEAT_TOP + 7 * heatmapCell(width, heatmapColumns(width)) + 6 * HEAT_GAP + 2

/** 「YYYY-MM-DD」の日の、1970-01-01 からの日数（JavaScript の `Date.UTC` と同じく、13 月や 32 日は次の年・月に繰り越す）。形が違えば null。 */
internal fun heatDayOf(date: String): Int? {
    val m = DATE.find(date) ?: return null
    val (y, mo, d) = m.destructured
    val month0 = mo.toInt() - 1
    val first = LocalDate(y.toInt() + month0.floorDiv(12), month0.mod(12) + 1, 1)
    return first.toEpochDays().toInt() + d.toInt() - 1
}

private val DATE = Regex("^([0-9]{4})-([0-9]{2})-([0-9]{2})")

/** 0 が日曜日。 */
internal fun weekdayOf(day: Int): Int = ((day + 4) % 7 + 7) % 7

private val WEEKDAYS = listOf("日", "月", "火", "水", "木", "金", "土")

/** 「2026年11月18日(水)」（Web の `Intl.DateTimeFormat("ja-JP", { year, month: "long", day, weekday: "short" })`）。 */
internal fun heatDayTitle(day: Int): String {
    val d = LocalDate.fromEpochDays(day)
    return "${d.year}年${d.month.ordinal + 1}月${d.day}日(${WEEKDAYS[weekdayOf(day)]})"
}

private fun monthOf(day: Int): Int = LocalDate.fromEpochDays(day).month.ordinal

/** [data] の日ごとの量を、[endDate] の週を右端に [cols] 週並べる（Web の `model` と `months`）。 */
internal fun heatmapModel(data: List<TokenDay>, endDate: String, cols: Int, cell: Float): HeatmapModel {
    val values = HashMap<Int, Double>()
    for (d in data) {
        val day = heatDayOf(d.day) ?: continue
        values[day] = (values[day] ?: 0.0) + max(0.0, d.tokens.toDouble())
    }
    val endDay = heatDayOf(endDate) ?: 0
    val first = endDay - weekdayOf(endDay) - (cols - 1) * 7
    val cells = buildList {
        for (c in 0 until cols) for (r in 0 until 7) {
            val day = first + c * 7 + r
            if (day <= endDay) add(HeatCell(c, r, day, values[day] ?: 0.0, heatDayTitle(day)))
        }
    }
    // 使った日の 4 分位: 1 日だけ多い日があっても、ほかの日がみな同じ色にならないように。
    val used = cells.filter { it.v > 0 }.map { it.v }.sorted()
    fun q(p: Double) = used.getOrNull(min(used.size - 1, floor(p * used.size).toInt())) ?: 0.0
    var best: HeatCell? = null
    for (x in cells) if (best == null || x.v > best.v) best = x
    val months = buildList {
        var prev = -1
        var lastC = -9
        for (c in 0 until cols) {
            val m = monthOf(first + c * 7)
            if (m == prev) continue
            // 左の週の月は、次の月の名前と重ならないときだけ。
            val show = if (prev == -1) cols > 6 && monthOf(first + 14) == m else c - lastC >= 3 && c <= cols - 2
            if (show) {
                add(c to "${m + 1}月")
                lastC = c
            }
            prev = m
        }
    }
    val span = when {
        cols >= 52 -> "過去1年"
        cols >= 8 -> "過去 ${(cols / 4.345).roundToInt()} か月"
        else -> "過去 $cols 週間"
    }
    return HeatmapModel(
        cols = cols,
        cell = cell,
        cells = cells,
        first = first,
        thresholds = Triple(q(0.25), q(0.5), q(0.75)),
        best = best?.takeIf { it.v > 0 },
        total = cells.sumOf { it.v },
        months = months,
        span = span,
    )
}
