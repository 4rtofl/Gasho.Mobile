package gasho.core.state

import gasho.core.protocol.TokenDay

// working server が知らせる、日ごとのトークン（Web の `lib/token-days.ts`）。日は日本時間で数える。

/** working server の日ごとのトークンに、[changed] を入れる。[changed] の値は、その日の新しい合計。古い日から並べる。 */
fun mergeTokenDays(days: List<TokenDay>, changed: List<TokenDay>): List<TokenDay> {
    val merged = LinkedHashMap<String, Long>()
    for (d in days) merged[d.day] = d.tokens
    for (d in changed) merged[d.day] = d.tokens
    return merged.entries.sortedBy { it.key }.map { TokenDay(it.key, it.value) }
}
