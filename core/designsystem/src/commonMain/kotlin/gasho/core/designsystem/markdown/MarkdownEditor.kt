// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.markdown

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.intellij.markdown.IElementType
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.parser.MarkdownParser
import org.intellij.markdown.MarkdownElementTypes as E
import org.intellij.markdown.MarkdownTokenTypes as T
import org.intellij.markdown.flavours.gfm.GFMElementTypes as GE
import org.intellij.markdown.flavours.gfm.GFMTokenTypes as GT

// 入力欄に書いている Markdown の形（Web の `lib/markdown-editor.ts` の写し、Gasho.Web de26cba）。送るのは書いたままの
// Markdown で、見え方だけを変える。Web は記号（`**`・"`"・"# "・"> "）を隠し、カーソルがある所だけ出す。アプリは記号を消さずに
// 薄い色で出し、中身に太字・見出しなどの形を付ける（docs/screens.md の回 6）。表・画像・HTML は書いたままにする。

private val parser by lazy { MarkdownParser(GFMFlavourDescriptor()) }

/** 書いている文字のある範囲の見え方。[from] から [to] の手前まで。 */
sealed interface EditorLook {
    val from: Int
    val to: Int

    /** 記号（薄い色）。 */
    data class Mark(override val from: Int, override val to: Int) : EditorLook

    data class Strong(override val from: Int, override val to: Int) : EditorLook
    data class Emphasis(override val from: Int, override val to: Int) : EditorLook
    data class Strikethrough(override val from: Int, override val to: Int) : EditorLook

    /** `` `code` ``。記号も含む（背景は記号ごと塗る）。 */
    data class Code(override val from: Int, override val to: Int) : EditorLook
    data class Link(override val from: Int, override val to: Int) : EditorLook

    /** 見出しの行（[level] は 1〜6）。 */
    data class Heading(val level: Int, override val from: Int, override val to: Int) : EditorLook

    /** 引用の 1 行。 */
    data class Quote(override val from: Int, override val to: Int) : EditorLook

    /** コードのブロックの 1 行。[first]・[last]: ブロックの最初・最後の行（角を丸める）。 */
    data class CodeLine(override val from: Int, override val to: Int, val first: Boolean, val last: Boolean) : EditorLook
}

