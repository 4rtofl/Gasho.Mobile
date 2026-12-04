package gasho.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.cssBorder
import kotlin.math.min
import kotlin.math.roundToInt

/** Popover を [anchor] のどちら側に出すか（Radix の `side`）。入らなければ逆に出す。 */
enum class PopoverSide { Top, Bottom }

/** Popover を [anchor] のどこにそろえるか（Radix の `align`）。 */
enum class PopoverAlign { Start, Center, End }

/** Popover を [anchor] から離す幅（`sideOffset={6}`）と、画面の端から空ける幅（`collisionPadding={12}`）。 */
private val SIDE_OFFSET = 6.dp
private val EDGE = 12.dp

/**
 * ボタンや欄に付けて出す小さい窓（Web の Radix の Popover。`w-80 max-w-[calc(100vw-24px)] rounded-xl border border-border
 * bg-surface shadow-xl`）。[anchor]（画面の根からの座標）の [side] に出し、画面からはみ出さないよう横にずらす。
 * 画面の一番上に重ねて描き（[Layer]）、外を押すか戻る操作で [onDismiss] を呼ぶ。外を押したときは、その下の部品は押さない。
 * 中身の高さは、画面の高さから端の空きを引いたところまで（それより高い中身は、自分でスクロールする）。
 */
@Composable
fun Popover(
    anchor: Rect,
    onDismiss: () -> Unit,
    side: PopoverSide = PopoverSide.Bottom,
    align: PopoverAlign = PopoverAlign.Center,
    width: Dp = 320.dp,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    label: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Layer {
        CloseOnBack(onClose = onDismiss)
        Box(Modifier.fillMaxSize().pointerInput(onDismiss) { detectTapGestures { onDismiss() } }) {
            val shape = RoundedCornerShape(Radius.xl)
            Layout(
                content = {
                    Column(
                        Modifier
                            .shadow(12.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                            .background(GashoTheme.colors.surface, shape)
                            .cssBorder(GashoTheme.colors.border, shape)
                            // 中を押しても閉じない。
                            .pointerInput(Unit) { detectTapGestures { } }
                            .padding(contentPadding)
                            .semantics { if (label != null) paneTitle = label },
                        content = content,
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) { measurables, constraints ->
                val edge = EDGE.roundToPx()
                val gap = SIDE_OFFSET.roundToPx()
                val screenW = constraints.maxWidth
                val screenH = constraints.maxHeight
                val w = min(width.roundToPx(), screenW - 24.dp.roundToPx()).coerceAtLeast(0)
                val above = anchor.top.roundToInt() - gap - edge
                val below = screenH - anchor.bottom.roundToInt() - gap - edge
                val placeable = measurables.single().measure(
                    Constraints(minWidth = w, maxWidth = w, maxHeight = maxOf(above, below).coerceAtLeast(0)),
                )
                val h = placeable.height
                // 入らなければ、入る方の逆に出す（Radix の flip）。
                val shown = when {
                    side == PopoverSide.Top && (h <= above || above >= below) -> PopoverSide.Top
                    side == PopoverSide.Bottom && (h <= below || below >= above) -> PopoverSide.Bottom
                    else -> if (side == PopoverSide.Top) PopoverSide.Bottom else PopoverSide.Top
                }
                val y = if (shown == PopoverSide.Top) anchor.top.roundToInt() - gap - h else anchor.bottom.roundToInt() + gap
                val x = when (align) {
                    PopoverAlign.Start -> anchor.left.roundToInt()
                    PopoverAlign.Center -> (anchor.center.x - w / 2f).roundToInt()
                    PopoverAlign.End -> anchor.right.roundToInt() - w
                }
                layout(screenW, screenH) {
                    placeable.place(
                        x.coerceIn(edge, (screenW - edge - w).coerceAtLeast(edge)),
                        y.coerceIn(edge, (screenH - edge - h).coerceAtLeast(edge)),
                    )
                }
            }
        }
    }
}
