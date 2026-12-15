// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.medium
import gasho.core.designsystem.semibold
import kotlin.math.max
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import kotlin.math.floor

/**
 * 会話の文字の大きさの割合（設定の画面で選んだ大きさ ÷ 14。Web の `--chat-scale`）。会話の中の文字だけを大きくし、絵と間隔は
 * 変えない。行の高さは文字の大きさの割合なので、文字と一緒に大きくなる。
 */
val LocalChatScale = staticCompositionLocalOf { 1f }

/**
 * フェンスのコードの描き方を差し替える（返答の `gasho-ui` のブロックを表で出すなど。4rtofl/Gasho.Epic#647）。null なら
 * [CodeBlock]。差し替える側は、自分で描かないものを [CodeBlock] で描く。
 */
val LocalCodeFence = staticCompositionLocalOf<(@Composable (language: String, code: String) -> Unit)?> { null }

/** [scale] 倍の大きさの文字（行の高さも同じ割合）。 */
fun TextStyle.scaled(scale: Float): TextStyle = if (scale == 1f) this else copy(
    fontSize = fontSize * scale,
    lineHeight = if (lineHeight.isSpecified) lineHeight * scale else lineHeight,
)

/**
 * Claude の発言の Markdown（Web の `MarkdownText`）。GFM（表・チェックの付く箇条書き・打ち消し・URL のリンク）を描き、
 * 1 つの改行も改行にする。HTML のタグは描かず、画像は読まずにリンクにする。リンクは [safeHref] を通す。
 */
@Composable
fun MarkdownText(text: String, modifier: Modifier = Modifier, color: Color = GashoTheme.colors.foreground) {
    val blocks = remember(text) { parseMarkdown(text, keepHtml = false) }
    MarkdownBlocks(blocks, modifier, color)
}

/** あなたの発言の Markdown（Web の `UserMarkdown`）。打った HTML のタグは、打ったままの文字で出す。 */
@Composable
fun UserMarkdown(text: String, modifier: Modifier = Modifier, color: Color = GashoTheme.colors.foreground) {
    val blocks = remember(text) { parseMarkdown(text, keepHtml = true) }
    MarkdownBlocks(blocks, modifier, color)
}

/** 読んだ Markdown を描く（`min-w-0 break-words text-sm leading-relaxed`。最初の塊の上と最後の塊の下は空けない）。 */
@Composable
fun MarkdownBlocks(blocks: List<MdBlock>, modifier: Modifier = Modifier, color: Color = GashoTheme.colors.foreground) {
    Blocks(blocks, Where.Body, color, modifier)
}

/** 塊が置かれる所。上下の空きが変わる。 */
private enum class Where {
    Body,

    /** 空行の無い箇条書きの項目（段落に `<p>` を付けない）。 */
    TightItem,

    /** 空行のある箇条書きの項目（`[&>p]:my-1`）。 */
    LooseItem,

    /** チェックの付く項目（`[&>p]:my-0`）。 */
    TaskItem,
}

/** 塊の上と下の空き（CSS の margin。隣の塊とは大きい方だけ空ける）。 */
private fun margins(b: MdBlock, where: Where): Pair<Dp, Dp> = when (b) {
    is MdBlock.Paragraph -> when (where) {
        Where.Body -> 8.dp to 8.dp
        Where.LooseItem -> 4.dp to 4.dp
        Where.TightItem, Where.TaskItem -> 0.dp to 0.dp
    }
    is MdBlock.Heading -> when (b.level) {
        1, 2 -> 20.dp to 8.dp
        3 -> 16.dp to 6.dp
        else -> 12.dp to 4.dp
    }
    // Web の `CodeBlock` は、自分の `my-4` と Markdown が渡す `my-3` を両方持ち、CSS であとに来る `my-4` が効く。
    is MdBlock.Code -> 16.dp to 16.dp
    is MdBlock.Quote -> 8.dp to 8.dp
    is MdBlock.Bullets -> if (where == Where.Body) 8.dp to 8.dp else 4.dp to 4.dp
    is MdBlock.Table -> 12.dp to 12.dp
    MdBlock.Rule -> 16.dp to 16.dp
}

