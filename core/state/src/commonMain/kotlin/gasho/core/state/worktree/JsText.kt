// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Web の TypeScript と同じ答えにするための、JavaScript の文字列と JSON の決まり。[jsTrim] はホームの「最近の操作」の文でも使う。

/** JavaScript で真になる文字列（空でない）なら、そのまま。null と空の文字列は null（Web の `if (s)`・`s || …`）。 */
internal fun String?.truthy(): String? = if (isNullOrEmpty()) null else this

/** JavaScript の `trim()` が消す文字（ECMAScript の WhiteSpace と LineTerminator）。 */
internal fun Char.isJsWhitespace(): Boolean = when (this) {
    '\u0009', '\u000A', '\u000B', '\u000C', '\u000D', ' ', ' ', ' ', ' ', ' ', ' ', ' ', '　', '﻿' -> true
    in ' '..' ' -> true
    else -> false
}

/** JavaScript の正規表現の `\s` が当たる文字（[isJsWhitespace] と同じ）。正規表現の `[…]` の中に書く。Kotlin の `\s` は ASCII の空白だけ。 */
const val JS_SPACE = "\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF"

/** JavaScript の `trim()`。Kotlin の `trim()` は U+001C〜U+001F も消し、U+FEFF を消さないので使わない。 */
fun String.jsTrim(): String = trim { it.isJsWhitespace() }

/** JavaScript の `trimEnd()`。 */
internal fun String.jsTrimEnd(): String = trimEnd { it.isJsWhitespace() }

/** JavaScript の `Number.parseInt(text, 10)`。先頭の空白と符号のあとの数字だけを読む。数字が無ければ null（NaN）。 */
internal fun jsParseInt(text: String): Double? {
    var i = 0
    while (i < text.length && text[i].isJsWhitespace()) i++
    var sign = 1.0
    if (i < text.length && (text[i] == '+' || text[i] == '-')) {
        if (text[i] == '-') sign = -1.0
        i++
    }
    val start = i
    while (i < text.length && text[i] in '0'..'9') i++
    if (i == start) return null
    return sign * text.substring(start, i).toDouble()
}

private val JSON_NUMBER = Regex("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?")

/**
 * 端末の設定に保存した文字列を、JavaScript の `JSON.parse` と同じく読む。JSON として読めなければ null。
 * kotlinx.serialization は引用符の無い文字（`abc`）も値として読むので、`true`・`false`・`null`・数でないものがあれば読めないことにする。
 */
internal fun parseSaved(text: String): JsonElement? {
    val element = try {
        Json.parseToJsonElement(text)
    } catch (e: IllegalArgumentException) {
        return null
    }
    return element.takeIf { it.isStrictJson() }
}

private fun JsonElement.isStrictJson(): Boolean = when (this) {
    JsonNull -> true
    is JsonPrimitive -> isString || content == "true" || content == "false" || JSON_NUMBER.matches(content)
    is JsonArray -> all { it.isStrictJson() }
    is JsonObject -> values.all { it.isStrictJson() }
}

/** 文字列の値なら、その文字列（Web の `typeof v === "string"`）。 */
internal fun JsonElement?.stringValue(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

/** 真偽の値なら、その値（Web の `typeof v === "boolean"`）。文字列の `"true"` は真偽の値ではない。 */
internal fun JsonElement?.booleanValue(): Boolean? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toBooleanStrictOrNull()

/** 文字列だけの配列なら、その文字列のリスト（Web の `Array.isArray(v) && v.every((x) => typeof x === "string")`）。 */
internal fun JsonElement?.stringList(): List<String>? {
    val array = this as? JsonArray ?: return null
    return array.map { it.stringValue() ?: return null }
}

/** 文字列のリストを、JavaScript の `JSON.stringify` と同じ形の JSON の配列にする。 */
internal fun jsonOfStrings(values: List<String>): String = JsonArray(values.map(::JsonPrimitive)).toString()
