// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.resources.Res
import gasho.core.designsystem.resources.gen_interface_jp_medium
import gasho.core.designsystem.resources.gen_interface_jp_regular
import gasho.core.designsystem.resources.gen_interface_jp_semibold
import org.jetbrains.compose.resources.Font

/**
 * 文字の大きさと行の高さ。Tailwind の段（`text-xs` 12/16 … `text-2xl` 24/32）を写す。
 * 太さは Web が使う 400・500・600 だけ（[medium]・[semibold]）。Markdown の太字も 600 で出す。
 */
@Immutable
class GashoTypography(val sans: FontFamily) {
    val xs = style(12.sp, 16.sp)
    val sm = style(14.sp, 20.sp)
    val base = style(16.sp, 24.sp)
    val lg = style(18.sp, 28.sp)
    val xl = style(20.sp, 28.sp)
    val xxl = style(24.sp, 32.sp)

    /** 等幅（`font-mono`）。Web は端末の等幅の字体を先に使う。 */
    val mono = FontFamily.Monospace

    private fun style(size: TextUnit, lineHeight: TextUnit) = TextStyle(
        fontFamily = sans,
        fontWeight = FontWeight.Normal,
        fontSize = size,
        lineHeight = lineHeight,
        // CSS と同じく、行の高さの余りを文字の上下に同じだけ付ける。
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
}

val TextStyle.medium: TextStyle get() = copy(fontWeight = FontWeight.Medium)
val TextStyle.semibold: TextStyle get() = copy(fontWeight = FontWeight.SemiBold)

/** 行の高さを文字の大きさの 1.625 倍にする（`leading-relaxed`）。 */
val TextStyle.relaxed: TextStyle get() = copy(lineHeight = fontSize * 1.625f)

/** 数字の幅をそろえる（`tabular-nums`）。 */
val TextStyle.tabularNums: TextStyle get() = copy(fontFeatureSettings = "tnum")

/** 字の間を詰める（`tracking-tight`、-0.025em）。 */
val TextStyle.tight: TextStyle get() = copy(letterSpacing = (-0.025).em)

/** Gen Interface JP（`--font-sans` の最初の字体）。 */
@Composable
fun genInterfaceJp(): FontFamily = FontFamily(
    Font(Res.font.gen_interface_jp_regular, FontWeight.Normal),
    Font(Res.font.gen_interface_jp_medium, FontWeight.Medium),
    Font(Res.font.gen_interface_jp_semibold, FontWeight.SemiBold),
)

internal val LocalGashoTypography = staticCompositionLocalOf { GashoTypography(FontFamily.Default) }