@Composable
private fun Blocks(blocks: List<MdBlock>, where: Where, color: Color, modifier: Modifier = Modifier, checked: Boolean? = null) {
    Column(modifier) {
        var below = 0.dp
        blocks.forEachIndexed { i, b ->
            val (top, bottom) = margins(b, where)
            val gap = if (i == 0) 0.dp else max(below.value, top.value).dp
            if (gap > 0.dp) Spacer(Modifier.height(gap))
            Block(b, where, color, checked = if (i == 0) checked else null)
            below = bottom
        }
    }
}

@Composable
private fun Block(b: MdBlock, where: Where, color: Color, checked: Boolean?) {
    val type = GashoTheme.type
    val scale = LocalChatScale.current
    val body = type.sm.copy(lineHeight = type.sm.fontSize * 1.625f).scaled(scale)
    when (b) {
        is MdBlock.Paragraph -> InlineText(b.inlines, body, color, checked = checked)
        is MdBlock.Heading -> {
            val style = when (b.level) {
                1 -> type.lg.semibold
                2 -> type.base.semibold
                3, 4 -> type.sm.semibold
                else -> type.sm.medium
            }.scaled(scale)
            InlineText(b.inlines, style, if (b.level == 6) GashoTheme.colors.mutedForeground else color)
        }
        is MdBlock.Code -> {
            val fence = LocalCodeFence.current
            if (fence != null) fence(b.language, b.code) else CodeBlock(b.language, b.code)
        }
        is MdBlock.Quote -> {
            val border = GashoTheme.colors.border
            Blocks(
                b.blocks,
                Where.Body,
                GashoTheme.colors.mutedForeground,
                Modifier
                    .fillMaxWidth()
                    .drawBehind { drawRect(border, size = Size(2.dp.toPx(), size.height)) }
                    .padding(start = 14.dp),
            )
        }
        is MdBlock.Bullets -> Bullets(b, body, color)
        is MdBlock.Table -> MarkdownTable(b, color)
        MdBlock.Rule -> Box(Modifier.fillMaxWidth().height(1.dp).background(GashoTheme.colors.border))
    }
}

/** 箇条書き（`list-disc pl-5`・`list-decimal pl-5 marker:text-muted-foreground`、チェックの付くものは `pl-1`、項目のあいだは `space-y-1`）。 */
@Composable
private fun Bullets(b: MdBlock.Bullets, body: TextStyle, color: Color) {
    val where = when {
        b.tasks -> Where.TaskItem
        b.loose -> Where.LooseItem
        else -> Where.TightItem
    }
    // 点の左は、中身の左から「字の ascent の 2/3（切り捨て）+ 8px」左（Chrome の `ListMarker::InlineMarginsForOutside`）。
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val disc = remember(body, density) {
        val ascent = with(density) { measurer.measure("•", body.copy(lineHeight = TextUnit.Unspecified)).firstBaseline.toDp() }
        floor(ascent.value * 2 / 3).dp + 8.dp
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        b.items.forEachIndexed { i, item ->
            Row {
                if (b.tasks) {
                    Spacer(Modifier.width(4.dp))
                } else if (b.ordered) {
                    // 番号は中身の左の 20dp に、右に寄せて置く（`list-style-position: outside`）。
                    Box(Modifier.width(20.dp), contentAlignment = Alignment.TopEnd) {
                        BasicText("${b.start + i}. ", style = body.copy(color = GashoTheme.colors.mutedForeground), softWrap = false)
                    }
                } else {
                    Box(Modifier.width(20.dp)) {
                        BasicText("•", Modifier.offset(x = 20.dp - disc), style = body.copy(color = color), softWrap = false)
                    }
                }
                Blocks(item.blocks, where, color, Modifier.weight(1f), checked = item.checked)
            }
        }
    }
}

