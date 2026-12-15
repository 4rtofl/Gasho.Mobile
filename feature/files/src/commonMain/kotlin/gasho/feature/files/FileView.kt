// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.files

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.svg.SvgDecoder
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.checkers
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.markdown.MarkdownText
import gasho.core.protocol.FileContent
import org.jetbrains.compose.resources.decodeToImageBitmap
import kotlin.io.encoding.Base64

/** これより行の多い文字は、行番号を付けずに出す（1 行ごとに部品を作ると遅い）。 */
private const val MAX_NUMBERED_LINES = 5000

/** 文字の欄の字（`font-mono text-[12.5px] leading-[1.6]`）。 */
@Composable
private fun codeStyle(): TextStyle = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono, fontSize = 12.5.sp, lineHeight = 1.6.em)

/** ファイルの中身（`FileView`）: 大きすぎる・画像・文字でない・Markdown・SVG・文字。 */
@Composable
internal fun FileView(file: FileContent, name: String, wrap: Boolean, source: Boolean, shows: FileShows?) {
    val text = file.text
    val image = file.image
    when {
        file.tooLarge == true -> MutedText("大きすぎるので表示しません（${formatBytes(file.size)}）。表示できるのは、テキストは 1MB、画像は 5MB までです。")
        image != null -> ImageBox { RasterImage(image.data, name) }
        text == null -> MutedText("テキストのファイルではない（バイナリか、UTF-8 以外の文字コードの）ので、表示しません。")
        shows == FileShows.Markdown && !source -> {
            val shape = RoundedCornerShape(Radius.xl)
            val body = text.removePrefix("﻿")
            Box(Modifier.fillMaxWidth().cssBorder(GashoTheme.colors.border, shape).padding(horizontal = Space.s4, vertical = Space.s3)) {
                if (body.isNotBlank()) MarkdownText(body) else MutedText("空のファイルです。")
            }
        }
        // 画像にした SVG は、スクリプトを動かさず、ほかのものを読まない。
        shows == FileShows.Svg && !source -> ImageBox { SvgImage(text, name) }
        else -> TextView(text, wrap)
    }
}

/** 画像の枠（`rounded-xl border border-border p-3`、透けた所が分かる市松模様）。 */
@Composable
private fun ImageBox(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(Radius.xl)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .checkers(GashoTheme.tailwind.white.copy(alpha = 13 / 255f))
            .cssBorder(GashoTheme.colors.border, shape)
            .padding(Space.s3),
        contentAlignment = Alignment.TopCenter,
    ) { content() }
}

/** base64 の画像を、その大きさ（1 px を 1dp）で、枠に入らなければ縮めて出す。 */
@Composable
private fun RasterImage(data: String, name: String) {
    val bitmap = remember(data) { runCatching { Base64.decode(data).decodeToImageBitmap() }.getOrNull() }
    if (bitmap == null) {
        // ブラウザーは、読めない画像の代わりに名前を出す。
        MutedText(name)
        return
    }
    ImageBoxContent(bitmap.width, bitmap.height) { modifier -> Image(bitmap, contentDescription = name, modifier = modifier, contentScale = ContentScale.Fit) }
}

@Composable
private fun SvgImage(text: String, name: String) {
    val context = LocalPlatformContext.current
    val request = remember(text) { ImageRequest.Builder(context).data(text.encodeToByteArray()).decoderFactory(SvgDecoder.Factory()).build() }
    AsyncImage(request, contentDescription = name, modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.Fit)
}

/** [ImageBox] の中の画像の大きさ（`mx-auto max-h-[70vh] max-w-full`）。 */
@Composable
private fun ImageBoxContent(widthPx: Int, heightPx: Int, image: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val screen = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
        val w = widthPx.dp
        val h = heightPx.dp
        val scale = minOf(1f, maxWidth / w, (screen * 0.7f) / h)
        image(Modifier.size(w * scale, h * scale))
    }
}

