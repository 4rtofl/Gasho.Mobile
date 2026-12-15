// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.gassho

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.CloseOnBack
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Layer
import gasho.core.designsystem.component.LogoGlyph
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.webSpring
import kotlin.random.Random
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Web の `components/gassho.tsx` の写し（Gasho.Web de26cba）。

/** 開いているか、どこから開くか、ロゴを何回押したか（Web の `App` の `gassho` と、`Brand` の `taps`）。 */
@Stable
class GasshoState {
    private var taps: Taps? = null

    /** 開いている合掌の画面が、どこのロゴから始まったか。閉じていれば null。 */
    var from: GasshoFrom? by mutableStateOf(null)
        private set

    /** ロゴを [at]（ミリ秒）に押した。続けて 3 回目なら、[from] のロゴから合掌の画面を開く。開いているあいだは数えない。 */
    fun tap(at: Long, from: () -> GasshoFrom) {
        if (this.from != null) return
        val next = countTap(taps, at)
        if (next.count < TAPS) {
            taps = next
            return
        }
        taps = null
        this.from = from()
    }

    fun close() {
        from = null
    }
}

private enum class Phase { Flying, Ready, Holding, Clapping, Leaving }

/** 手を離しているもの: 指かマウス、または Space・Enter のキー。 */
private enum class Holder { Pointer, Key }

/** 震える手の、行き先からのずれ（px）と回り（度）。 */
@Stable
private class Shake {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
    var rotate by mutableFloatStateOf(0f)

    fun still() {
        x = 0f
        y = 0f
        rotate = 0f
    }
}

/** 🙏 がロゴから真ん中へ動くときの速さの変わり方（Web の `ease: [0.65, 0, 0.35, 1]`）。 */
private val FlightEasing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

/** 短く押して離したときに、手が戻る動き（Web の `motionTransitions.springGentle`）。 */
private val SpringGentle = webSpring<Float>(stiffness = 170f, damping = 26f, mass = 0.9f, visibilityThreshold = 0.001f)

private const val HINT = "長押しして離すと、拍手をして Gasho のサイトへ移ります。Esc で閉じます。"

/** -1 から 1 まで。 */
private fun Random.either(): Float = nextFloat() * 2 - 1

/**
 * ドロワーのロゴの隠し機能（Web の `GasshoOverlay`）。🙏 がロゴ（[from]）から、暗くした画面の真ん中へ動く。どこかを長押しする
 * （か Space・Enter を押し続ける）と、両手が震えながら（「ゴゴゴゴゴ」）離れ、[HOLD_TO_EDGE_MS] で画面の端に着く。離すと拍手を
 * して手が合わさり、[OPEN_AFTER_CLAP_MS] 後に端末のブラウザーで [href] を開いて閉じる。[MIN_HOLD_MS] より短く押して離したら
 * 手を戻すだけ。×・戻る操作・Esc では、何も開かずに閉じる。動きを減らす設定では、🙏 は動かずに現れ、手は震えない。
 */