/** 文中のコード（`rounded-md bg-surface-raised px-1.5 py-0.5 font-mono text-[0.86em]`）の地を描く範囲の印。 */
private const val CODE = "code"

/** 下線を `neutral-500` で引くリンク（`underline decoration-neutral-500 underline-offset-2`）。 */
private const val LINK = "link"

/** 開けないリンクの点線の下線（`decoration-dotted`）。 */
private const val DOTTED = "dotted"

/** 文字の色の下線（画像の代わりのリンク）。 */
private const val PLAIN_LINK = "plain"

private const val CHECKBOX = "checkbox"

/** 文中のコードの左右の空き（`px-1.5`）。半角の幅の空白（U+2002、0.5em）を、コードの文字の大きさで置く。 */
private const val PAD = " "

/**
 * 段落の文字。文中のコードの地と、リンクの下線は、CSS と同じ色と位置に自分で描く（Compose の下線は文字の色にしか
 * ならない）。[checked] があれば、先頭にチェックの箱を置く（`mr-1.5`）。
 */
@Composable
fun InlineText(inlines: List<MdInline>, style: TextStyle, color: Color, modifier: Modifier = Modifier, checked: Boolean? = null) {
    val colors = GashoTheme.colors
    val mono = GashoTheme.type.mono
    val muted = colors.mutedForeground
    val uri = LocalUriHandler.current
    val text = remember(inlines, style, color, checked) {
        buildAnnotatedString {
            if (checked != null) appendInlineContent(CHECKBOX, if (checked) "[x]" else "[ ]")
            appendInlines(inlines, mono, style.fontSize * 0.86f, muted) { href -> runCatching { uri.openUri(href) } }
        }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val codeBg = colors.surfaceRaised
    val underline = GashoTheme.tailwind.neutral500
    val inline = remember(checked) {
        if (checked == null) emptyMap() else mapOf(CHECKBOX to checkboxContent(checked))
    }
    BasicText(
        text = text,
        modifier = modifier.drawBehind {
            val l = layout ?: return@drawBehind
            if (l.layoutInput.text != text) return@drawBehind
            drawDecorations(l, text, style.fontSize, codeBg, underline, color)
        },
        style = style.copy(color = color),
        onTextLayout = { layout = it },
        inlineContent = inline,
    )
}

private fun checkboxContent(checked: Boolean) = InlineTextContent(
    Placeholder(19.sp, 13.sp, PlaceholderVerticalAlign.Center),
) {
    val border = GashoTheme.tailwind.neutral500
    val fill = GashoTheme.tailwind.neutral600
    val mark = GashoTheme.tailwind.neutral200
    Box(
        Modifier
            .padding(end = 6.dp)
            .drawBehind {
                val r = CornerRadius(2.dp.toPx())
                if (checked) {
                    drawRoundRect(fill, cornerRadius = r)
                    val s = size.minDimension
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(s * 0.22f, s * 0.52f)
                        lineTo(s * 0.42f, s * 0.72f)
                        lineTo(s * 0.78f, s * 0.3f)
                    }
                    drawPath(path, mark, style = Stroke(1.6.dp.toPx()))
                } else {
                    drawRoundRect(border, cornerRadius = r, style = Stroke(1.dp.toPx()))
                }
            },
    )
}

/**
 * 段落の中の文字を、見た目の印と一緒に足す。[open] はリンクを押したとき。[codeSize] は文中のコードの字の大きさ
 * （`0.86em` を sp で渡す。`em` で書くと、前に文字がある所のコードだけ 2 度縮む）。
 */
