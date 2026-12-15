// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.markdown

import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes as E
import org.intellij.markdown.MarkdownTokenTypes as T
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes as GE
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes as GT
import org.intellij.markdown.parser.MarkdownParser

// Markdown を、Web の react-markdown（remark-gfm と remark-breaks）が描くのと同じ形にする。JetBrains markdown の GFM は、
// remark-gfm に無いもの（`$数式$`・`==ハイライト==`・`> [!NOTE]`）も読むので、それは書いたままの文字に戻す。

private val parser by lazy { MarkdownParser(GFMFlavourDescriptor()) }

/**
 * [text] を読む。[keepHtml] が false なら、HTML のタグを捨てる（Claude の発言。Web の `skipHtml`）。true なら、打ったままの
 * 文字にする（あなたの発言。Web の `UserMarkdown`）。
 */
fun parseMarkdown(text: String, keepHtml: Boolean = false): List<MdBlock> {
    val src = text.replace("\r\n", "\n")
    val root = parser.buildMarkdownTreeFromString(src)
    val reader = Reader(src, keepHtml)
    reader.collectDefinitions(root)
    return reader.blocks(root.children)
}

private class Reader(val src: String, val keepHtml: Boolean) {
    val definitions = mutableMapOf<String, String>()

    fun text(n: ASTNode): String = src.substring(n.startOffset, n.endOffset)

    fun collectDefinitions(n: ASTNode) {
        if (n.type == E.LINK_DEFINITION) {
            val label = n.children.firstOrNull { it.type == E.LINK_LABEL }?.let { labelKey(text(it)) }
            val dest = n.children.firstOrNull { it.type == E.LINK_DESTINATION }?.let { destination(text(it)) }
            if (label != null && dest != null && label !in definitions) definitions[label] = dest
            return
        }
        n.children.forEach(::collectDefinitions)
    }

    // ---- 塊 ----

    fun blocks(nodes: List<ASTNode>): List<MdBlock> = nodes.mapNotNull(::block)

    fun block(n: ASTNode): MdBlock? = when (n.type) {
        E.PARAGRAPH -> paragraph(n.children)
        E.ATX_1, E.ATX_2, E.ATX_3, E.ATX_4, E.ATX_5, E.ATX_6 -> MdBlock.Heading(
            level = ATX_LEVELS.getValue(n.type),
            inlines = trimInlines(inlines(n.children.firstOrNull { it.type == T.ATX_CONTENT }?.children.orEmpty())),
        )
        E.SETEXT_1, E.SETEXT_2 -> MdBlock.Heading(
            level = if (n.type == E.SETEXT_1) 1 else 2,
            inlines = trimInlines(inlines(n.children.firstOrNull { it.type == T.SETEXT_CONTENT }?.children.orEmpty())),
        )
        E.CODE_FENCE -> fence(n)
        E.CODE_BLOCK -> MdBlock.Code("text", indentedCode(n))
        E.BLOCK_QUOTE -> MdBlock.Quote(blocks(n.children))
        GE.ALERT -> alert(n)
        E.UNORDERED_LIST, E.ORDERED_LIST -> list(n)
        GE.TABLE -> table(n)
        T.HORIZONTAL_RULE -> MdBlock.Rule
        E.HTML_BLOCK -> if (keepHtml) MdBlock.Paragraph(listOf(MdInline.Text(text(n).trimEnd()))) else null
        GE.BLOCK_MATH -> MdBlock.Paragraph(listOf(MdInline.Text(text(n).trim())))
        else -> null
    }

    fun paragraph(children: List<ASTNode>): MdBlock.Paragraph? {
        val inlines = trimInlines(inlines(children))
        return if (inlines.isEmpty()) null else MdBlock.Paragraph(inlines)
    }

    fun fence(n: ASTNode): MdBlock.Code {
        val info = n.children.firstOrNull { it.type == T.FENCE_LANG }?.let { text(it).trim() }.orEmpty()
        val language = LANGUAGE.find(info.substringBefore(' '))?.value?.takeIf { info.isNotEmpty() } ?: "text"
        val kids = n.children
        val first = kids.indexOfFirst { it.type == T.EOL }
        val endAt = kids.indexOfLast { it.type == T.CODE_FENCE_END }.let { if (it < 0) kids.size else it }
        if (first < 0 || first + 1 >= endAt) return MdBlock.Code(language, "")
        // 終わりの印の前の改行は、コードに入れない。
        val last = if (endAt < kids.size && kids[endAt - 1].type == T.EOL) endAt - 1 else endAt
        val code = kids.subList(first + 1, last.coerceAtLeast(first + 1)).joinToString("") { text(it) }
        return MdBlock.Code(language, code)
    }

