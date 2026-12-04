package gasho.feature.session

import gasho.core.protocol.SentFile
import gasho.core.protocol.SentFileKind
import gasho.core.protocol.TranscriptBlock
import gasho.core.state.format.decimalNumber
import gasho.core.state.format.encodeUriComponent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// 会話に出す文字の計算。Web の `components/transcript.tsx`（`toolSummary`・`pretty`・`resultLabel`・`UserText`）と
// `lib/sent-files.ts` の写し（Gasho.Web de26cba）。

/** JavaScript の正規表現の `\s` と `String.trim` が空白とする文字。Kotlin の `\s` は ASCII の空白だけなので、こちらを使う。 */
internal const val JS_SPACE = "\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF"

private val JS_SPACES = Regex("[$JS_SPACE]")

/** JavaScript の `String.trim`。 */
internal fun jsTrim(text: String): String {
    var a = 0
    var b = text.length
    while (a < b && JS_SPACES.matches(text[a].toString())) a++
    while (b > a && JS_SPACES.matches(text[b - 1].toString())) b--
    return text.substring(a, b)
}

/** ツールの呼び出しが何に対してか（コマンド・ファイル・パターン・URL…）。読めない入力（長くて切られた）は、そのまま。 */
fun toolSummary(input: String): String {
    val o = parseJson(input) as? JsonObject ?: return input
    val pick = PICKED.firstNotNullOfOrNull { k -> o[k]?.takeIf { it !is JsonNull } }
    return (pick as? JsonPrimitive)?.takeIf { it.isString }?.content ?: input
}

private val PICKED = listOf("command", "file_path", "path", "pattern", "url", "query", "description", "prompt")

private fun parseJson(text: String): JsonElement? = try {
    Json.parseToJsonElement(text)
} catch (_: IllegalArgumentException) {
    null
}

/** 入力を、字下げ 2 の JSON にする（JavaScript の `JSON.stringify(JSON.parse(input), null, 2)`）。読めない入力は、そのまま。 */
fun prettyJson(input: String): String {
    val parsed = parseJson(input) ?: return input
    return buildString { writeJson(parsed, "") }
}

private fun StringBuilder.writeJson(e: JsonElement, indent: String) {
    when (e) {
        is JsonNull -> append("null")
        is JsonPrimitive -> if (e.isString) appendQuoted(e.content) else append(jsNumberOrLiteral(e.content))
        is JsonArray -> {
            if (e.isEmpty()) return run { append("[]") }
            val inner = "$indent  "
            append("[\n")
            e.forEachIndexed { i, v ->
                append(inner)
                writeJson(v, inner)
                if (i < e.size - 1) append(',')
                append('\n')
            }
            append(indent).append(']')
        }
        is JsonObject -> {
            if (e.isEmpty()) return run { append("{}") }
            val inner = "$indent  "
            // JavaScript のオブジェクトは、配列の添字の形の名前（"0"・"12"）を、小さい順に先に並べる。
            val keys = e.keys.filter(::isIndexKey).sortedBy { it.toLong() } + e.keys.filterNot(::isIndexKey)
            append("{\n")
            keys.forEachIndexed { i, k ->
                append(inner)
                appendQuoted(k)
                append(": ")
                writeJson(e.getValue(k), inner)
                if (i < keys.size - 1) append(',')
                append('\n')
            }
            append(indent).append('}')
        }
    }
}

private fun isIndexKey(k: String): Boolean =
    k.isNotEmpty() && k.length <= 10 && k.all { it in '0'..'9' } && (k == "0" || k[0] != '0') && k.toLong() < 4_294_967_295L

