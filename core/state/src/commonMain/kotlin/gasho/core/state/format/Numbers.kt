// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.format

// Web の数の書き方の写し（Gasho.Web 6eaa88c）。`apps/web/src/views/home.tsx` の `compact`（トークン数）・`share`（割合）と、
// `apps/web/src/components/ui/stat-card.tsx` の `numberFormat`・`defaultFormat`（Stat Card の数）。

/**
 * home.tsx の `compact`。1 万未満は整数に丸めて 3 桁ごとに区切り（1,847）、1 万からは万・億・兆・京で小数 1 桁まで（7.6万）。
 * `Intl.NumberFormat("ja-JP", { notation: "compact", maximumFractionDigits: 1 })` と同じ文字。
 */
fun compactNumber(n: Double): String = if (n < 10_000) decimalNumber(n, 0) else compactText(n)

/** [compactNumber] の Long 版。Web と同じく double にしてから書く（2^53 を超える数は丸まる）。 */
fun compactNumber(n: Long): String = compactNumber(n.toDouble())

/**
 * home.tsx の `share`: [part] が [whole] に占める割合を、小数 1 桁までの % で書く（`33.3%`・`50%`）。0.1% に満たない割合は 0% と書かず
 * 「0.1% 未満」にする。[whole] が 0 なら 0%。
 */
fun shareText(part: Double, whole: Double): String {
    val pct = if (whole > 0) part / whole * 100 else 0.0
    if (pct > 0 && pct < 0.1) return "0.1% 未満"
    // `${Math.round(pct * 10) / 10}%`: JavaScript の `String(数)` は、区切らず、末尾の 0 を付けない。
    val n = jsRound(pct * 10) / 10
    val d = shortestDecimal(if (n.hasMinus()) -n else n)
    val fraction = d.fractionPart()
    return (if (n < 0) "-" else "") + d.integerPart() + (if (fraction.isEmpty()) "" else ".$fraction") + "%"
}

/**
 * stat-card.tsx の `numberFormat`（`Intl.NumberFormat("ja-JP", { maximumFractionDigits })`）。小数は [maxFractionDigits] 桁まで、
 * 末尾の 0 は付けず、整数の部分は 3 桁ごとに区切る（1,234.6）。
 */
fun decimalNumber(n: Double, maxFractionDigits: Int = 1): String {
    require(maxFractionDigits in 0..100) { "maxFractionDigits は 0〜100（Intl.NumberFormat と同じ）: $maxFractionDigits" }
    if (n.isNaN()) return "NaN"
    val sign = if (n.hasMinus()) "-" else ""
    if (n.isInfinite()) return "$sign∞"
    val d = shortestDecimal(if (n.hasMinus()) -n else n)
    return sign + d.roundAt(d.point + maxFractionDigits).plainText()
}

/** ja の短い書き方の単位（CLDR）。京より大きい数は京で書く（10,000京）。 */
private val COMPACT_UNITS = listOf(16 to "京", 12 to "兆", 8 to "億", 4 to "万")

/** 一番上の桁が 10^[magnitude] の数を書く単位の、10 の何乗か。1 万未満は 0（単位なし）。 */
private fun compactPower(magnitude: Int): Int = COMPACT_UNITS.firstOrNull { magnitude >= it.first }?.first ?: 0

/**
 * `Intl.NumberFormat("ja-JP", { notation: "compact", maximumFractionDigits: 1 })`。1 万未満も小数 1 桁まで書き、5 桁以上だけ
 * 区切る（1234.6・1.2万）。丸めて桁が上がったら（9999.95万）、上の単位で書き直す（1億）。
 */
fun compactText(n: Double): String {
    if (n.isNaN()) return "NaN"
    val sign = if (n.hasMinus()) "-" else ""
    if (n.isInfinite()) return "$sign∞"
    val d = shortestDecimal(if (n.hasMinus()) -n else n)
    if (d.isZero) return sign + "0"
    val magnitude = d.point - 1
    fun scaled(x: Decimal, power: Int): Decimal = x.shift(-power).let { it.roundAt(it.point + 1) }
    var power = compactPower(magnitude)
    var r = scaled(d, power)
    if (!r.isZero && r.point - 1 != magnitude - power) {
        val next = compactPower(magnitude + 1)
        if (next != power) {
            r = scaled(r, next - power)
            power = next
        }
    }
    val unit = COMPACT_UNITS.firstOrNull { it.first == power }?.second ?: ""
    return sign + r.plainText(min2 = true) + unit
}
