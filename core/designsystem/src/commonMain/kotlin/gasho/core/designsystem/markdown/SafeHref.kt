// SPDX-FileCopyrightText: 2026 4rtofl
// SPDX-FileCopyrightText: 2026 Suraj Maurya
//
// SPDX-License-Identifier: MIT
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.markdown

// Web の `components/ui/ai-response.tsx` の `safeHref`（easyui.site の AIResponse）の写し。Web はブラウザーの URL の読み方
// （`new URL(value, base)`）で確かめるので、アプリは同じ結果になる所だけを読む: 前後の空白、制御文字、スキームの大文字、
// スキームの後ろの `\` と `/` の数、`//ホスト` で始まる相対の書き方、ユーザー名の入った `https://信頼@悪い`。

private val ALLOWED = setOf("http", "https", "mailto")

private val SCHEME = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*):")

/** リンクにしてよい行き先（http・https・mailto と、相対の行き先）。リンクにしてはいけないものは null。 */
fun safeHref(raw: String?): String? {
    if (raw == null) return null
    val value = raw.trim()
    if (value.isEmpty() || value.any { it.code <= 0x1f || it.code == 0x7f }) return null
    val scheme = SCHEME.find(value)
    if (scheme == null) {
        // `//host/x` と `\\host` は、ページと同じスキーム（https）のほかのホスト。
        if (value.length >= 2 && value[0] in SLASHES && value[1] in SLASHES) return webHref("https", value)
        return value
    }
    val name = scheme.groupValues[1].lowercase()
    if (name !in ALLOWED) return null
    val rest = value.substring(scheme.value.length)
    return if (name == "mailto") "mailto:" + encode(rest, PATH_KEEP) else webHref(name, rest)
}

private const val SLASHES = "/\\"

/** http・https の行き先を、ブラウザーの `URL.href` と同じ形にする。ユーザー名かパスワードがあれば null。 */
private fun webHref(scheme: String, afterScheme: String): String? {
    val rest = afterScheme.trimStart('/', '\\')
    val authorityEnd = rest.indexOfFirst { it == '/' || it == '\\' || it == '?' || it == '#' }.let { if (it < 0) rest.length else it }
    val authority = rest.substring(0, authorityEnd)
    val at = authority.lastIndexOf('@')
    if (at >= 0 && authority.substring(0, at).isNotEmpty()) return null
    val hostPort = authority.substring(at + 1)
    val colon = hostPort.lastIndexOf(':').takeIf { it >= 0 && !hostPort.endsWith(']') }
    val host = (if (colon != null) hostPort.substring(0, colon) else hostPort).lowercase()
    if (host.isEmpty()) return null
    val port = colon?.let { hostPort.substring(it + 1) }?.takeIf { it.isNotEmpty() }
    if (port != null && (!port.all(Char::isDigit) || port.toInt() > 65535)) return null
    val shownPort = port?.trimStart('0')?.ifEmpty { "0" }?.takeIf { it != DEFAULT_PORTS[scheme] }
    var tail = rest.substring(authorityEnd)
    val hash = tail.indexOf('#').let { if (it < 0) "" else tail.substring(it) }
    if (hash.isNotEmpty()) tail = tail.substring(0, tail.length - hash.length)
    val query = tail.indexOf('?').let { if (it < 0) "" else tail.substring(it) }
    val path = tail.substring(0, tail.length - query.length).replace('\\', '/').ifEmpty { "/" }
    return buildString {
        append(scheme).append("://").append(host)
        if (shownPort != null) append(':').append(shownPort)
        append(encode(path, PATH_KEEP))
        append(encode(query, QUERY_KEEP))
        append(encode(hash, FRAGMENT_KEEP))
    }
}

private val DEFAULT_PORTS = mapOf("http" to "80", "https" to "443")

/** `URL.href` が書いたまま残す ASCII の記号（それ以外の空白・引用符・山かっこと、ASCII の外は % で書く）。 */
private const val PATH_KEEP = "!$%&'()*+,-./:;=@[]^_|~?#{}"
private const val QUERY_KEEP = "!$%&'()*+,-./:;=?@[]^_`{|}~\\"
private const val FRAGMENT_KEEP = "!#$%&'()*+,-./:;=?@[]^_{|}~\\"

private fun encode(text: String, keep: String): String = buildString {
    var i = 0
    while (i < text.length) {
        val c = text[i]
        val pair = c.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()
        when {
            c.code < 0x80 && (c.isLetterOrDigit() || c in keep) -> append(c)
            else -> text.substring(i, if (pair) i + 2 else i + 1).encodeToByteArray().forEach { b ->
                append('%').append(HEX[(b.toInt() shr 4) and 0xF]).append(HEX[b.toInt() and 0xF])
            }
        }
        i += if (pair) 2 else 1
    }
}

private const val HEX = "0123456789ABCDEF"
