// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.format

import kotlin.math.abs
import kotlin.math.floor

// Web の TypeScript と同じ文字にするための、JavaScript の数の決まり（`Math.round`・`toFixed`・`Intl.NumberFormat("ja-JP")`）。
// `jsRound`・`jsToFixed` は、Web の数の書き方を写す機能のモジュールも使う。ほかはこのパッケージの中だけで使う。

/** JavaScript の `Math.round`。ちょうど真ん中は大きい方へ丸める（`-2.5` は `-2`）。`kotlin.math.round` は偶数へ丸めるので使わない。 */
fun jsRound(x: Double): Double {
    if (x.isNaN() || x.isInfinite()) return x
    val f = floor(x)
    return if (x - f >= 0.5) f + 1 else f
}

/**
 * JavaScript の `x.toFixed(digits)`（[digits] は 0〜3）。double の値そのもの（1.005 は 1.00499…）を丸め、ちょうど真ん中なら
 * 0 から遠い方へ丸める。10^21 以上は JavaScript の `String(x)`（`1e+21`）、負の数は 0 になっても `-` を付ける（`-0.00`）。
 */
fun jsToFixed(x: Double, digits: Int): String {
    require(digits in 0..3) { "digits は 0〜3: $digits" }
    if (x.isNaN()) return "NaN"
    if (x.isInfinite()) return if (x > 0) "Infinity" else "-Infinity"
    val sign = if (x < 0) "-" else ""
    val a = abs(x)
    if (a >= 1e21) return sign + jsExponential(a)
    // a = mantissa × 2^exponent。mantissa は 53 ビットまで。
    val bits = a.toRawBits()
    val biased = ((bits ushr 52) and 0x7FF).toInt()
    val fraction = bits and 0xFFFFFFFFFFFFFL
    val mantissa = if (biased == 0) fraction else fraction or (1L shl 52)
    val exponent = if (biased == 0) -1074 else biased - 1075
    if (exponent >= 0) return sign + shiftedDecimal(mantissa, exponent) + (if (digits > 0) "." + "0".repeat(digits) else "")
    // n = floor(a × 10^digits + 0.5) を、2 進のまま正確に求める。scaled は 2^63 未満。
    val scaled = mantissa * POW10[digits]
    val k = -exponent
    val n = if (k >= 64) 0L else ((scaled.toULong() + (1uL shl (k - 1))) shr k).toLong()
    val text = n.toString().padStart(digits + 1, '0')
    return sign + if (digits == 0) text else text.dropLast(digits) + "." + text.takeLast(digits)
}

private val POW10 = longArrayOf(1, 10, 100, 1000)

/** [mantissa] × 2^[shift] の 10 進（整数）。 */
private fun shiftedDecimal(mantissa: Long, shift: Int): String {
    if (shift <= 10) return (mantissa shl shift).toString()
    val digits = (mantissa shl 10).toString().map { it - '0' }.toMutableList()
    repeat(shift - 10) {
        var carry = 0
        for (i in digits.indices.reversed()) {
            val d = digits[i] * 2 + carry
            digits[i] = d % 10
            carry = d / 10
        }
        if (carry > 0) digits.add(0, carry)
    }
    return digits.joinToString("")
}

/** JavaScript の `String(x)`（1200 は `1200`、0.1 + 0.2 は `0.30000000000000004`、1e21 は `1e+21`、-0 は `0`）。 */
fun jsString(x: Double): String {
    if (x.isNaN()) return "NaN"
    if (x.isInfinite()) return if (x > 0) "Infinity" else "-Infinity"
    if (x == 0.0) return "0"
    val sign = if (x < 0) "-" else ""
    val d = shortestDecimal(abs(x))
    val k = d.digits.length
    val n = d.point
    val body = when {
        n in k..21 -> d.digits + "0".repeat(n - k)
        n in 1..21 -> d.digits.take(n) + "." + d.digits.drop(n)
        n in -5..0 -> "0." + "0".repeat(-n) + d.digits
        else -> {
            val e = n - 1
            d.digits.take(1) + (if (k > 1) "." + d.digits.drop(1) else "") + "e" + (if (e >= 0) "+" else "-") + abs(e)
        }
    }
    return sign + body
}

