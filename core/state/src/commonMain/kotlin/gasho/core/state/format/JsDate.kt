// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.format

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.time.Instant

// Web の TypeScript と同じ日時にするための、JavaScript の `new Date(text)` の読み方。このパッケージの中だけで使う。
// 読むのは ISO 8601 の形（ECMAScript の Date Time String Format）と、V8 が同じく読む小文字の t・z、T の代わりの空白、
// コロンの無い時差（+0900）。V8 がほかに読む形（`2026/11/14 16:05`、`Sat Nov 14 2026` など）は読まない。

private val ISO_DATE_TIME = Regex(
    "([+-]\\d{6}|\\d{4})(?:-(\\d{2})(?:-(\\d{2}))?)?" +
        "(?:[Tt ](\\d{2}):(\\d{2})(?::(\\d{2})(?:\\.(\\d+))?)?)?" +
        "([Zz]|[+-]\\d{2}:?\\d{2})?",
)

/** JavaScript の Date が持てる時刻の端（±8.64e15 ms、±275760 年）。 */
private const val MAX_MS = 8_640_000_000_000_000L
private const val DAY_MS = 86_400_000L

/**
 * JavaScript の `new Date(text)` の時刻。読めなければ null（Invalid Date）。日付だけの形は UTC、時刻があって時差の無い形は [zone] の日時。
 * V8 と同じく、日は月にかかわらず 31 まで読んで次の月へ繰り越し（2 月 30 日は 3 月 2 日）、24:00 は次の日の 0:00、秒の小数は 3 桁で切る。
 */
internal fun parseJsDate(text: String, zone: TimeZone): Instant? {
    val g = ISO_DATE_TIME.matchEntire(text)?.groupValues ?: return null
    if (g[1] == "-000000") return null
    val year = g[1].toLong()
    val month = g[2].ifEmpty { "1" }.toInt()
    val day = g[3].ifEmpty { "1" }.toInt()
    val hasTime = g[4].isNotEmpty()
    val hour = g[4].ifEmpty { "0" }.toInt()
    val minute = g[5].ifEmpty { "0" }.toInt()
    val second = g[6].ifEmpty { "0" }.toInt()
    val millis = g[7].take(3).padEnd(3, '0').toInt()
    if (month !in 1..12 || day !in 1..31 || hour > 24 || minute > 59 || second > 59) return null
    if (hour == 24 && (minute != 0 || second != 0 || millis != 0)) return null
    // 時差を入れる前の、壁の時計の時刻（UTC として数えた ms）。
    val wall = (daysFromCivil(year, month) + day - 1) * DAY_MS + hour * 3_600_000L + minute * 60_000L + second * 1000L + millis
    if (abs(wall) > MAX_MS + 2 * DAY_MS) return null
    val offset = g[8]
    val epochMs = when {
        offset.isEmpty() && hasTime ->
            Instant.fromEpochMilliseconds(wall).toLocalDateTime(TimeZone.UTC).toInstant(zone).toEpochMilliseconds()
        offset.isEmpty() || offset == "Z" || offset == "z" -> wall
        else -> {
            val digits = offset.substring(1).replace(":", "")
            val hours = digits.take(2).toInt()
            val minutes = digits.drop(2).toInt()
            if (hours > 23 || minutes > 59) return null
            val ms = (hours * 60L + minutes) * 60_000L
            if (offset[0] == '+') wall - ms else wall + ms
        }
    }
    if (abs(epochMs) > MAX_MS) return null
    return Instant.fromEpochMilliseconds(epochMs)
}

/** [year] 年 [month] 月 1 日の、1970-01-01 からの日数（先発グレゴリオ暦。Howard Hinnant の days_from_civil）。 */
private fun daysFromCivil(year: Long, month: Int): Long {
    val y = if (month <= 2) year - 1 else year
    val era = y.floorDiv(400L)
    val yearOfEra = y - era * 400
    val dayOfYear = (153 * ((month + 9) % 12) + 2) / 5
    val dayOfEra = yearOfEra * 365 + yearOfEra / 4 - yearOfEra / 100 + dayOfYear
    return era * 146_097 + dayOfEra - 719_468
}