/** 数と true・false を、JavaScript の `String(数)` と同じ形で書く（`1.0` は `1`、`1E3` は `1000`）。 */
private fun jsNumberOrLiteral(raw: String): String {
    if (raw == "true" || raw == "false") return raw
    if (Regex("-?(0|[1-9][0-9]{0,14})").matches(raw)) return raw
    val d = raw.toDoubleOrNull() ?: return raw
    if (d == 0.0) return "0"
    if (d % 1.0 == 0.0 && kotlin.math.abs(d) < 1e21) return d.toLong().toString()
    val s = d.toString()
    val e = s.indexOf('E')
    if (e < 0) return s
    val exp = s.substring(e + 1)
    return s.substring(0, e).removeSuffix(".0") + "e" + (if (exp.startsWith("-")) exp else "+$exp")
}

/** JavaScript の `JSON.stringify` の文字の書き方。 */
private fun StringBuilder.appendQuoted(text: String) {
    append('"')
    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\b' -> append("\\b")
            c == '\u000C' -> append("\\f")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c.code < 0x20 -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
            c.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate() -> {
                append(c).append(text[i + 1])
                i++
            }
            c.isSurrogate() -> append("\\u").append(c.code.toString(16))
            else -> append(c)
        }
        i++
    }
    append('"')
}

/** 畳みに出す結果の札（「結果（1,234 文字）」「エラー（…）」）。 */
fun resultLabel(r: TranscriptBlock.ToolResult): String =
    "${if (r.isError) "エラー" else "結果"}（${decimalNumber(r.content.length.toDouble(), 0)} 文字）"

/** あなたの発言の一部: 文字か、Gasho から送ったファイル。 */
sealed interface UserPart {
    data class Text(val text: String) : UserPart

    data class File(val name: String, val path: String) : UserPart
}

/** Gasho から送ったファイル: gasho-daemon が保存し、`@パス` の 1 行で書いた。 */
private val ATTACHMENT_LINE = Regex("^@([^$JS_SPACE]*/gasho/attachments/[^/$JS_SPACE]+/([^$JS_SPACE]+))\\z")
private val ATTACHMENT_STAMP = Regex("^\\d{8}T\\d{6}-\\d+-")

/** あなたが打った文字を、文字と、Gasho から送ったファイルに分ける。 */
fun userParts(text: String): List<UserPart> {
    val parts = mutableListOf<UserPart>()
    for (line in text.split("\n")) {
        val m = ATTACHMENT_LINE.find(jsTrim(line))
        val last = parts.lastOrNull()
        val path = m?.groupValues?.get(1).orEmpty()
        val name = m?.groupValues?.get(2).orEmpty()
        when {
            path.isNotEmpty() && name.isNotEmpty() -> parts += UserPart.File(name.replace(ATTACHMENT_STAMP, ""), path)
            last is UserPart.Text -> parts[parts.lastIndex] = UserPart.Text(last.text + "\n" + line)
            else -> parts += UserPart.Text(line)
        }
    }
    return parts
}

/** Gasho サーバーを通して、セッションの working server から画像と動画を読む所（Web の `mediaUrl`）。Gasho サーバーからの相対。 */
fun mediaUrl(machine: String, sessionId: String, file: String): String =
    "/media/${encodeUriComponent(machine)}/${encodeUriComponent(sessionId)}?path=${encodeUriComponent(file)}"

/** パスのファイルの名前。 */
fun fileName(file: String): String = file.trimEnd('/').substringAfterLast('/').ifEmpty { file }

/** 1 回の呼び出しで送ったファイルの出し方（Web の `sentFilesLayout`）。 */
data class SentFilesLayout(
    /** そのまま出す画像と動画（Claude がファイルとして送った `attach` なら無い）。 */
    val shown: List<SentFile>,
    /** 名前で出すほかのファイル。 */
    val listed: List<SentFile>,
    /** 大きく出すときに順に見る画像と動画（名前で出すものも）。Claude が送った順。 */
    val viewable: List<SentFile>,
)

fun sentFilesLayout(files: List<SentFile>, attach: Boolean): SentFilesLayout {
    val viewable = files.filter { it.kind != SentFileKind.File }
    val shown = if (attach) emptyList() else viewable
    return SentFilesLayout(shown, files.filter { f -> shown.none { it === f } }, viewable)
}