/** [text] の見え方（Web の `previewLooks` の、記号を隠さない形）。 */
fun editorLooks(text: String): List<EditorLook> {
    if (text.isEmpty()) return emptyList()
    val root = parser.buildMarkdownTreeFromString(text)
    val looks = mutableListOf<EditorLook>()
    val lines = Lines(text)
    fun mark(n: ASTNode) {
        // 記号の後ろの空白（"> "・"# "）は含めない。続く記号（"**" は "*" が 2 つ）は 1 つにまとめる。
        val end = n.startOffset + text.substring(n.startOffset, n.endOffset).trimEnd().length
        if (n.startOffset >= end) return
        val before = looks.lastOrNull()
        if (before is EditorLook.Mark && before.to == n.startOffset) looks[looks.lastIndex] = before.copy(to = end) else looks += EditorLook.Mark(n.startOffset, end)
    }
    fun marks(n: ASTNode, type: IElementType) = n.children.filter { it.type == type }.forEach(::mark)

    fun visit(n: ASTNode) {
        when (n.type) {
            E.STRONG -> {
                looks += EditorLook.Strong(n.startOffset, n.endOffset)
                marks(n, T.EMPH)
            }
            E.EMPH -> {
                looks += EditorLook.Emphasis(n.startOffset, n.endOffset)
                marks(n, T.EMPH)
            }
            GE.STRIKETHROUGH -> {
                looks += EditorLook.Strikethrough(n.startOffset, n.endOffset)
                marks(n, GT.TILDE)
            }
            E.CODE_SPAN -> {
                looks += EditorLook.Code(n.startOffset, n.endOffset)
                marks(n, T.BACKTICK)
                return
            }
            E.INLINE_LINK -> {
                // 「[text]」だけのものは、書いたまま。
                val label = n.children.firstOrNull { it.type == E.LINK_TEXT }
                val dest = n.children.firstOrNull { it.type == E.LINK_DESTINATION }
                if (label == null || dest == null) return
                val open = label.children.firstOrNull { it.type == T.LBRACKET }
                val close = label.children.lastOrNull { it.type == T.RBRACKET }
                if (open == null || close == null) return
                looks += EditorLook.Link(open.endOffset, close.startOffset)
                looks += EditorLook.Mark(open.startOffset, open.endOffset)
                looks += EditorLook.Mark(close.startOffset, n.endOffset)
                return
            }
            E.AUTOLINK -> {
                n.children.firstOrNull { it.type == T.AUTOLINK }?.let { looks += EditorLook.Link(it.startOffset, it.endOffset) }
                marks(n, T.LT)
                marks(n, T.GT)
                return
            }
            GT.GFM_AUTOLINK -> {
                looks += EditorLook.Link(n.startOffset, n.endOffset)
                return
            }
            E.IMAGE -> return
            E.BLOCK_QUOTE -> {
                for (line in lines.of(n.startOffset, n.endOffset)) looks += EditorLook.Quote(line.first, line.last + 1)
                marks(n, T.BLOCK_QUOTE)
            }
            E.LIST_ITEM -> {
                n.children.firstOrNull { it.type == T.LIST_BULLET || it.type == T.LIST_NUMBER }?.let(::mark)
            }
            E.CODE_FENCE, E.CODE_BLOCK -> {
                val all = lines.of(n.startOffset, n.endOffset)
                all.forEachIndexed { i, line -> looks += EditorLook.CodeLine(line.first, line.last + 1, i == 0, i == all.lastIndex) }
                if (n.type == E.CODE_FENCE) {
                    for (c in n.children) if (c.type == T.CODE_FENCE_START || c.type == T.CODE_FENCE_END || c.type == T.FENCE_LANG) mark(c)
                }
                return
            }
        }
        val heading = HEADINGS.indexOf(n.type)
        if (heading >= 0) {
            val line = lines.of(n.startOffset, n.startOffset).first()
            looks += EditorLook.Heading(heading + 1, line.first, line.last + 1)
            marks(n, T.ATX_HEADER)
            n.children.firstOrNull { it.type == T.ATX_CONTENT }?.let { content -> content.children.filter { it.type == T.ATX_HEADER }.forEach(::mark) }
        }
        for (c in n.children) visit(c)
    }
    visit(root)
    return looks
}

private val HEADINGS = listOf(E.ATX_1, E.ATX_2, E.ATX_3, E.ATX_4, E.ATX_5, E.ATX_6)

/** 行の始まりと終わり（改行の手前）。 */
private class Lines(private val text: String) {
    /** [from] から [to] の手前までに掛かる行。 */
    fun of(from: Int, to: Int): List<IntRange> {
        val out = mutableListOf<IntRange>()
        var start = if (from <= 0) 0 else text.lastIndexOf('\n', from - 1) + 1
        while (true) {
            val end = text.indexOf('\n', start).let { if (it < 0) text.length else it }
            out += start until end
            if (end + 1 >= to || end >= text.length) break
            start = end + 1
        }
        return out
    }
}

/** 入力欄の Markdown の色と字体。 */
class EditorLookStyle(
    val mark: Color,
    val muted: Color,
    val code: Color,
    val border: Color,
    val mono: FontFamily,
    val fontSize: TextUnit,
)