/** 行番号を付けた文字（`TextView`）。長い行は、折り返さないなら横にスクロールし、行番号は動かさない。 */
@Composable
private fun TextView(text: String, wrap: Boolean) {
    if (text.isEmpty()) {
        MutedText("空のファイルです。")
        return
    }
    val style = codeStyle()
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.xl)
    val lines = remember(text) { splitLines(text).map(::expandTabs) }
    val box = Modifier.fillMaxWidth().background(colors.surface, shape).cssBorder(colors.border, shape).clip(shape).padding(vertical = Space.s2)
    if (lines.size > MAX_NUMBERED_LINES) {
        val all = remember(lines) { lines.joinToString("\n") }
        Box(box.then(if (wrap) Modifier else Modifier.horizontalScroll(rememberScrollState())).padding(horizontal = Space.s3)) {
            Text(all, style = style)
        }
        return
    }
    // 行番号の欄は、桁の数の字の幅と左右の余白（`calc(<桁>ch + 1.5rem)`、`pl-3 pr-3 text-right text-muted-foreground/50`）。
    val measurer = rememberTextMeasurer()
    val digit = with(LocalDensity.current) { measurer.measure("0", style).size.width.toDp() }
    val gutter = digit * lines.size.toString().length + 24.dp
    val numberColor = colors.mutedForeground.copy(alpha = 0.5f)

    @Composable
    fun number(i: Int) = Text((i + 1).toString(), Modifier.width(gutter).padding(horizontal = Space.s3), style = style, color = numberColor, textAlign = TextAlign.End)
    if (wrap) {
        Column(box) {
            lines.forEachIndexed { i, line ->
                Row {
                    number(i)
                    Text(line, Modifier.weight(1f).padding(end = Space.s4), style = style)
                }
            }
        }
    } else {
        Row(box) {
            Column { lines.indices.forEach { number(it) } }
            Column(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                lines.forEach { Text(it, Modifier.padding(end = Space.s4), style = style, maxLines = 1) }
            }
        }
    }
}

/** タブを、4 字ごとの位置まで空白にする（`[tab-size:4]`）。 */
private fun expandTabs(line: String): String {
    if ('\t' !in line) return line
    return buildString {
        for (c in line) {
            if (c == '\t') repeat(4 - length % 4) { append(' ') } else append(c)
        }
    }
}

/**
 * エディターの入力欄（`Editor`）。文字に合わせて高くなり、パネルがスクロールする（欄の中ではスクロールしない）。折り返さない
 * ときは、欄の中を横にスクロールする。スマホでは 16px（iOS が欄を拡大しない大きさ）。
 */
@Composable
internal fun Editor(initial: String, wrap: Boolean, onChange: (String) -> Unit) {
    val state = rememberTextFieldState(initial)
    val changed by rememberUpdatedState(onChange)
    LaunchedEffect(state) { snapshotFlow { state.text.toString() }.collect { changed(it) } }
    val colors = GashoTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(Radius.xl)
    val style = GashoTheme.type.base.copy(fontFamily = GashoTheme.type.mono, lineHeight = 1.6.em, color = colors.foreground)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .background(colors.surface, shape)
            .cssBorder(if (focused) colors.borderHover else colors.border, shape)
            .clip(shape),
    ) {
        val inner = maxWidth
        Box(if (wrap) Modifier else Modifier.horizontalScroll(rememberScrollState())) {
            BasicTextField(
                state = state,
                modifier = Modifier
                    .then(if (wrap) Modifier.fillMaxWidth() else Modifier.widthIn(min = inner))
                    .semantics { contentDescription = "ファイルの内容" },
                textStyle = style,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                lineLimits = TextFieldLineLimits.MultiLine(),
                interactionSource = interaction,
                cursorBrush = SolidColor(colors.foreground),
                decorator = { field -> Box(Modifier.padding(horizontal = Space.s3, vertical = Space.s2)) { field() } },
            )
        }
    }
}
