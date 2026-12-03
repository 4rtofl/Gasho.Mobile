package gasho.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Size
import gasho.core.designsystem.Space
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
 * 幅を決めなければ、文字の幅に合わせる。
 */
@Composable
fun Button(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    enabled: Boolean = true,
) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    val look = when (kind) {
        ButtonKind.Primary -> Modifier.background(colors.primary, shape)
        ButtonKind.Secondary -> Modifier.border(1.dp, colors.border, shape)
        ButtonKind.Danger -> Modifier.background(GashoTheme.tailwind.red600, shape)
    }
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .heightIn(min = Size.button)
            .then(look)
            .tappable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Space.s3_5),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = GashoTheme.type.sm.medium,
            color = when (kind) {
                ButtonKind.Primary -> colors.primaryForeground
                ButtonKind.Secondary -> colors.foreground
                ButtonKind.Danger -> GashoTheme.tailwind.white
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