    fun indentedCode(n: ASTNode): String =
        text(n).trimEnd('\n').lines().joinToString("\n") { line -> line.removePrefix(line.takeWhile { it == ' ' }.take(4)) }

    fun alert(n: ASTNode): MdBlock.Quote {
        // remark は `> [!NOTE]` を、引用の中の段落の 1 行目の文字として描く。
        val title = n.children.firstOrNull { it.type == GT.ALERT_TITLE }?.let { text(it) }.orEmpty()
        val inner = blocks(n.children)
        val head = inner.firstOrNull()
        val merged = if (head is MdBlock.Paragraph) {
            listOf(MdBlock.Paragraph(listOf(MdInline.Text(title), MdInline.Break) + head.inlines)) + inner.drop(1)
        } else {
            listOf(MdBlock.Paragraph(listOf(MdInline.Text(title)))) + inner
        }
        return MdBlock.Quote(merged)
    }

    fun list(n: ASTNode): MdBlock.Bullets {
        val items = n.children.filter { it.type == E.LIST_ITEM }
        val ordered = n.type == E.ORDERED_LIST
        val start = if (ordered) {
            items.firstOrNull()?.children?.firstOrNull { it.type == T.LIST_NUMBER }?.let { text(it).takeWhile(Char::isDigit).toIntOrNull() } ?: 1
        } else {
            1
        }
        val parsed = items.map { item ->
            val box = item.children.firstOrNull { it.type == GT.CHECK_BOX }
            MdItem(checked = box?.let { text(it).contains('x', ignoreCase = true) }, blocks = blocks(item.children))
        }
        return MdBlock.Bullets(ordered, start, tasks = parsed.any { it.checked != null }, loose = loose(items), items = parsed)
    }

    /** 項目のあいだ、または 1 つの項目の塊のあいだに空行があるか（CommonMark の loose な箇条書き）。 */
    fun loose(items: List<ASTNode>): Boolean {
        fun blankBetween(a: ASTNode, b: ASTNode): Boolean = BLANK_LINE.containsMatchIn(src.substring(a.endOffset, b.startOffset))
        for (i in 0 until items.size - 1) {
            val last = items[i].children.lastOrNull { it.type != T.EOL && it.type != T.WHITE_SPACE } ?: items[i]
            if (blankBetween(last, items[i + 1])) return true
        }
        return items.any { item ->
            val parts = item.children.filter { it.type in BLOCK_TYPES }
            parts.zipWithNext().any { (a, b) -> blankBetween(a, b) }
        }
    }

    fun table(n: ASTNode): MdBlock.Table {
        val separator = n.children.firstOrNull { it.type == GT.TABLE_SEPARATOR && text(it).contains('-') }
        val aligns = separator?.let { s ->
            text(s).trim().removePrefix("|").removeSuffix("|").split('|').map { cell ->
                val c = cell.trim()
                when {
                    c.startsWith(':') && c.endsWith(':') -> MdAlign.Center
                    c.endsWith(':') -> MdAlign.Right
                    c.startsWith(':') -> MdAlign.Left
                    else -> MdAlign.None
                }
            }
        }.orEmpty()
        fun cells(row: ASTNode): List<List<MdInline>> = row.children.filter { it.type == GT.CELL }.map { trimInlines(inlines(it.children)) }
        val header = n.children.firstOrNull { it.type == GE.HEADER }?.let(::cells).orEmpty()
        val width = header.size
        // GFM: 見出しより多いセルは捨て、少なければ空のセルで埋める。
        val rows = n.children.filter { it.type == GE.ROW }.map { row ->
            val c = cells(row)
            List(width) { c.getOrElse(it) { emptyList() } }
        }
        return MdBlock.Table(List(width) { aligns.getOrElse(it) { MdAlign.None } }, header, rows)
    }

    // ---- 段落の中 ----