private fun AnnotatedString.Builder.appendInlines(
    inlines: List<MdInline>,
    mono: androidx.compose.ui.text.font.FontFamily,
    codeSize: androidx.compose.ui.unit.TextUnit,
    muted: Color,
    open: (String) -> Unit,
) {
    for (i in inlines) when (i) {
        is MdInline.Text -> append(i.text)
        MdInline.Break -> append('\n')
        is MdInline.Code -> {
            pushStringAnnotation(CODE, "")
            withStyle(SpanStyle(fontFamily = mono, fontSize = codeSize)) { append(PAD + i.text + PAD) }
            pop()
        }
        is MdInline.Strong -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { appendInlines(i.children, mono, codeSize, muted, open) }
        is MdInline.Emph -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { appendInlines(i.children, mono, codeSize, muted, open) }
        is MdInline.Strike -> withStyle(SpanStyle(color = muted, textDecoration = TextDecoration.LineThrough)) { appendInlines(i.children, mono, codeSize, muted, open) }
        is MdInline.Link -> {
            val href = i.href
            if (href == null) {
                pushStringAnnotation(DOTTED, "")
                appendInlines(i.children, mono, codeSize, muted, open)
                pop()
            } else {
                pushStringAnnotation(LINK, href)
                withLink(LinkAnnotation.Clickable(href) { open(href) }) { appendInlines(i.children, mono, codeSize, muted, open) }
                pop()
            }
        }
        is MdInline.ImageLink -> {
            val href = i.href
            if (href == null) {
                append(i.label)
            } else {
                pushStringAnnotation(PLAIN_LINK, href)
                withLink(LinkAnnotation.Clickable(href) { open(href) }) { append(i.label) }
                pop()
            }
        }
    }
}

/** 文中のコードの地と、リンクの下線を描く。下線は文字の下から 2px（`underline-offset-2`）。 */
private fun DrawScope.drawDecorations(l: TextLayoutResult, text: AnnotatedString, fontSize: TextUnit, codeBg: Color, underline: Color, color: Color) {
    val px = 1.dp.toPx()
    for (a in text.getStringAnnotations(CODE, 0, text.length)) {
        val size = fontSize.toPx() * 0.86f
        forEachLineSegment(l, a.start, a.end) { left, right, line ->
            val baseline = l.getLineBaseline(line)
            // 等幅の字体の上端と下端（`font-mono` の ascent 0.93em・descent 0.24em）から `py-0.5` だけ広げる。
            val top = baseline - size * 0.93f - 2 * px
            val bottom = baseline + size * 0.24f + 2 * px
            drawRoundRect(codeBg, Offset(left, top), Size(right - left, bottom - top), CornerRadius(6 * px))
        }
    }
    fun lines(tag: String, lineColor: Color, dotted: Boolean) {
        for (a in text.getStringAnnotations(tag, 0, text.length)) {
            forEachLineSegment(l, a.start, a.end) { left, right, line ->
                val y = l.getLineBaseline(line) + 2 * px + px / 2
                drawLine(
                    lineColor,
                    Offset(left, y),
                    Offset(right, y),
                    strokeWidth = px,
                    pathEffect = if (dotted) PathEffect.dashPathEffect(floatArrayOf(px, px)) else null,
                )
            }
        }
    }
    lines(LINK, underline, dotted = false)
    lines(DOTTED, underline, dotted = true)
    lines(PLAIN_LINK, color, dotted = false)
}

/** [start] から [end] の文字が、各行で占める左右の位置。 */
private inline fun forEachLineSegment(l: TextLayoutResult, start: Int, end: Int, draw: (left: Float, right: Float, line: Int) -> Unit) {
    if (end <= start) return
    val first = l.getLineForOffset(start)
    val last = l.getLineForOffset(end - 1)
    for (line in first..last) {
        val s = max(start, l.getLineStart(line))
        val e = minOf(end, l.getLineEnd(line, visibleEnd = true))
        if (e <= s) continue
        val left = l.getHorizontalPosition(s, usePrimaryDirection = true)
        val right = if (e >= l.getLineEnd(line, visibleEnd = true)) l.getLineRight(line) else l.getHorizontalPosition(e, usePrimaryDirection = true)
        if (right > left) draw(left, right, line)
    }
}
