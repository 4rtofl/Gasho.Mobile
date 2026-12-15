// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import kotlin.math.min
import kotlin.math.roundToInt

/** メニューを出す所。座標は画面の根から（[LayerHost] の左上から）。 */
sealed interface MenuAnchor {
    /**
     * 長押しした所（Web の Radix の ContextMenu）。押した所の右に、上をそろえて出す。右にはみ出すなら左に出し、
     * 下にはみ出すなら上へずらす。
     */
    data class At(val point: Offset) : MenuAnchor

    /**
     * ボタンの下（Web の Radix の DropdownMenu、`sideOffset={4}`）。[alignEnd] なら右端を、でなければ左端をボタンにそろえる。
     * 下に入らなければ上に出す。
     */
    data class Below(val bounds: Rect, val alignEnd: Boolean = true) : MenuAnchor
}

/** 画面の端から空ける幅（Web の `collisionPadding={8}`）。 */
private val EDGE = 8.dp

/** ContextMenu が押した所から離す幅（Radix の ContextMenu の `sideOffset`）。 */
private val POINT_GAP = 2.dp

/** DropdownMenu がボタンから離す幅（`sideOffset={4}`）。 */
private val BUTTON_GAP = 4.dp

/**
 * メニュー（Web の `components/dialog-styles.ts` の `MENU`: `min-w-52 max-w-[min(18rem,calc(100vw-24px))] rounded-xl
 * border bg-surface p-1.5 text-sm shadow-xl`）。[anchor] の所に、画面の一番上に重ねて出す（[Layer]）。
 * メニューの外を押すか、戻る操作で [onDismiss] を呼ぶ。外を押したときは、その下の部品は押さない（Web の Radix と同じ）。
 * 画面より高くなるときは、メニューの中をスクロールする。[label] は読み上げで、開いたメニューの名前として読む。
 * [width] を渡すと、その幅（画面の幅から 24dp を引いた幅まで）にする（選ぶ欄の候補を、欄と同じ幅で出す）。
 */
