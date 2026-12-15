// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.TouchBoundsExpansion
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize

/** 押せる範囲の最小の大きさ。iOS は 44pt、Android は 48dp（docs/screens.md の「押せる範囲」）。デスクトップは広げない。 */
internal expect val minTouchTarget: Dp

/** 押せる範囲の最小の大きさ。テストで変える。 */
internal val LocalMinTouchTarget = staticCompositionLocalOf { minTouchTarget }

/**
 * 押すと [onClick] を呼ぶ。見た目の大きさは変えずに、押せる範囲だけを [LocalMinTouchTarget] まで広げる
 * （Web の見た目のままで、指で押しやすくする）。読み上げでは [role] の部品として読み、中の文字をまとめて読む。
 * [widenTouch] が false なら、横には広げない（すぐ横に別の押せるものがあり、広げるとそれに重なるとき）。
 *
 * [onLongClick] があれば、長押し（OS の長押しの時間）で、押した位置を画面の根からの座標で渡して呼び、端末を短く震わせる
 * （Web のスマホで、行を長押しして開くメニュー。メニューは押した所に出す）。読み上げでは [onLongClickLabel] の操作として読む。
 */
fun Modifier.tappable(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onLongClickLabel: String? = null,
    onLongClick: ((atInRoot: Offset) -> Unit)? = null,
    widenTouch: Boolean = true,
    onClick: () -> Unit,
): Modifier = this then TappableElement(enabled, role, onClick, onLongClick, onLongClickLabel, widenTouch)

private data class TappableElement(
    val enabled: Boolean,
    val role: Role?,
    val onClick: () -> Unit,
    val onLongClick: ((Offset) -> Unit)?,
    val onLongClickLabel: String?,
    val widenTouch: Boolean,
) : ModifierNodeElement<TappableNode>() {
    override fun create() = TappableNode(enabled, role, onClick, onLongClick, onLongClickLabel, widenTouch)

    override fun update(node: TappableNode) = node.update(enabled, role, onClick, onLongClick, onLongClickLabel, widenTouch)
}

private class TappableNode(
    private var isEnabled: Boolean,
    private var buttonRole: Role?,
    private var onTap: () -> Unit,
    private var onHold: ((Offset) -> Unit)?,
    private var holdLabel: String?,
    private var widen: Boolean,
) : DelegatingNode(), PointerInputModifierNode, SemanticsModifierNode, LayoutAwareModifierNode, CompositionLocalConsumerModifierNode {
    // 名前を role・onClick・onLongClick にしない（applySemantics の中で、読み上げの設定のものと取り違える）。
    private var size = IntSize.Zero
    private var coordinates: LayoutCoordinates? = null

    private val input = delegate(
        SuspendingPointerInputModifierNode {
            detectTapGestures(
                onLongPress = { at -> hold(at) },
                onTap = { if (isEnabled) onTap() },
            )
        },
    )

    /** 長押し。長押しを受けないときは、指を離したときに押したことにする（detectTapGestures は長押しのあと onTap を呼ばない）。 */
    private fun hold(at: Offset) {
        if (!isEnabled) return
        val held = onHold
        if (held == null) {
            onTap()
            return
        }
        currentValueOf(LocalHapticFeedback).performHapticFeedback(HapticFeedbackType.LongPress)
        held(coordinates?.takeIf { it.isAttached }?.localToRoot(at) ?: at)
    }

    fun update(enabled: Boolean, role: Role?, onClick: () -> Unit, onLongClick: ((Offset) -> Unit)?, onLongClickLabel: String?, widenTouch: Boolean) {
        widen = widenTouch
        val changed = isEnabled != enabled || buttonRole != role || (onHold == null) != (onLongClick == null) || holdLabel != onLongClickLabel
        isEnabled = enabled
        buttonRole = role
        onTap = onClick
        onHold = onLongClick
        holdLabel = onLongClickLabel
        if (changed) invalidateSemantics()
    }

    override fun onRemeasured(size: IntSize) {
        this.size = size
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
    }

    override val touchBoundsExpansion: TouchBoundsExpansion
        get() {
            val min = with(requireDensity()) { currentValueOf(LocalMinTouchTarget).roundToPx() }
            val x = if (widen) ((min - size.width) / 2).coerceAtLeast(0) else 0
            val y = ((min - size.height) / 2).coerceAtLeast(0)
            return TouchBoundsExpansion(start = x, top = y, end = x, bottom = y)
        }

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) =
        input.onPointerEvent(pointerEvent, pass, bounds)

    override fun onCancelPointerInput() = input.onCancelPointerInput()

    override val shouldMergeDescendantSemantics: Boolean get() = true

    override fun SemanticsPropertyReceiver.applySemantics() {
        buttonRole?.let { role = it }
        onClick {
            if (isEnabled) onTap()
            isEnabled
        }
        onHold?.let { held ->
            // 読み上げの長押しは、部品の真ん中を押したことにする。
            onLongClick(label = holdLabel) {
                if (isEnabled) held(coordinates?.takeIf { it.isAttached }?.localToRoot(Offset(size.width / 2f, size.height / 2f)) ?: Offset.Zero)
                isEnabled
            }
        }
        if (!isEnabled) disabled()
    }
}
