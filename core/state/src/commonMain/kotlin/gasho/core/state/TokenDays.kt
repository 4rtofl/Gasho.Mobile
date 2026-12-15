// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.protocol.TokenDay
import kotlinx.datetime.LocalDate

// working server が知らせる、日ごとのトークン（Web の `lib/token-days.ts`）。日は、端末の時間帯にかかわらず日本時間で数える。

private const val JST_MS = 9 * 3_600_000L
private const val DAY_MS = 86_400_000L

/** 時刻 [at]（ms）が入る日本時間の日（YYYY-MM-DD。Web の `tokenDayOf`）。 */
fun tokenDayOf(at: Long): String {
    val day = (at + JST_MS).floorDiv(DAY_MS)
    return LocalDate.fromEpochDays(day.toInt()).toString()
}

/** すべての working server の日ごとのトークンを、日ごとに足す。古い日から並べる（Web の `sumTokenDays`）。 */
fun sumTokenDays(byMachine: Map<String, List<TokenDay>>): List<TokenDay> {
    val sum = HashMap<String, Long>()
    for (days in byMachine.values) for (d in days) sum[d.day] = (sum[d.day] ?: 0L) + d.tokens
    return sum.entries.sortedBy { it.key }.map { TokenDay(it.key, it.value) }
}

/** working server の日ごとのトークンに、[changed] を入れる。[changed] の値は、その日の新しい合計。古い日から並べる。 */
fun mergeTokenDays(days: List<TokenDay>, changed: List<TokenDay>): List<TokenDay> {
    val merged = LinkedHashMap<String, Long>()
    for (d in days) merged[d.day] = d.tokens
    for (d in changed) merged[d.day] = d.tokens
    return merged.entries.sortedBy { it.key }.map { TokenDay(it.key, it.value) }
}
