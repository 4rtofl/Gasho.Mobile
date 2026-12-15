// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import gasho.core.designsystem.GashoTheme

/** 文字。色を指定しなければ `foreground`、大きさを指定しなければ `text-base`。 */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = GashoTheme.type.base,
    color: Color = GashoTheme.colors.foreground,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = if (textAlign != null) style.copy(color = color, textAlign = textAlign) else style.copy(color = color),
        maxLines = maxLines,
        overflow = overflow,
    )
}

/** 一部だけ見た目を変えた文字（`<code>` を等幅にするなど）。色と大きさの決まりは、上の [Text] と同じ。 */
@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = GashoTheme.type.base,
    color: Color = GashoTheme.colors.foreground,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = if (textAlign != null) style.copy(color = color, textAlign = textAlign) else style.copy(color = color),
        maxLines = maxLines,
        overflow = overflow,
    )
}

/**
 * どこでも折り返せるように、英数字と記号の字の間に幅の無い空白を入れる（CSS の `break-all`。パスや打ったままの入力）。
 * 日本語の字（U+3000 から）の前後には入れない。`Text` はもともとそこで改行でき、入れると句読点の前でも改行して行の頭に「。」が来る。
 * Web の `break-words` には使わない。`Text` はそのままで、空白などで改行し、欄より長い語だけを途中で改行する（`break-words` と同じ）。
 * 選んでコピーできる文にも使わない（幅の無い空白もコピーされる）。
 */
fun breakAnywhere(text: String): String = buildString(text.length * 2) {
    for (i in text.indices) {
        val c = text[i]
        append(c)
        val next = text.getOrNull(i + 1) ?: continue
        if (!c.isWhitespace() && !next.isWhitespace() && c < '\u3000' && next < '\u3000') append('\u200B')
    }
}