/** 書いている文字に、Markdown の形を付ける（文字は変えない）。[enabled] が false なら付けない（シェルのコマンド）。 */
class MarkdownEditorLooks(private val style: () -> EditorLookStyle, private val enabled: () -> Boolean) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        if (!enabled()) return
        val s = style()
        // 字の大きさは sp で書く（`em` は、前に文字がある所だけ 2 度効く）。
        val code = s.fontSize * 0.86f
        val text = asCharSequence().toString()
        for (look in editorLooks(text)) {
            if (look.from >= look.to && look !is EditorLook.CodeLine && look !is EditorLook.Quote) continue
            when (look) {
                is EditorLook.Mark -> addStyle(SpanStyle(color = s.mark), look.from, look.to)
                is EditorLook.Strong -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), look.from, look.to)
                is EditorLook.Emphasis -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), look.from, look.to)
                is EditorLook.Strikethrough -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = s.muted), look.from, look.to)
                is EditorLook.Code -> addStyle(SpanStyle(fontFamily = s.mono, fontSize = code), look.from, look.to)
                is EditorLook.Link -> addStyle(SpanStyle(textDecoration = TextDecoration.Underline), look.from, look.to)
                is EditorLook.Heading -> addStyle(
                    SpanStyle(fontSize = s.fontSize * (if (look.level == 1) 1.25f else if (look.level == 2) 1.125f else 1f), fontWeight = FontWeight.SemiBold),
                    look.from,
                    look.to,
                )
                is EditorLook.Quote -> {
                    if (look.from < look.to) addStyle(SpanStyle(color = s.muted), look.from, look.to)
                    addStyle(ParagraphStyle(textIndent = TextIndent(14.sp, 14.sp)), look.from, look.to)
                }
                is EditorLook.CodeLine -> {
                    if (look.from < look.to) addStyle(SpanStyle(fontFamily = s.mono, fontSize = code), look.from, look.to)
                    addStyle(ParagraphStyle(textIndent = TextIndent(12.sp, 12.sp)), look.from, look.to)
                }
            }
        }
    }
}

/**
 * 文字の後ろに描くもの: `` `code` `` とコードのブロックの背景（`bg-surface-raised`、角 6px・8px）と、引用の左の線
 * （`border-left: 2px solid var(--border)`）。[layout] は入力欄の文字の並び。
 */
fun DrawScope.drawEditorBackgrounds(layout: TextLayoutResult, text: String, style: EditorLookStyle, origin: Offset = Offset.Zero) {
    val looks = editorLooks(text)
    if (looks.isEmpty()) return
    val n = layout.layoutInput.text.length
    fun lineOf(i: Int) = layout.getLineForOffset(i.coerceIn(0, n))
    val codeHeight = style.fontSize.toPx() * 0.86f * 1.25f + 4.dp.toPx()
    for (look in looks) {
        when (look) {
            is EditorLook.Code -> {
                if (look.to > n) continue
                val first = lineOf(look.from)
                val last = lineOf((look.to - 1).coerceAtLeast(look.from))
                for (line in first..last) {
                    val from = if (line == first) look.from else layout.getLineStart(line)
                    val to = if (line == last) look.to else layout.getLineEnd(line, visibleEnd = true)
                    if (from >= to) continue
                    val left = layout.getHorizontalPosition(from, usePrimaryDirection = true)
                    val right = layout.getHorizontalPosition(to, usePrimaryDirection = true)
                    val mid = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2
                    drawRoundRect(
                        style.code,
                        topLeft = origin + Offset(left - 2.dp.toPx(), mid - codeHeight / 2),
                        size = Size(right - left + 4.dp.toPx(), codeHeight),
                        cornerRadius = CornerRadius(6.dp.toPx()),
                    )
                }
            }
            is EditorLook.CodeLine -> {
                if (look.from > n) continue
                val top = layout.getLineTop(lineOf(look.from)) - if (look.first) 4.dp.toPx() / 2 else 0f
                val bottom = layout.getLineBottom(lineOf(look.to)) + if (look.last) 4.dp.toPx() / 2 else 0f
                val r = 8.dp.toPx()
                val topLeft = origin + Offset(0f, top)
                val size = Size(layout.size.width.toFloat(), bottom - top)
                drawRoundRect(style.code, topLeft, size, CornerRadius(if (look.first || look.last) r else 0f))
                // 角を丸めるのはブロックの端だけ: 途中の端は、隣の行と四角くつなぐ。
                if (look.first && !look.last) drawRect(style.code, topLeft + Offset(0f, size.height / 2), Size(size.width, size.height / 2))
                if (look.last && !look.first) drawRect(style.code, topLeft, Size(size.width, size.height / 2))
            }
            is EditorLook.Quote -> {
                if (look.from > n) continue
                val top = layout.getLineTop(lineOf(look.from))
                val bottom = layout.getLineBottom(lineOf(look.to))
                drawRect(style.border, origin + Offset(0f, top), Size(2.dp.toPx(), bottom - top))
            }
            else -> Unit
        }
    }
}
