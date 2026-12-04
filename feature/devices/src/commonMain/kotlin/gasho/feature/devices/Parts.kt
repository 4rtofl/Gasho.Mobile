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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.LocalButtonContent
import gasho.core.designsystem.component.SpinningIcon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.breakAnywhere
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.markdown.plainTextClip
import gasho.core.designsystem.medium
import kotlinx.coroutines.launch

/** 2 つを同じ段に並べたときの縦の位置（Web の `items-start`・`items-center`・`items-end`・`items-baseline`）。 */
internal enum class WrapAlign { Top, Center, Bottom, Baseline }

/**
 * 2 つを、入れば同じ段の左右に、入らなければ上下に並べる（Web の `flex flex-wrap justify-between`）。入るかは、[first] の中身の幅
 * （[firstBasis] があればその幅。Web の `flex-1 basis-*` で、同じ段では残りの幅に広げる）と [gapX] と [second] の幅で決める。
 * 上下に並べたときは、あいだを [gapY] 空けて、どちらも左に置く。
 */
@Composable
internal fun WrapBetween(
    gapX: Dp,
    gapY: Dp,
    align: WrapAlign,
    modifier: Modifier = Modifier,
    firstBasis: Dp? = null,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
) {
    Layout(content = {
        Box { first() }
        Box { second() }
    }, modifier = modifier.fillMaxWidth()) { measurables, constraints ->
        val width = constraints.maxWidth
        val gx = gapX.roundToPx()
        val b = measurables[1].measure(Constraints(maxWidth = width))
        val wanted = firstBasis?.roundToPx() ?: measurables[0].maxIntrinsicWidth(constraints.maxHeight)
        val together = wanted + gx + b.width <= width
        val firstMax = if (together) width - gx - b.width else width
        val a = measurables[0].measure(Constraints(minWidth = if (firstBasis != null) firstMax else 0, maxWidth = firstMax))
        if (!together) {
            val gy = gapY.roundToPx()
            return@Layout layout(width, a.height + gy + b.height) {
                a.place(0, 0)
                b.place(0, a.height + gy)
            }
        }
        val height: Int
        val ay: Int
        val by: Int
        if (align == WrapAlign.Baseline) {
            val abase = a[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: a.height
            val bbase = b[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: b.height
            val base = maxOf(abase, bbase)
            ay = base - abase
            by = base - bbase
            height = maxOf(ay + a.height, by + b.height)
        } else {
            height = maxOf(a.height, b.height)
            fun y(h: Int) = when (align) {
                WrapAlign.Top -> 0
                WrapAlign.Center -> (height - h) / 2
                else -> height - h
            }
            ay = y(a.height)
            by = y(b.height)
        }
        layout(width, height) {
            a.place(0, ay)
            b.place(width - b.width, by)
        }
    }
}

/**
 * 小さい縁取りのボタン（Web の `SMALL_BUTTON`: `inline-flex items-center gap-1.5 rounded-lg border border-border px-2.5 py-1.5
 * text-xs disabled:opacity-50`。絵は `size-3.5`）。[spinning] なら絵を回す（`animate-spin`）。
 */
@Composable
internal fun SmallButton(text: String, icon: ImageVector, enabled: Boolean = true, spinning: Boolean = false, onClick: () -> Unit) {
    Button(
        text,
        onClick = onClick,
        kind = ButtonKind.Secondary,
        enabled = enabled,
        height = 30.dp,
        paddingX = Space.s2_5,
        style = GashoTheme.type.xs,
        leading = {
            val tint = LocalButtonContent.current
            if (spinning) SpinningIcon(icon, 14.dp, tint) else Icon(icon, contentDescription = null, size = 14.dp, tint = tint)
        },
    )
}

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
 * font-mono text-[11px] text-foreground/80`。どこでも折り返す）。地の色は [background]。行の高さは、周りの文字の行の高さの
 * 倍率（[lineHeight]）を継ぐ。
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
        Text(breakAnywhere(command), Modifier.weight(1f), style = style, color = colors.foreground.copy(alpha = 0.8f))
        Icon(Lucide.Copy, contentDescription = null, modifier = Modifier.padding(top = Space.s0_5), size = 14.dp, tint = colors.foreground.copy(alpha = 0.8f))
    }
}