@Composable
fun GasshoOverlay(from: GasshoFrom, href: String, onClose: () -> Unit) {
    Layer {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val reduce = GashoTheme.reduceMotion
            val density = LocalDensity.current
            val uri = LocalUriHandler.current
            val scope = rememberCoroutineScope()
            val clap = rememberClap()
            val close by rememberUpdatedState(onClose)
            val open by rememberUpdatedState { uri.openUri(href) }

            // Web は開いたときの窓の大きさで決める。
            val size = remember { centreSize(maxWidth.value, maxHeight.value) }
            // ロゴの 🙏 を、真ん中から見た位置（px）と、真ん中の 🙏 との大きさの比。
            val start = remember { Offset(from.center.x - constraints.maxWidth / 2f, from.center.y - constraints.maxHeight / 2f) }
            val startScale = remember { from.size.value / size }
            val edge = with(density) { edgeDistance(maxWidth.value, size).dp.toPx() }

            var phase by remember { mutableStateOf(Phase.Flying) }
            // 0 でロゴ、1 で真ん中（動きを減らす設定では、0 で見えず、1 で見える）。
            val flight = remember { Animatable(0f) }
            val dim = remember { Animatable(0f) }
            val shown = remember { Animatable(1f) }
            /** 手の離れ具合。0 で合わせ、1 で画面の端。 */
            val spread = remember { Animatable(0f) }
            val left = remember { Shake() }
            val right = remember { Shake() }
            var holder by remember { mutableStateOf<Holder?>(null) }
            // 押してから [MIN_HOLD_MS] たったか。
            var heldLong by remember { mutableStateOf(false) }
            var holdTimer by remember { mutableStateOf<Job?>(null) }
            var moving by remember { mutableStateOf<Job?>(null) }

            fun still() {
                left.still()
                right.still()
            }

            fun press(by: Holder): Boolean {
                if (phase != Phase.Ready) return false
                holder = by
                heldLong = false
                holdTimer = scope.launch {
                    delay(MIN_HOLD_MS)
                    heldLong = true
                }
                moving?.cancel()
                moving = scope.launch { spread.animateTo(1f, tween(holdDuration(spread.value), easing = LinearEasing)) }
                phase = Phase.Holding
                return true
            }

            fun release(cancelled: Boolean) {
                if (phase != Phase.Holding) return
                holder = null
                holdTimer?.cancel()
                moving?.cancel()
                still()
                if (cancelled || !heldLong) {
                    // 短く押しただけか、押したまま取り上げられた（電話・ほかのアプリ）: 手を戻すだけ。
                    moving = scope.launch { spread.animateTo(0f, SpringGentle) }
                    phase = Phase.Ready
                    return
                }
                phase = Phase.Clapping
                moving = scope.launch {
                    spread.animateTo(0f, tween(clapDuration(spread.value), easing = EaseIn))
                    clap.play()
                    delay(OPEN_AFTER_CLAP_MS)
                    open()
                    // サイトから戻ったときには閉じている（Web は、戻ったページで閉じる）。
                    close()
                }
            }

            fun leave() {
                if (phase == Phase.Leaving) return
                holder = null
                holdTimer?.cancel()
                moving?.cancel()
                still()
                phase = Phase.Leaving
            }

            LaunchedEffect(Unit) {
                flight.animateTo(1f, if (reduce) tween(DIM_MS, easing = EaseInOut) else tween(FLIGHT_MS, easing = FlightEasing))
                if (phase == Phase.Flying) phase = Phase.Ready
            }
            LaunchedEffect(phase != Phase.Flying) {
                if (phase != Phase.Flying) dim.animateTo(1f, tween(DIM_MS, easing = EaseInOut))
            }
            LaunchedEffect(phase == Phase.Leaving) {
                if (phase == Phase.Leaving) {
                    shown.animateTo(0f, tween(200, easing = EaseInOut))
                    close()
                }
            }
            // 押しているあいだ、SHAKE_MS ごとに、それぞれの手を新しくずらして回す。離れるほど大きく。
            LaunchedEffect(phase == Phase.Holding, reduce) {
                if (phase != Phase.Holding || reduce) return@LaunchedEffect
                var shookAt = 0L
                while (true) {
                    withFrameMillis { time ->
                        if (time - shookAt >= SHAKE_MS) {
                            shookAt = time
                            val shift = with(density) { shakeShift(spread.value, size).dp.toPx() }
                            val turn = shakeTurn(spread.value)
                            for (hand in listOf(left, right)) {
                                hand.x = shift * Random.either()
                                hand.y = shift * Random.either()
                                hand.rotate = turn * Random.either()
                            }
                        }
                    }
                }
            }

            val focus = remember { FocusRequester() }
            LaunchedEffect(Unit) { focus.requestFocus() }
            CloseOnBack(enabled = phase != Phase.Leaving, onClose = ::leave)

            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = shown.value }
                    .semantics {
                        paneTitle = "合掌"
                        contentDescription = HINT
                    }
                    .onKeyEvent { e ->
                        when (e.key) {
                            Key.Escape -> {
                                if (e.type == KeyEventType.KeyDown) leave()
                                true
                            }
                            Key.Spacebar, Key.Enter -> {
                                if (e.type == KeyEventType.KeyDown && holder == null) {
                                    press(Holder.Key)
                                } else if (e.type == KeyEventType.KeyUp && holder == Holder.Key) {
                                    release(cancelled = false)
                                }
                                true
                            }
                            // Web（Gasho.Web 053aad3）と同じく、フォーカスをこの画面に留める（後ろの画面へ移ると Esc で閉じられない）。
                            // Web は画面と「閉じる」のあいだで動かすが、アプリの「閉じる」はキーボードのフォーカスを受けない。
                            Key.Tab -> true
                            else -> false
                        }
                    }
                    .focusRequester(focus)
                    .focusable()
                    .pointerInput(Unit) {
                        // マウスの左のボタンか、1 本ずつの指。
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                            if (holder != null || !press(Holder.Pointer)) return@awaitEachGesture
                            val up = waitForUpOrCancellation()
                            if (holder == Holder.Pointer) release(cancelled = up == null)
                        }
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = dim.value }
                        .background(GashoTheme.tailwind.black.copy(alpha = 0.6f)),
                )
                // 真ん中の大きさで描き、始めはロゴの大きさに縮める（ロゴの所でぼけない）。
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .graphicsLayer {
                            if (reduce) {
                                alpha = flight.value
                            } else {
                                val p = flight.value
                                translationX = start.x * (1 - p)
                                translationY = start.y * (1 - p)
                                val scale = startScale + (1 - startScale) * p
                                scaleX = scale
                                scaleY = scale
                            }
                        },
                ) {
                    val glyph = with(density) { size.dp.toSp() }
                    // 合わせているときは 🙏 を 1 つで描き（真ん中に継ぎ目を出さない）、離したら左右の半分で描く。
                    LogoGlyph(glyph, Modifier.graphicsLayer { alpha = if (spread.value > 0f) 0f else 1f })
                    LogoGlyph(glyph, Modifier.matchParentSize().hand(spread::value, edge, left, side = -1))
                    LogoGlyph(glyph, Modifier.matchParentSize().hand(spread::value, edge, right, side = 1))
                }
                CloseButton(alpha = dim::value, onClick = ::leave)
            }
        }
    }
}