    fun inlines(nodes: List<ASTNode>): List<MdInline> {
        val out = mutableListOf<MdInline>()
        var i = 0
        while (i < nodes.size) {
            val n = nodes[i]
            when (n.type) {
                T.EOL -> out += MdInline.Break
                T.HARD_LINE_BREAK -> {
                    out += MdInline.Break
                    // 強い改行のあとの改行は、同じ改行。
                    if (nodes.getOrNull(i + 1)?.type == T.EOL) i++
                }
                T.TEXT -> out += MdInline.Text(decode(text(n)))
                T.BLOCK_QUOTE -> Unit
                T.HTML_TAG -> if (keepHtml) out += MdInline.Text(text(n))
                E.EMPH -> out += MdInline.Emph(inlines(n.children.drop(1).dropLast(1)))
                E.STRONG -> out += MdInline.Strong(inlines(n.children.drop(2).dropLast(2)))
                GE.STRIKETHROUGH -> {
                    val tildes = n.children.takeWhile { it.type == GT.TILDE }.size
                    out += MdInline.Strike(inlines(n.children.drop(tildes).dropLast(tildes)))
                }
                E.CODE_SPAN -> out += MdInline.Code(codeSpan(n))
                E.INLINE_LINK -> out += inlineLink(n)
                E.FULL_REFERENCE_LINK, E.SHORT_REFERENCE_LINK -> out += referenceLink(n)
                E.AUTOLINK -> {
                    val url = n.children.firstOrNull { it.type == T.AUTOLINK || it.type == T.EMAIL_AUTOLINK }
                    if (url == null) {
                        out += MdInline.Text(text(n))
                    } else {
                        val raw = text(url)
                        val href = if (url.type == T.EMAIL_AUTOLINK) "mailto:$raw" else raw
                        out += MdInline.Link(safeHref(href), listOf(MdInline.Text(raw)))
                    }
                }
                GT.GFM_AUTOLINK, T.EMAIL_AUTOLINK -> {
                    val raw = text(n)
                    val href = when {
                        n.type == T.EMAIL_AUTOLINK || (raw.contains('@') && !raw.contains("://")) -> "mailto:$raw"
                        raw.startsWith("www.", ignoreCase = true) -> "http://$raw"
                        else -> raw
                    }
                    out += MdInline.Link(safeHref(href), listOf(MdInline.Text(raw)))
                }
                E.IMAGE -> out += image(n)
                else -> if (n.children.isEmpty()) out += MdInline.Text(decode(text(n))) else out += MdInline.Text(text(n))
            }
            i++
        }
        return tidy(out)
    }

    fun codeSpan(n: ASTNode): String {
        val inner = src.substring(n.children.first().endOffset, n.children.last().startOffset).replace('\n', ' ')
        // CommonMark: 両端に空白があり、空白だけでなければ、1 つずつ取る。
        return if (inner.length >= 2 && inner.first() == ' ' && inner.last() == ' ' && inner.isNotBlank()) inner.substring(1, inner.length - 1) else inner
    }

    fun linkText(n: ASTNode?): List<MdInline> = n?.children?.let { inlines(it.drop(1).dropLast(1)) }.orEmpty()

    fun inlineLink(n: ASTNode): MdInline {
        val dest = n.children.firstOrNull { it.type == E.LINK_DESTINATION }?.let { destination(text(it)) }.orEmpty()
        return MdInline.Link(safeHref(dest), linkText(n.children.firstOrNull { it.type == E.LINK_TEXT }))
    }

    fun referenceLink(n: ASTNode): List<MdInline> {
        val label = n.children.firstOrNull { it.type == E.LINK_LABEL }
        val textNode = n.children.firstOrNull { it.type == E.LINK_TEXT } ?: label
        val href = label?.let { definitions[labelKey(text(it))] } ?: return listOf(MdInline.Text(text(n)))
        return listOf(MdInline.Link(safeHref(href), linkText(textNode)))
    }

    fun image(n: ASTNode): MdInline {
        val link = n.children.firstOrNull { it.type == E.INLINE_LINK || it.type == E.FULL_REFERENCE_LINK || it.type == E.SHORT_REFERENCE_LINK }
            ?: return MdInline.Text(text(n))
        val textNode = link.children.firstOrNull { it.type == E.LINK_TEXT } ?: link.children.firstOrNull { it.type == E.LINK_LABEL }
        val alt = plainText(linkText(textNode))
        val raw = when (link.type) {
            E.INLINE_LINK -> link.children.firstOrNull { it.type == E.LINK_DESTINATION }?.let { destination(text(it)) }
            else -> link.children.firstOrNull { it.type == E.LINK_LABEL }?.let { definitions[labelKey(text(it))] }
        }
        val safe = safeHref(raw)
        return MdInline.ImageLink(safe, "画像：${alt.ifEmpty { safe.orEmpty() }}")
    }

    /** `<…>` で囲んだ行き先は囲みを取り、エスケープと文字参照を戻す。 */
    fun destination(raw: String): String {
        val t = raw.trim()
        val inner = if (t.startsWith('<') && t.endsWith('>')) t.substring(1, t.length - 1) else t
        return decode(inner)
    }
}

private val ATX_LEVELS: Map<IElementType, Int> = mapOf(E.ATX_1 to 1, E.ATX_2 to 2, E.ATX_3 to 3, E.ATX_4 to 4, E.ATX_5 to 5, E.ATX_6 to 6)

/** 箇条書きの項目の中の塊。 */
private val BLOCK_TYPES: Set<IElementType> = setOf(
    E.PARAGRAPH, E.CODE_FENCE, E.CODE_BLOCK, E.BLOCK_QUOTE, E.UNORDERED_LIST, E.ORDERED_LIST, E.HTML_BLOCK,
    E.ATX_1, E.ATX_2, E.ATX_3, E.ATX_4, E.ATX_5, E.ATX_6, E.SETEXT_1, E.SETEXT_2, GE.TABLE, GE.ALERT, T.HORIZONTAL_RULE,
)

