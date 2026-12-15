// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Layer
import gasho.core.designsystem.component.closeOnBackProgress
import gasho.core.designsystem.webSpring

/** Web の `spring`（stiffness 420、damping 36、mass 0.8）を、重さ 1 の値に直したもの。 */
private val DrawerSpring = spring<Float>(dampingRatio = 0.982f, stiffness = 525f)

/** ドロワーの幅（`w-[17rem] max-w-[85vw]`）。 */
private val DRAWER_WIDTH = 272.dp

/** 左へこれより動かして離すと閉じる（Web の `offset.x < -80`）。 */
private val CLOSE_DISTANCE = 80.dp

/** 左へこれより速く払うと閉じる（Web の `velocity.x < -400`、px/秒）。 */
private const val CLOSE_VELOCITY = 400f

/**
 * スマホのドロワー（Web の `components/ui/sidebar.tsx` の `Sidebar` の drawer）。[open] のあいだ、画面の左から
 * [content] を出し、後ろを暗くしてぼかす（`bg-neutral-950/40 backdrop-blur-[2px]`）。後ろを押す、左へ払う、戻る操作で
 * [onClose] を呼ぶ。閉じたあとも、閉じる動きが終わるまで描く。Android の予測型の戻る操作では、戻る途中に少し左へずらす。
 */
@Composable
internal fun Drawer(open: Boolean, onClose: () -> Unit, content: @Composable () -> Unit) {
    // 1 で開き切り、0 で閉じ切る。
    val shown = remember { Animatable(0f) }
    var present by remember { mutableStateOf(open) }
    LaunchedEffect(open) {
        if (open) present = true
        shown.animateTo(if (open) 1f else 0f, DrawerSpring)
        if (!open) present = false
    }
    if (!present) return
    Layer(blurBelow = { shown.value }) {
        val backProgress = closeOnBackProgress(enabled = open, onClose = onClose)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val width = min(DRAWER_WIDTH, maxWidth * 0.85f)
            val widthPx = with(LocalDensity.current) { width.toPx() }
            val closeDistance = with(LocalDensity.current) { CLOSE_DISTANCE.toPx() }
            val edge = GashoTheme.tailwind.neutral800
            // 指で左へ動かした量（px）。Web の dragElastic 0.5 と同じく、ドロワーは指の半分だけ動く。
            var dragged by remember { mutableFloatStateOf(0f) }
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = shown.value.coerceIn(0f, 1f) }
                    .background(GashoTheme.tailwind.neutral950.copy(alpha = 0.4f))
                    .pointerInput(onClose) { detectTapGestures { onClose() } },
            )
            Box(
                Modifier
                    .width(width)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val back = backProgress() * widthPx * 0.1f
                        translationX = -(1f - shown.value) * widthPx + dragged / 2f - back
                    }
                    .draggable(
                        orientation = Orientation.Horizontal,
                        enabled = open,
                        state = rememberDraggableState { delta -> dragged = (dragged + delta).coerceAtMost(0f) },
                        onDragStopped = { velocity ->
                            val close = dragged < -closeDistance || velocity < -CLOSE_VELOCITY
                            if (close) {
                                // 今の位置から閉じる動きを続ける。
                                shown.snapTo(1f + dragged / 2f / widthPx)
                                dragged = 0f
                                onClose()
                            } else {
                                Animatable(dragged).animateTo(0f, DrawerSpring) { dragged = value }
                            }
                        },
                    )
                    .shadow(25.dp, ambientColor = Color.Black, spotColor = Color.Black)
                    .background(GashoTheme.tailwind.neutral950)
                    .drawWithContent {
                        drawContent()
                        // 右の縁の線（`border-r border-neutral-800`）。
                        val x = size.width - 0.5.dp.toPx()
                        drawLine(edge, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                    }
                    .semantics { paneTitle = "サイドバー" }
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Start)),
            ) {
                content()
            }
        }
    }
}

/** 幅の広い形のサイドバーの幅（Web の `lib/widths.ts` の `SIDEBAR_WIDTH_DEFAULT`）。 */
private val SIDEBAR_WIDTH = 248.dp

/** 畳んだサイドバーの幅（Web の `COLLAPSED`）。 */
private val SIDEBAR_COLLAPSED = 56.dp

/** サイドバーの幅を変える動き（Web の `ui/sidebar.tsx` の `spring`）。 */
private val WidthSpring = webSpring<Dp>(stiffness = 420f, damping = 36f, mass = 0.8f)

/**
 * 幅の広い形のサイドバー（Web の `ui/sidebar.tsx` の `aside`。`border-r border-neutral-800 bg-neutral-950 pt-(--safe-top)`）。
 * 左の切り欠きの下も同じ色で塗り、中身はその右に置く。中を押し始めたら [onPress] を呼ぶ（中の部品も押す）。[collapsed] なら、
 * 幅を 56dp へ縮める。
 */
@Composable
internal fun SidebarAside(collapsed: Boolean, onPress: () -> Unit, content: @Composable () -> Unit) {
    val edge = GashoTheme.tailwind.neutral800
    val press by rememberUpdatedState(onPress)
    val width by animateDpAsState(if (collapsed) SIDEBAR_COLLAPSED else SIDEBAR_WIDTH, WidthSpring, label = "sidebar")
    Box(
        Modifier
            .fillMaxHeight()
            .background(GashoTheme.tailwind.neutral950)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
            .width(width)
            .clipToBounds()
            .drawWithContent {
                drawContent()
                val x = size.width - 0.5.dp.toPx()
                drawLine(edge, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    press()
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            // 右の 1dp は縁の線。
            .padding(end = 1.dp),
    ) {
        content()
    }
}
