// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.devices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.markdown.plainTextClip
import gasho.core.designsystem.medium
import kotlinx.coroutines.launch

/** 小さい塗りのボタン（`rounded-lg bg-primary px-3 py-1.5 text-xs font-medium`）。 */
@Composable
internal fun SmallPrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(text, onClick = onClick, enabled = enabled, height = 28.dp, paddingX = Space.s3, style = GashoTheme.type.xs.medium)
}

/** 一覧のカードのボタン（`rounded-md border px-2 py-1 text-xs`）。[border] と [color] は縁と文字の色。 */
@Composable
internal fun TableButton(text: String, border: Color, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .cssBorder(border, RoundedCornerShape(Radius.md))
            .tappable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Space.s2, vertical = Space.s1),
    ) {
        Text(text, style = GashoTheme.type.xs, color = color, maxLines = 1)
    }
}

/**
 * 押すとコピーするコマンド（Web の `CommandLine`: `flex w-full items-start gap-2 rounded-md border border-border px-2 py-1.5
 * font-mono text-[11px] text-foreground/80`）。地の色は [background]。行の高さは、周りの文字の行の高さの倍率（[lineHeight]）を
 * 継ぐ。Web は `break-all` でどの字の間でも改行するが、アプリは空白で改行し、欄より長い語だけを途中で改行する（docs/screens.md の回 12）。
 */
@Composable
internal fun CommandLine(command: String, background: Color, lineHeight: Float, modifier: Modifier = Modifier) {
    val colors = GashoTheme.colors
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(Radius.md)
    val style = TextStyle(fontFamily = GashoTheme.type.mono, fontSize = 11.sp, lineHeight = (11 * lineHeight).sp, lineHeightStyle = GashoTheme.type.xs.lineHeightStyle)
    Row(
        modifier
            .fillMaxWidth()
            .background(background, shape)
            .cssBorder(colors.border, shape)
            .tappable(role = Role.Button) { scope.launch { clipboard.setClipEntry(plainTextClip(command)) } }
            .padding(horizontal = Space.s2, vertical = Space.s1_5),
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalAlignment = Alignment.Top,
    ) {
        Text(command, Modifier.weight(1f), style = style, color = colors.foreground.copy(alpha = 0.8f))
        Icon(Lucide.Copy, contentDescription = null, modifier = Modifier.padding(top = Space.s0_5), size = 14.dp, tint = colors.foreground.copy(alpha = 0.8f))
    }
}
