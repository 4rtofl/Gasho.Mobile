// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.ring
import kotlin.math.min
import kotlin.math.roundToInt

/** Popover を [anchor] のどちら側に出すか（Radix の `side`）。入らなければ逆に出す。 */
enum class PopoverSide { Top, Bottom }

/** Popover を [anchor] のどこにそろえるか（Radix の `align`）。 */
enum class PopoverAlign { Start, Center, End }

/** Popover を [anchor] から離す幅（`sideOffset={6}`）と、画面の端から空ける幅（`collisionPadding={12}`）。 */
private val SIDE_OFFSET = 6.dp
private val EDGE = 12.dp

/** Popover の面の見た目。 */
enum class PopoverLook {
    /** `rounded-xl border border-border bg-surface shadow-xl`。 */
    Card,

    /** EasyUI のパネル（入力欄のモデルと Effort のメニュー）: `rounded-2xl bg-popover shadow-xl ring-1 ring-white/[0.1]`。 */
    Panel,
}

/**
 * ボタンや欄に付けて出す小さい窓（Web の Radix の Popover。`w-80 max-w-[calc(100vw-24px)] rounded-xl border border-border
 * bg-surface shadow-xl`）。[anchor]（画面の根からの座標）の [side] に出し、画面からはみ出さないよう横にずらす。
 * 画面の一番上に重ねて描き（[Layer]）、外を押すか戻る操作で [onDismiss] を呼ぶ。外を押したときは、Radix の `modal={false}` と
 * 同じく、押した所の部品もそのまま押す（押した所のボタンが別の Popover を開くなど）。外を押して、指を動かさずに離したときに閉じる
 * （Radix の Popover の `deferPointerDownOutside`。スクロールしようとして触っただけでは閉じない）。[closeOnPressStart] なら、
 * 押し始めで閉じる（Radix の DropdownMenu と、Web の入力欄のモデルの選び方の `pointerdown`）。[anchor] を押したときは閉じない
 * （開いたボタンが、押されて自分で閉じる）。下の画面は読み上げから外さない。
 * 中身の高さは、画面の高さから端の空きを引いたところまで（それより高い中身は、自分でスクロールする）。[gap] は [anchor] から
 * 離す幅、[edge] は画面の端から空ける幅（幅も、画面の幅から両側の [edge] を引いたところまで）。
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
    look: PopoverLook = PopoverLook.Card,
    gap: Dp = SIDE_OFFSET,
    edge: Dp = EDGE,
    closeOnPressStart: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    // 開いたボタンの押せる範囲（`tappable` が広げた範囲）。押し始めた所がここなら閉じない。
    val minTouch = with(LocalDensity.current) { LocalMinTouchTarget.current.toPx() }
    val trigger = Rect(anchor.center - Offset(maxOf(anchor.width, minTouch), maxOf(anchor.height, minTouch)) / 2f, Size(maxOf(anchor.width, minTouch), maxOf(anchor.height, minTouch)))
    val panel = remember { PanelBounds() }
    val outside = { at: Offset -> if (!panel.rect.contains(at) && !trigger.contains(at)) onDismiss() }
    Layer(onPressOutside = outside.takeIf { closeOnPressStart }, onTapOutside = outside.takeUnless { closeOnPressStart }) {
        CloseOnBack(onClose = onDismiss)
        run {
            val radius = if (look == PopoverLook.Panel) Radius.xxl else Radius.xl
            val shape = RoundedCornerShape(radius)
            Layout(
                content = {
                    Column(
                        Modifier
                            // 影は切り抜かない（外に描く `ring` が消えないように）。中身は、面を描いたあとに角で切る。
                            .shadow(12.dp, shape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
                            .then(
                                if (look == PopoverLook.Panel) {
                                    Modifier.ring(GashoTheme.tailwind.white.copy(alpha = 0.1f), radius).background(GashoTheme.colors.popover, shape)
                                } else {
                                    Modifier.background(GashoTheme.colors.surface, shape).cssBorder(GashoTheme.colors.border, shape)
                                },
                            )
                            .clip(shape)
                            // 中を押しても、下の画面の部品は押さない。
                            .pointerInput(Unit) { detectTapGestures { } }
                            .padding(contentPadding)
                            .semantics { if (label != null) paneTitle = label },
                        content = content,
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) { measurables, constraints ->
                val edge = edge.roundToPx()
                val gap = gap.roundToPx()
                val screenW = constraints.maxWidth
                val screenH = constraints.maxHeight
                val w = min(width.roundToPx(), screenW - 2 * edge).coerceAtLeast(0)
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
                val left = x.coerceIn(edge, (screenW - edge - w).coerceAtLeast(edge))
                val top = y.coerceIn(edge, (screenH - edge - h).coerceAtLeast(edge))
                panel.rect = Rect(left.toFloat(), top.toFloat(), (left + w).toFloat(), (top + h).toFloat())
                layout(screenW, screenH) { placeable.place(left, top) }
            }
        }
    }
}

/** 置いた面の位置（画面の根からの座標）。外を押したかを見るときに読む。 */
private class PanelBounds {
    var rect = Rect.Zero
}
