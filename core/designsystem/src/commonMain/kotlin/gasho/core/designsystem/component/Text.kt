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

/** どこでも折り返せるように、字の間に幅の無い空白を入れる（CSS の `break-all`。パスや打ったままの入力）。 */
fun breakAnywhere(text: String): String = buildString(text.length * 2) {
    for (c in text) {
        append(c)
        if (c != '\n') append('\u200B')
    }
}
