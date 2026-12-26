// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import gasho.core.protocol.MachineInfo
import gasho.core.protocol.PlanLimits
import gasho.core.protocol.PlanUsage
import gasho.core.protocol.PlanUsageWindow
import gasho.core.state.format.decimalNumber
import gasho.core.state.format.jsRound
import gasho.core.state.format.jsToFixed
import kotlin.math.floor
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

// Web の `lib/plan-usage.ts` の写し（Gasho.Web de26cba）。セッションの画面の下の欄が出す、コンテキストと Claude.ai のプランの使用量の
// 上限: 割合の色の段階、どの上限を出すか（gasho-daemon が get_usage で読んだもの、status line が伝えたもの、両方）、数と時刻の書き方。
// Web はスマホとパソコンで書き方を変える。アプリはスマホの書き方だけを写す。

/** 割合の色の段階: 周りの文字と同じ、70% から黄、90% から赤。 */
enum class Tone { Normal, Warn, Danger }

fun toneOf(percent: Int): Tone = when {
    percent >= 90 -> Tone.Danger
    percent >= 70 -> Tone.Warn
    else -> Tone.Normal
}

/** 割合を 0〜100 の整数にする。/usage と同じく切り捨てる（99.7% は 99%。100% は使い切ったときだけ）。 */
fun clampPercent(p: Double): Int = floor(p).coerceIn(0.0, 100.0).toInt()

/** 「45,615」 */
fun tokens(n: Long): String = decimalNumber(jsRound(n.toDouble()), 0)

/** 「72.4k」「200k」「1M」: 下の欄の短い書き方のトークン。 */
fun shortTokens(n: Long): String {
    val v = n.toDouble()
    return when {
        v >= 1_000_000 -> "${trim(v / 1_000_000)}M"
        v >= 1000 -> "${trim(v / 1000)}k"
        else -> jsRound(v).toLong().toString()
    }
}

private fun trim(v: Double): String = if (v >= 100) jsRound(v).toLong().toString() else jsToFixed(v, 1).removeSuffix(".0")

/**
 * working server のセッションが status line で伝えた、いちばん新しい上限。上限はアカウントのもので、1 台の working server の
 * セッションは同じログインを使う。どのセッションも、最後の返答の時点の上限を知っている。
 */
fun latestStatusLineLimits(machine: MachineInfo): PlanLimits? {
    var best: PlanLimits? = null
    for (s in machine.sessions) {
        val l = s.limits ?: continue
        if (best == null || l.at > best.at) best = l
    }
    return best
}

/** どの上限か（下の欄は、詳しい表示より短く呼ぶ）。 */
enum class LimitKind { FiveHour, SevenDay, SevenDaySonnet, Model }

/** 1 つの上限。 */
data class LimitRow(
    val key: String,
    val kind: LimitKind,
    /** 詳しい表示の名前（「週の上限（Fable）」）。 */
    val label: String,
    /** モデルの週の上限なら、モデルの名前。 */
    val model: String? = null,
    val window: PlanUsageWindow,
    /** ほかより古い行（[LimitsView.Shown.at] より前に get_usage が読んだ）なら、読んだ時刻。 */
    val at: Long? = null,
)

/**
 * 出す上限と、その時点。get_usage で読んだもの（[Source.Usage]）か status line が伝えたもの（[Source.StatusLine]）の新しい方。
 * status line にはモデルごとの上限が無いので、前に get_usage が読んだものを、読んだ時刻と一緒に残す。[None]: Claude.ai のプランで
 * 使っていないので、上限が無い。
 */
sealed interface LimitsView {
    enum class Source { Usage, StatusLine }

    data class Shown(val source: Source, val at: Long, val rows: List<LimitRow>) : LimitsView

    data object None : LimitsView
}

