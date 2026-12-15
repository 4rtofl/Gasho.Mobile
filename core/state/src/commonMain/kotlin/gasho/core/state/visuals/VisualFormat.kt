// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.visuals

import gasho.core.state.format.compactText
import gasho.core.state.format.decimalNumber
import gasho.core.state.format.jsRound

// 返答の `gasho-ui` のブロックの `format`（宣言）から、数の書き方を作る（4rtofl/Gasho.Epic#647 の試作の
// `common/visuals/format.ts` の `formatters().full` の写し）。文字は `Intl.NumberFormat("ja-JP", …)` と同じにする。

/** 数の書き方の宣言（`format`）。エージェントは関数を渡せないので、宣言から書き方を組み立てる。 */
data class VisualFormat(
    /** number・percent・currency・duration。ほかの値と無いときは number。 */
    val style: String? = null,
    /** number の単位（「件」「本」）。数のあとに空白を挟んで付ける。 */
    val unit: String? = null,
    /** currency の通貨（ISO 4217 の 3 文字）。無ければ JPY。 */
    val currency: String? = null,
    /** 小数の桁の上限。 */
    val digits: Int? = null,
    /** 1.2万 のように短く書くか（number・currency）。 */
    val compact: Boolean = false,
)

/** [format] の宣言で数を書く（表・見出しの値）。 */
fun formatValue(n: Double, format: VisualFormat?): String {
    val f = format ?: VisualFormat()
    return when (f.style) {
        "percent" -> decimalNumber(n, f.digits ?: 1) + "%"
        "currency" -> {
            val currency = f.currency ?: "JPY"
            if (f.compact) currencyText(compactText(n), currency) else currencyNumber(n, currency, f.digits ?: if (currency == "JPY") 0 else 2)
        }
        "duration" -> durationText(n)
        else -> (if (f.compact) compactText(n) else decimalNumber(n, f.digits ?: 1)) + (f.unit?.let { " $it" } ?: "")
    }
}

/**
 * `Intl.NumberFormat("ja-JP", { style: "currency", currency, maximumFractionDigits })`。小数は [maxDigits] 桁までで、通貨の桁
 * （円は 0、ドルは 2）までは 0 を補う（$3.00）。
 */
fun currencyNumber(n: Double, currency: String, maxDigits: Int): String {
    val minDigits = minOf(currencyDigits(currency), maxDigits)
    return currencyText(padFraction(decimalNumber(n, maxDigits), minDigits), currency)
}

/** 書いた数 [number]（符号つき）に、通貨の印を付ける（-￥1,235・CHF 3.00）。 */
private fun currencyText(number: String, currency: String): String {
    val sign = if (number.startsWith("-")) "-" else ""
    val body = number.removePrefix("-")
    val symbol = CURRENCY_SYMBOLS[currency] ?: "$currency "
    return sign + symbol + body
}

/** ja-JP の通貨の印（CLDR）。無い通貨は、3 文字の名前と空白（`CHF 3.00`）。 */
private val CURRENCY_SYMBOLS = mapOf(
    "JPY" to "￥",
    "USD" to "$",
    "EUR" to "€",
    "GBP" to "£",
    "KRW" to "₩",
    "INR" to "₹",
    "AUD" to "A$",
    "CAD" to "CA$",
    "HKD" to "HK$",
    "TWD" to "NT$",
    "CNY" to "元 ",
)

/** 小数を持たない通貨（ISO 4217）。ほかは 2 桁として扱う。 */
private val ZERO_DIGIT_CURRENCIES = setOf("JPY", "KRW", "VND", "CLP", "ISK", "PYG", "UGX", "XAF", "XOF")

private fun currencyDigits(currency: String): Int = if (currency in ZERO_DIGIT_CURRENCIES) 0 else 2

/** 小数を [min] 桁まで 0 で補う。 */
private fun padFraction(text: String, min: Int): String {
    if (min <= 0) return text
    val dot = text.indexOf('.')
    val have = if (dot < 0) 0 else text.length - dot - 1
    if (have >= min) return text
    return (if (dot < 0) "$text." else text) + "0".repeat(min - have)
}

/** 秒を「8 分 20 秒」「1 時間 5 分」で書く。 */
fun durationText(sec: Double): String {
    val s = jsRound(sec).toLong()
    if (s < 60) return "$s 秒"
    val m = s / 60
    val r = s % 60
    if (m < 60) return if (r != 0L) "$m 分 $r 秒" else "$m 分"
    val h = m / 60
    val mm = m % 60
    return if (mm != 0L) "$h 時間 $mm 分" else "$h 時間"
}

/** 表の割合・増減の数（`Intl.NumberFormat("ja-JP", { maximumFractionDigits: 1 })`）。 */
internal fun plainNumber(n: Double): String = decimalNumber(n, 1)