private val BLANK_LINE = Regex("\n[ \t>]*\n")

/** Web の `Pre` が `language-…` から取る言語の名前。 */
private val LANGUAGE = Regex("^[\\w+#.-]+")

/** リンクの見出しの比べ方（大文字と小文字を区別せず、空白をまとめる）。 */
private fun labelKey(label: String): String = label.trim().removePrefix("[").removeSuffix("]").trim().replace(Regex("\\s+"), " ").lowercase()

/**
 * 文字の並びを整える: 続く文字をまとめ、改行の前の空白と後ろの空白を取る（CommonMark は行の端の空白を出さない）。
 */
private fun tidy(list: List<MdInline>): List<MdInline> {
    val out = mutableListOf<MdInline>()
    for (x in list) {
        val prev = out.lastOrNull()
        when {
            x is MdInline.Text && x.text.isEmpty() -> Unit
            x is MdInline.Text && prev is MdInline.Text -> out[out.lastIndex] = MdInline.Text(prev.text + x.text)
            x is MdInline.Text && prev == MdInline.Break -> {
                val t = x.text.trimStart(' ', '\t')
                if (t.isNotEmpty()) out += MdInline.Text(t)
            }
            x == MdInline.Break && prev is MdInline.Text -> {
                val t = prev.text.trimEnd(' ', '\t')
                if (t.isEmpty()) out.removeAt(out.lastIndex) else out[out.lastIndex] = MdInline.Text(t)
                out += x
            }
            else -> out += x
        }
    }
    return out
}

/** 段落の両端の空白と改行を取る。 */
private fun trimInlines(list: List<MdInline>): List<MdInline> {
    val out = list.toMutableList()
    while (out.firstOrNull() == MdInline.Break) out.removeAt(0)
    while (out.lastOrNull() == MdInline.Break) out.removeAt(out.lastIndex)
    (out.firstOrNull() as? MdInline.Text)?.let { t ->
        val s = t.text.trimStart(' ', '\t')
        if (s.isEmpty()) out.removeAt(0) else out[0] = MdInline.Text(s)
    }
    (out.lastOrNull() as? MdInline.Text)?.let { t ->
        val s = t.text.trimEnd(' ', '\t')
        if (s.isEmpty()) out.removeAt(out.lastIndex) else out[out.lastIndex] = MdInline.Text(s)
    }
    return out
}

private const val ESCAPABLE = "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~"

private val ENTITY = Regex("&(?:#([0-9]{1,7})|#[xX]([0-9a-fA-F]{1,6})|([a-zA-Z][a-zA-Z0-9]{1,31}));")

/** よく使う名前の文字参照（それ以外の名前は書いたままにする）。 */
private val NAMED_ENTITIES = mapOf(
    "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ", "copy" to "©", "reg" to "®",
    "trade" to "™", "hellip" to "…", "mdash" to "—", "ndash" to "–", "laquo" to "«", "raquo" to "»", "times" to "×",
    "middot" to "·", "rarr" to "→", "larr" to "←", "uarr" to "↑", "darr" to "↓", "yen" to "¥", "deg" to "°",
)

/** バックスラッシュのエスケープと文字参照を戻す。 */
internal fun decode(text: String): String {
    if ('\\' !in text && '&' !in text) return text
    val sb = StringBuilder(text.length)
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c == '\\' && i + 1 < text.length && text[i + 1] in ESCAPABLE) {
            sb.append(text[i + 1])
            i += 2
            continue
        }
        if (c == '&') {
            val m = ENTITY.matchAt(text, i)
            if (m != null) {
                val (dec, hex, name) = m.destructured
                val decoded = when {
                    dec.isNotEmpty() -> codePoint(dec.toInt())
                    hex.isNotEmpty() -> codePoint(hex.toInt(16))
                    else -> NAMED_ENTITIES[name]
                }
                if (decoded != null) {
                    sb.append(decoded)
                    i += m.value.length
                    continue
                }
            }
        }
        sb.append(c)
        i++
    }
    return sb.toString()
}

/** 文字の番号の文字。0 と範囲の外は U+FFFD（CommonMark）。 */
private fun codePoint(cp: Int): String {
    if (cp == 0 || cp > 0x10FFFF || cp in 0xD800..0xDFFF) return "�"
    if (cp < 0x10000) return cp.toChar().toString()
    val v = cp - 0x10000
    return charArrayOf((0xD800 + (v shr 10)).toChar(), (0xDC00 + (v and 0x3FF)).toChar()).concatToString()
}