fun limitsView(read: PlanUsage?, reported: PlanLimits?): LimitsView? {
    // get_usage で読めない: プランが無いか、使用量を読めないトークンのログイン（setup-token）。その返答は、status line には上限を伝える。
    val usage = read?.takeIf { it.available }
    if (usage == null && reported == null) return if (read != null) LimitsView.None else null
    val line = if (usage != null && (reported == null || usage.at >= reported.at)) null else reported
    // status line の方が新しいあいだ、get_usage の行はほかより古い。
    val older = if (line != null) usage?.at else null
    val rows = mutableListOf<LimitRow>()
    fun add(key: String, kind: LimitKind, label: String, w: PlanUsageWindow?, fromUsage: Boolean, model: String? = null) {
        if (w != null) rows += LimitRow(key, kind, label, model, w, if (fromUsage && older != null) older else null)
    }
    val lineFive = line?.fiveHour?.let { PlanUsageWindow(it.percent, it.resetsAt) }
    val lineWeek = line?.sevenDay?.let { PlanUsageWindow(it.percent, it.resetsAt) }
    add("five-hour", LimitKind.FiveHour, "5時間の上限", lineFive ?: usage?.fiveHour, lineFive == null)
    add("seven-day", LimitKind.SevenDay, "週の上限（すべてのモデル）", lineWeek ?: usage?.sevenDay, lineWeek == null)
    add("seven-day-sonnet", LimitKind.SevenDaySonnet, "週の上限（Sonnet）", usage?.sevenDaySonnet, true)
    for (m in usage?.models.orEmpty()) {
        add("model:${m.name}", LimitKind.Model, "週の上限（${m.name}）", PlanUsageWindow(m.percent, m.resetsAt), true, model = m.name)
    }
    return if (line != null) LimitsView.Shown(LimitsView.Source.StatusLine, line.at, rows) else LimitsView.Shown(LimitsView.Source.Usage, usage!!.at, rows)
}

/** 出す上限の割合。リセットのあとは、前に読んだ割合が当たらないので出さない。 */
fun shownPercent(w: PlanUsageWindow, now: Long): Int? {
    val resetsAt = w.resetsAt
    return if (resetsAt != null && resetsAt <= now) null else clampPercent(w.percent)
}

private const val WEEKDAYS = "日月火水木金土"

/** リセットの時刻を分に丸める: Claude.ai は 1 つの上限を 13:59:59.7、次を 14:00:00 と言うが、同じ時刻。 */
private fun toMinute(ms: Long): Long = jsRound(ms / 60_000.0).toLong() * 60_000

/** 上限がまた使えるようになる時刻（端末の時間帯）: 今日なら「17:00 にリセット」、あとなら「11月18日（水）17:00 にリセット」。 */
fun resetLabel(resetsAt: Long, now: Long, zone: TimeZone): String {
    if (resetsAt <= now) return "リセット済み"
    val d = Instant.fromEpochMilliseconds(toMinute(resetsAt)).toLocalDateTime(zone)
    val time = "${d.hour}:${d.minute.toString().padStart(2, '0')}"
    if (d.date == Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).date) return "$time にリセット"
    return "${d.month.ordinal + 1}月${d.day}日（${WEEKDAYS[d.dayOfWeek.ordinal.let { (it + 1) % 7 }]}）$time にリセット"
}

/** 下の欄の上限の名前: 「5時間」「週」「Fable 週」（スマホでは「5h」「週」「Fable」）。 */
fun shortLabel(row: LimitRow, phone: Boolean): String = when (row.kind) {
    LimitKind.FiveHour -> if (phone) "5h" else "5時間"
    LimitKind.SevenDay -> "週"
    LimitKind.SevenDaySonnet -> if (phone) "Sonnet" else "Sonnet 週"
    LimitKind.Model -> if (phone) row.model.orEmpty() else "${row.model.orEmpty()} 週"
}

/** 下の欄の、上限が戻るまで: 5 時間の上限は残りの時間（「1h05m 後」）、ほかは時刻（今日なら「17:00 まで」、あとなら「11/18 まで」）。 */
fun shortReset(kind: LimitKind, resetsAt: Long, now: Long, zone: TimeZone): String {
    if (kind == LimitKind.FiveHour) {
        val minutes = jsRound((resetsAt - now) / 60_000.0).toLong().coerceAtLeast(0)
        return "${minutes / 60}h${(minutes % 60).toString().padStart(2, '0')}m 後"
    }
    val d = Instant.fromEpochMilliseconds(toMinute(resetsAt)).toLocalDateTime(zone)
    if (d.date == Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).date) return "${d.hour}:${d.minute.toString().padStart(2, '0')} まで"
    return "${d.month.ordinal + 1}/${d.day} まで"
}

/** 下の欄が出す上限: 5 時間（プランにあれば）、週、モデルごと。 */
fun footerRows(view: LimitsView?): List<LimitRow> =
    (view as? LimitsView.Shown)?.rows?.filter { it.kind != LimitKind.SevenDaySonnet }.orEmpty()