/** 10^21 以上の正の数の、JavaScript の `String(x)`（`1.5e+22`）。 */
private fun jsExponential(a: Double): String {
    val d = shortestDecimal(a)
    val head = d.digits.take(1) + if (d.digits.length > 1) "." + d.digits.drop(1) else ""
    return "${head}e+${d.point - 1}"
}

/** 10 進の数 0.[digits] × 10^[point]。[digits] は先頭と末尾に 0 を持たない。0 は [digits] が空。 */
internal class Decimal(val digits: String, val point: Int) {
    val isZero: Boolean get() = digits.isEmpty()

    /**
     * 上から [keep] 桁を残し、次の桁が 5 以上なら繰り上げる（ICU の halfExpand）。桁は元に戻せるいちばん短いものなので、
     * 次の桁だけで決まる。
     */
    fun roundAt(keep: Int): Decimal {
        if (keep >= digits.length) return this
        if (keep < 0) return ZERO
        if (digits[keep] < '5') return of(digits.take(keep), point)
        val chars = digits.take(keep).toCharArray()
        var i = chars.size - 1
        while (i >= 0 && chars[i] == '9') i--
        if (i < 0) return Decimal("1", point + 1)
        chars[i] = chars[i] + 1
        return of(chars.concatToString(0, i + 1), point)
    }

    /** 小数点を [by] 桁だけ右へ動かす（10^[by] 倍）。 */
    fun shift(by: Int): Decimal = if (isZero) this else Decimal(digits, point + by)

    /** 整数の部分の 10 進。 */
    fun integerPart(): String = if (point <= 0) "0" else digits.take(point).padEnd(point, '0')

    /** 小数の部分の 10 進（末尾の 0 は無い）。 */
    fun fractionPart(): String = when {
        isZero -> ""
        point >= 0 -> digits.drop(point)
        else -> "0".repeat(-point) + digits
    }

    fun toDouble(): Double = if (isZero) 0.0 else "0.${digits}E$point".toDouble()

    companion object {
        val ZERO = Decimal("", 0)

        /** 先頭と末尾の 0 を除いて作る。 */
        fun of(digits: String, point: Int): Decimal {
            val lead = digits.indexOfFirst { it != '0' }
            if (lead < 0) return ZERO
            return Decimal(digits.substring(lead).trimEnd('0'), point - lead)
        }
    }
}

/**
 * 0 以上の有限の数の、元に戻せるいちばん短い 10 進の桁（JavaScript の `String(x)` と ICU が使う桁）。
 * Kotlin の `toString()` の桁を使い、それより短くても同じ数に戻る桁があれば、そちらにする。
 */
internal fun shortestDecimal(a: Double): Decimal {
    if (a == 0.0) return Decimal.ZERO
    val text = a.toString()
    val e = text.indexOfFirst { it == 'E' || it == 'e' }
    val mantissa = if (e < 0) text else text.substring(0, e)
    val exponent = if (e < 0) 0 else text.substring(e + 1).toInt()
    val dot = mantissa.indexOf('.')
    val integer = if (dot < 0) mantissa else mantissa.substring(0, dot)
    val fraction = if (dot < 0) "" else mantissa.substring(dot + 1)
    var d = Decimal.of(integer + fraction, integer.length + exponent)
    while (d.digits.length > 1) {
        val shorter = d.roundAt(d.digits.length - 1)
        if (shorter.toDouble() != a) break
        d = shorter
    }
    return d
}

/** 負の数と -0 なら true（Intl.NumberFormat は `-0` にも `-` を付ける）。 */
internal fun Double.hasMinus(): Boolean = toRawBits() < 0L

/**
 * 整数の部分を 3 桁ずつ `,` で区切る。[min2] が true なら、5 桁以上のときだけ区切る
 * （`Intl.NumberFormat` の `useGrouping` の既定。普通は `"auto"`、`notation: "compact"` では `"min2"`）。
 */
internal fun groupDigits(integer: String, min2: Boolean = false): String {
    if (integer.length <= 3 || (min2 && integer.length < 5)) return integer
    val head = integer.length % 3
    return buildList {
        if (head > 0) add(integer.take(head))
        for (i in head until integer.length step 3) add(integer.substring(i, i + 3))
    }.joinToString(",")
}

/** 丸めた数の、`1,234.5` の形（符号と単位は付けない）。 */
internal fun Decimal.plainText(min2: Boolean = false): String {
    val fraction = fractionPart()
    return groupDigits(integerPart(), min2) + if (fraction.isEmpty()) "" else ".$fraction"
}
