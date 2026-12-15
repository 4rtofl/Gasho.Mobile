// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.route

/**
 * JavaScript の `encodeURIComponent`・`decodeURIComponent` と `URLSearchParams` を写したもの。
 * Web の URL（`#/s/…`）と同じ文字列を作り、同じものを読むために使う。
 */
internal object UriEncoding {
    private const val HEX = "0123456789ABCDEF"

    /** `encodeURIComponent`: 英数字と `-_.!~*'()` のほかを、UTF-8 の %XX にする。 */
    fun encodeComponent(text: String): String = percentEncode(text) { it.isAsciiAlphanumeric() || it in "-_.!~*'()" }

    /** `decodeURIComponent`: %XX を UTF-8 として読む。形が崩れていれば [IllegalArgumentException]（JavaScript の URIError）。 */
    fun decodeComponent(text: String): String {
        if ('%' !in text) return text
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c != '%') {
                out.append(c)
                i++
                continue
            }
            val bytes = ArrayList<Byte>()
            while (i < text.length && text[i] == '%') {
                require(i + 2 < text.length) { "URI malformed" }
                val byte = hexByte(text[i + 1], text[i + 2]) ?: throw IllegalArgumentException("URI malformed")
                bytes.add(byte)
                i += 3
            }
            out.append(bytes.toByteArray().decodeToString(throwOnInvalidSequence = true))
        }
        return out.toString()
    }

    /** `URLSearchParams` の `toString()`: 英数字と `*-._` のほかを %XX にし、空白は `+` にする。 */
    fun encodeForm(pairs: List<Pair<String, String>>): String =
        pairs.joinToString("&") { (k, v) -> "${formEncode(k)}=${formEncode(v)}" }

    /** `new URLSearchParams(query)`: `&` で分け、`+` を空白に、%XX を読む（崩れた %XX はそのまま、崩れた UTF-8 は U+FFFD）。 */
    fun decodeForm(query: String): List<Pair<String, String>> {
        val body = query.removePrefix("?")
        return body.split('&').filter { it.isNotEmpty() }.map { part ->
            val eq = part.indexOf('=')
            val name = if (eq < 0) part else part.substring(0, eq)
            val value = if (eq < 0) "" else part.substring(eq + 1)
            formDecode(name) to formDecode(value)
        }
    }

    private fun formEncode(text: String): String =
        percentEncode(text, space = "+") { it.isAsciiAlphanumeric() || it in "*-._" }

    private fun formDecode(text: String): String {
        val bytes = text.replace('+', ' ').encodeToByteArray()
        val out = ArrayList<Byte>(bytes.size)
        var i = 0
        while (i < bytes.size) {
            val b = bytes[i]
            if (b == '%'.code.toByte() && i + 2 < bytes.size) {
                val byte = hexByte(bytes[i + 1].toInt().toChar(), bytes[i + 2].toInt().toChar())
                if (byte != null) {
                    out.add(byte)
                    i += 3
                    continue
                }
            }
            out.add(b)
            i++
        }
        return out.toByteArray().decodeToString()
    }

    private inline fun percentEncode(text: String, space: String? = null, keep: (Char) -> Boolean): String {
        val out = StringBuilder(text.length)
        for (byte in text.encodeToByteArray()) {
            val c = (byte.toInt() and 0xFF).toChar()
            when {
                byte >= 0 && keep(c) -> out.append(c)
                space != null && c == ' ' -> out.append(space)
                else -> {
                    val v = byte.toInt() and 0xFF
                    out.append('%').append(HEX[v shr 4]).append(HEX[v and 0xF])
                }
            }
        }
        return out.toString()
    }

    private fun hexByte(high: Char, low: Char): Byte? {
        val h = hexDigit(high) ?: return null
        val l = hexDigit(low) ?: return null
        return ((h shl 4) or l).toByte()
    }

    /** ASCII の 16 進の数字だけを読む（`digitToIntOrNull` は全角の文字も読むので使わない）。 */
    private fun hexDigit(c: Char): Int? = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> null
    }

    private fun Char.isAsciiAlphanumeric(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'
}