@Composable
fun Menu(
    anchor: MenuAnchor,
    onDismiss: () -> Unit,
    label: String? = null,
    width: Dp? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Layer {
        CloseOnBack(onClose = onDismiss)
        val appear = remember { Animatable(0f) }
        LaunchedEffect(Unit) { appear.animateTo(1f, tween(150)) }
        Box(Modifier.fillMaxSize().pointerInput(onDismiss) { detectTapGestures { onDismiss() } }) {
            MenuPlacement(anchor, width) { origin ->
                val shape = RoundedCornerShape(Radius.xl)
                Column(
                    Modifier
                        .graphicsLayer {
                            // `fade-in-0 zoom-in-95`（Radix は、出す所の側から大きくする）。
                            alpha = appear.value
                            val scale = 0.95f + 0.05f * appear.value
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = origin
                        }
                        .then(
                            if (width != null) {
                                Modifier.width(width)
                            } else {
                                // 項目は、一番広い項目の幅にそろえる（Radix のメニューは中身の幅になる）。
                                Modifier.widthIn(min = 208.dp).width(IntrinsicSize.Max)
                            },
                        )
                        .shadow(12.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                        .background(GashoTheme.colors.surface, shape)
                        .cssBorder(GashoTheme.colors.border, shape)
                        // メニューの中を押しても閉じない。
                        .pointerInput(Unit) { detectTapGestures { } }
                        .verticalScroll(rememberScrollState())
                        .padding(Space.s1_5)
                        .semantics { if (label != null) paneTitle = label },
                    content = content,
                )
            }
        }
    }
}

/** [anchor] の所にメニューを置く。メニューの幅は、画面の幅から 24dp を引いた幅か 288dp（[width] があればその幅）の狭い方まで。 */
@Composable
private fun MenuPlacement(anchor: MenuAnchor, width: Dp?, menu: @Composable (origin: TransformOrigin) -> Unit) {
    // 置く所を決めてから、大きくする基点を決める（描くときに読む）。
    var origin by remember { mutableStateOf(TransformOrigin(0f, 0f)) }
    Layout(content = { menu(origin) }, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val edge = EDGE.roundToPx()
        val screen = constraints.maxWidth
        val height = constraints.maxHeight
        val maxMenuWidth = min((width ?: 288.dp).roundToPx(), screen - 24.dp.roundToPx())
        val placeable = measurables.single().measure(
            Constraints(maxWidth = maxMenuWidth.coerceAtLeast(0), maxHeight = (height - 2 * edge).coerceAtLeast(0)),
        )
        val w = placeable.width
        val h = placeable.height
        val (x, y) = when (anchor) {
            is MenuAnchor.At -> {
                val gap = POINT_GAP.roundToPx()
                val px = anchor.point.x.roundToInt()
                val py = anchor.point.y.roundToInt()
                val right = px + gap
                val x = if (right + w <= screen - edge) right else px - gap - w
                origin = TransformOrigin(if (x >= px) 0f else 1f, 0f)
                x to py
            }
            is MenuAnchor.Below -> {
                val gap = BUTTON_GAP.roundToPx()
                val b = anchor.bounds
                val x = if (anchor.alignEnd) b.right.roundToInt() - w else b.left.roundToInt()
                val below = b.bottom.roundToInt() + gap
                val y = if (below + h <= height - edge) below else b.top.roundToInt() - gap - h
                origin = TransformOrigin(if (anchor.alignEnd) 1f else 0f, if (y >= below) 0f else 1f)
                x to y
            }
        }
        layout(screen, height) {
            placeable.place(
                x.coerceIn(edge, (screen - edge - w).coerceAtLeast(edge)),
                y.coerceIn(edge, (height - edge - h).coerceAtLeast(edge)),
            )
        }
    }
}

/** メニューの上の小さい見出し（`px-2.5 pt-1 pb-1.5 text-xs text-muted-foreground`）。[detail] は下の行に等幅で出す。 */
@Composable
fun MenuLabel(text: String, detail: String? = null) {
    val muted = GashoTheme.colors.mutedForeground
    Column(Modifier.widthIn(max = 288.dp).padding(start = Space.s2_5, end = Space.s2_5, top = Space.s1, bottom = Space.s1_5)) {
        Text(text, style = GashoTheme.type.xs, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (detail != null) {
            Text(
                detail,
                style = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono, fontSize = 11.sp),
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** メニューの区切りの線（`h-px bg-border`）。[inset] なら左右を 4dp 空ける（`mx-1`）。 */
@Composable
fun MenuSeparator(inset: Boolean = false) {
    Box(
        Modifier
            .padding(horizontal = if (inset) Space.s1 else 0.dp, vertical = Space.s1)
            .fillMaxWidth()
            .height(1.dp)
            .background(GashoTheme.colors.border),
    )
}

/** メニューの項目の下に添える説明（`max-w-60 px-2.5 pt-1.5 pb-1 text-xs text-muted-foreground`）。 */
@Composable
fun MenuNote(text: String) {
    Text(
        text,
        style = GashoTheme.type.xs,
        color = GashoTheme.colors.mutedForeground,
        modifier = Modifier.widthIn(max = 240.dp).padding(start = Space.s2_5, end = Space.s2_5, top = Space.s1_5, bottom = Space.s1),
    )
}

/**
 * メニューの項目（`MENU_ITEM`: `gap-2.5 rounded-lg px-2.5 py-1.5`、絵は 16dp）。押すと [onClick] を呼ぶ。
 * 押せないときは薄くする（`opacity-40`）。[destructive] なら赤い字にする（削除など。`text-red-400`）。
 * そうでなければ、絵は薄い色にする（`[&>svg]:text-muted-foreground`）。
 */
@Composable
fun MenuItem(
    text: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
) {
    val color = if (destructive) GashoTheme.tailwind.red400 else GashoTheme.colors.foreground
    MenuRow(onClick = onClick, enabled = enabled) {
        if (icon != null) Icon(icon, contentDescription = null, tint = if (destructive) color else GashoTheme.colors.mutedForeground)
        Text(text, style = GashoTheme.type.sm, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * チェックの付く項目（Radix の `CheckboxItem` と `DrawCheckbox`）。押すと [onCheckedChange] に反対の値を渡す。
 * メニューは閉じない（Web の `onSelect={keepOpen}`）。中の文字は [content] に描く。
 */
@Composable
fun MenuCheckboxItem(checked: Boolean, onCheckedChange: (Boolean) -> Unit, content: @Composable RowScope.() -> Unit) {
    MenuRow(
        onClick = { onCheckedChange(!checked) },
        role = Role.Checkbox,
        modifier = Modifier.semantics {
            toggleableState = ToggleableState(checked)
            stateDescription = if (checked) "オン" else "オフ"
        },
    ) {
        Checkbox(checked)
        content()
    }
}

/**
 * 選ぶ欄の候補（`<option>`）。選んでいるものには、右に印を付ける。押せないもの（[enabled] が false）は薄くする（`<option disabled>`）。
 */
@Composable
fun MenuChoiceItem(text: String, selected: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    MenuRow(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.semantics { this.selected = selected },
    ) {
        Text(text, Modifier.weight(1f), style = GashoTheme.type.sm, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(Modifier.size(16.dp)) {
            if (selected) Icon(Lucide.Check, contentDescription = null, size = 16.dp, tint = GashoTheme.colors.foreground)
        }
    }
}

@Composable
private fun MenuRow(
    onClick: () -> Unit,
    enabled: Boolean = true,
    role: Role = Role.Button,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.4f)
            .tappable(enabled = enabled, role = role, onClick = onClick)
            .padding(horizontal = Space.s2_5, vertical = Space.s1_5),
        horizontalArrangement = Arrangement.spacedBy(Space.s2_5),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