/**
 * 🙏 の左か右（[side] が -1 か 1）の半分を、手として描く。真ん中までを出し、上下と外側は切らない（Web の `inset(-50% 50% -50% -50%)`）。
 * [spread] だけ [edge] の向こうへ動かし、[shake] だけずらして回す。
 */
private fun Modifier.hand(spread: () -> Float, edge: Float, shake: Shake, side: Int): Modifier =
    graphicsLayer {
        val s = spread()
        alpha = if (s > 0f) 1f else 0f
        translationX = side * s * edge + shake.x
        translationY = shake.y
        rotationZ = shake.rotate
    }.drawWithContent {
        val w = size.width
        val h = size.height
        val (from, to) = if (side < 0) -w / 2 to w / 2 else w / 2 to w * 1.5f
        clipRect(left = from, top = -h / 2, right = to, bottom = h * 1.5f) { this@drawWithContent.drawContent() }
    }

/** 右上の ×（`size-10 rounded-full text-white/70`、絵は `size-5`）。画面の端から 12、端末の欄があればその内側。 */
@Composable
private fun BoxScope.CloseButton(alpha: () -> Float, onClick: () -> Unit) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    Box(
        Modifier
            .align(Alignment.TopEnd)
            .padding(top = max(12.dp, insets.calculateTopPadding()), end = max(12.dp, insets.calculateRightPadding(direction)))
            .size(40.dp)
            .graphicsLayer { this.alpha = alpha() }
            .clip(CircleShape)
            .tappable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Lucide.X, contentDescription = "閉じる", size = 20.dp, tint = GashoTheme.tailwind.white.copy(alpha = 0.7f))
    }
}
