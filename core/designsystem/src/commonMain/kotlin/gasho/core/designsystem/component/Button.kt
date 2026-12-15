// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Size
import gasho.core.designsystem.Space
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.medium

/** ボタンの見た目（Web の `components/dialog-styles.ts` の `BUTTON_PRIMARY`・`BUTTON_SECONDARY`・`BUTTON_DANGER`）。 */
enum class ButtonKind {
    /** `bg-primary text-primary-foreground`。 */
    Primary,

    /** `border border-border text-foreground`。 */
    Secondary,

    /** `bg-red-600 text-white`。消すなど、元に戻せない操作。 */
    Danger,
}

/**
 * 文字のボタン（`h-9 rounded-lg px-3.5 text-sm font-medium`）。押せないときは半分の濃さにする（`disabled:opacity-50`）。
 * 幅を決めなければ、文字の幅に合わせる。小さいボタン（`h-8 px-3`）は [height] と [paddingX] で変える。[leading] は文字の
 * 前に 6dp 空けて描く（16dp の絵か回る輪。色は [LocalButtonContent] で文字と同じにする）。[style] は文字の大きさと太さ
 * （`text-xs` のボタンなど。色は [kind] で決まる）。[disabledAlpha] は押せないときの濃さ（`disabled:opacity-60` なら 0.6）。
 */
@Composable
fun Button(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    enabled: Boolean = true,
    height: Dp = Size.button,
    paddingX: Dp = Space.s3_5,
    leading: (@Composable () -> Unit)? = null,
    style: TextStyle = GashoTheme.type.sm.medium,
    disabledAlpha: Float = 0.5f,
) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    val look = when (kind) {
        ButtonKind.Primary -> Modifier.background(colors.primary, shape)
        ButtonKind.Secondary -> Modifier.cssBorder(colors.border, shape)
        ButtonKind.Danger -> Modifier.background(GashoTheme.tailwind.red600, shape)
    }
    val content = when (kind) {
        ButtonKind.Primary -> colors.primaryForeground
        ButtonKind.Secondary -> colors.foreground
        ButtonKind.Danger -> GashoTheme.tailwind.white
    }
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else disabledAlpha)
            .heightIn(min = height)
            .then(look)
            .tappable(enabled = enabled, onClick = onClick)
            .padding(horizontal = paddingX),
        horizontalArrangement = Arrangement.spacedBy(Space.s1_5, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) CompositionLocalProvider(LocalButtonContent provides content) { leading() }
        Text(
            text = text,
            style = style,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** [Button] の文字の色。[Button] の `leading` の中で、絵や回る輪をこの色で描く。 */
val LocalButtonContent = staticCompositionLocalOf { Color.Unspecified }

/**
 * 小さい縁取りのボタン（Web の `SMALL_BUTTON`: `inline-flex items-center gap-1.5 rounded-lg border border-border px-2.5 py-1.5
 * text-xs disabled:opacity-50`。絵は `size-3.5`）。[spinning] なら絵を回す（`animate-spin`）。`py-1` のものは [height] を 26dp にする。
 */
@Composable
fun SmallButton(text: String, icon: ImageVector, enabled: Boolean = true, spinning: Boolean = false, height: Dp = 30.dp, onClick: () -> Unit) {
    Button(
        text,
        onClick = onClick,
        kind = ButtonKind.Secondary,
        enabled = enabled,
        height = height,
        paddingX = Space.s2_5,
        style = GashoTheme.type.xs,
        leading = {
            val tint = LocalButtonContent.current
            if (spinning) SpinningIcon(icon, 14.dp, tint) else Icon(icon, contentDescription = null, size = 14.dp, tint = tint)
        },
    )
}
