package gasho.core.designsystem.component

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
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
 */
fun Modifier.tappable(enabled: Boolean = true, role: Role? = Role.Button, onClick: () -> Unit): Modifier =
    this then TappableElement(enabled, role, onClick)

private data class TappableElement(val enabled: Boolean, val role: Role?, val onClick: () -> Unit) : ModifierNodeElement<TappableNode>() {
    override fun create() = TappableNode(enabled, role, onClick)

    override fun update(node: TappableNode) = node.update(enabled, role, onClick)
}

private class TappableNode(
    private var isEnabled: Boolean,
    private var buttonRole: Role?,
    private var onTap: () -> Unit,
) : DelegatingNode(), PointerInputModifierNode, SemanticsModifierNode, LayoutAwareModifierNode, CompositionLocalConsumerModifierNode {
    // 名前を role・onClick にしない（applySemantics の中で、読み上げの設定の role・onClick と取り違える）。
    private var size = IntSize.Zero

    private val input = delegate(
        SuspendingPointerInputModifierNode {
            detectTapGestures(onTap = { if (isEnabled) onTap() })
        },
    )

    fun update(enabled: Boolean, role: Role?, onClick: () -> Unit) {
        val changed = isEnabled != enabled || buttonRole != role
        isEnabled = enabled
        buttonRole = role
        onTap = onClick
        if (changed) invalidateSemantics()
    }

    override fun onRemeasured(size: IntSize) {
        this.size = size
    }

    override val touchBoundsExpansion: TouchBoundsExpansion
        get() {
            val min = with(requireDensity()) { currentValueOf(LocalMinTouchTarget).roundToPx() }
            val x = ((min - size.width) / 2).coerceAtLeast(0)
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
        if (!isEnabled) disabled()
    }
}
