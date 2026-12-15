// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.files

import gasho.core.state.files.Eol
import kotlin.math.ceil
import kotlin.math.roundToLong

// Web の `lib/file-text.ts` の写し（Gasho.Web de26cba）。ファイルのパネルが出し、書き換えるファイルの文字。入力欄は改行を
// `\n` だけで持つので、ファイルの改行（と BOM）は、書くときに外して、保存するときに戻す。場所はセッションのフォルダーからの
// `/` 区切り（gasho-daemon が受け取る形）。

private const val BOM = '﻿'

/** 入力欄に入れる文字と、保存するときに戻す改行と BOM（`EditableText`）。 */
internal data class EditableText(val value: String, val eol: Eol, val bom: Boolean)

/**
 * 書くためのファイルの文字。ほとんどの行が `\r\n` で終わるファイルは、保存するときも `\r\n` にする。2 つが混ざったファイルは、
 * 多い方にする（少ない方で終わっていた行は変わる）。
 */
internal fun toEditable(text: String): EditableText {
    val bom = text.startsWith(BOM)
    val body = if (bom) text.substring(1) else text
    val crlf = Regex("\r\n").findAll(body).count()
    val lf = body.count { it == '\n' } - crlf
    return EditableText(body.replace(Regex("\r\n?"), "\n"), if (crlf > lf) Eol.CrLf else Eol.Lf, bom)
}

/** 保存する文字: 入力欄の文字に、ファイルの改行と BOM を戻したもの。 */
internal fun fromEditable(value: String, eol: Eol, bom: Boolean): String {
    val lines = value.replace(Regex("\r\n?"), "\n")
    val body = if (eol == Eol.CrLf) lines.replace("\n", "\r\n") else lines
    return if (bom) "$BOM$body" else body
}

/** フォルダー [dir]（`""` はセッションのフォルダー）の中の [name] の場所。 */
internal fun joinPath(dir: String, name: String): String = if (dir.isEmpty()) name else "$dir/$name"

/** 入っているフォルダー（セッションのフォルダーなら `""`）。 */
internal fun parentPath(path: String): String {
    val i = path.lastIndexOf('/')
    return if (i < 0) "" else path.substring(0, i)
}

/** 場所の最後の名前。 */
internal fun baseName(path: String): String = path.substring(path.lastIndexOf('/') + 1)

/** セッションのフォルダーから [path] までのフォルダー: それぞれの名前と場所。 */
internal fun pathSteps(path: String): List<Pair<String, String>> {
    if (path.isEmpty()) return emptyList()
    val names = path.split('/')
    return names.mapIndexed { i, name -> name to names.subList(0, i + 1).joinToString("/") }
}

/**
 * バイトの大きさ: 「820 B」「12.4 KB」「3.1 MB」。10 未満は小数 1 桁で、切り上げる（1 MB を少し超えたファイルは「1.0 MB」でなく
 * 「1.1 MB」）。
 */
internal fun formatBytes(n: Long): String {
    fun shown(x: Double): String {
        if (x >= 10) return x.roundToLong().toString()
        val tenths = ceil(x * 10 - 1e-9).toLong()
        return "${tenths / 10}.${tenths % 10}"
    }
    if (n < 1024) return "$n B"
    val kb = n / 1024.0
    if (kb < 1024) return "${shown(kb)} KB"
    return "${shown(kb / 1024)} MB"
}

/** 文字のほかに、表示したもの（Markdown）・画像（SVG）でも出すファイル。 */
internal fun isMarkdown(path: String): Boolean = Regex("\\.(md|markdown|mdx)$", RegexOption.IGNORE_CASE).containsMatchIn(path)
internal fun isSvg(path: String): Boolean = Regex("\\.svg$", RegexOption.IGNORE_CASE).containsMatchIn(path)

/** 画像の名前のファイル（一覧の絵を `FileImage` にする）。 */
internal fun isImageName(name: String): Boolean = Regex("\\.(png|jpe?g|gif|webp|avif|bmp|ico|svg)$", RegexOption.IGNORE_CASE).containsMatchIn(name)

/** [name] を、出しているフォルダーの新しいファイルの名前にできない理由。できれば null（gasho-daemon がもう一度見る）。 */
internal fun newFileNameProblem(name: String): String? = when {
    name.isBlank() -> "ファイルの名前を入れてください。"
    name != name.trim() -> "ファイルの名前の前後に空白は使えません。"
    name == "." || name == ".." -> "この名前は使えません。"
    '/' in name -> "名前に / は使えません。ほかのフォルダーに作るときは、そのフォルダーを開いてから作ってください。"
    name.any { it.isISOControl() } -> "ファイルの名前に改行や制御文字は使えません。"
    name.encodeToByteArray().size > 255 -> "ファイルの名前が長すぎます。"
    else -> null
}

/**
 * エディターの数え方の行の数（最後の改行のあとは行に数えない）。ファイルの表示が分ける改行（CRLF・CR・LF）のどれでも数える。
 */
internal fun lineCount(text: String): Int {
    if (text.isEmpty()) return 0
    val breaks = Regex("\r\n|\r|\n").findAll(text).count()
    return if (text.last() == '\r' || text.last() == '\n') breaks else breaks + 1
}

/** 行に分ける（最後の改行のあとの空の行は数えない。表示の行番号に使う）。 */
internal fun splitLines(text: String): List<String> {
    val all = text.split(Regex("\r\n|\r|\n"))
    return if (all.size > 1 && all.last().isEmpty()) all.dropLast(1) else all
}
