// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import gasho.core.designsystem.GashoTheme

/** Gasho のロゴ（Web の `LOGO`）。 */
const val LOGO = "🙏"

/**
 * ロゴの 🙏 を、端末の絵文字の字体で [size] の大きさに描く（Web の `font-emoji`、`leading-none`）。
 * 読み上げでは飛ばす（Web の `aria-hidden`。横の「Gasho」を読む）。
 */
@Composable
fun LogoGlyph(size: TextUnit, modifier: Modifier = Modifier) {
    Text(
        LOGO,
        style = TextStyle(fontSize = size, lineHeight = size),
        color = GashoTheme.colors.foreground,
        modifier = modifier.clearAndSetSemantics { },
    )
}
