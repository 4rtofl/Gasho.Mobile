// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/**
 * 画面の一番上に重ねて描くもの（ドロワー・メニュー・ダイアログ）。[Layer] が足し、[LayerHost] が描く。
 * Web の Radix の Portal（`document.body` の下に描く）と同じ役。
 */
@Stable
class LayerHostState internal constructor() {
    internal val layers = mutableStateListOf<LayerEntry>()

    /** 重ねたものがあるか。 */
    val isCovered: Boolean get() = layers.isNotEmpty()

    /** 画面を [at] で押し始めたことを、上から順に、モーダルでないものに知らせる（モーダルなものより下には知らせない）。 */
    internal fun pressed(at: Offset) {
        for (layer in layers.toList().asReversed()) {
            if (layer.modal) return
            layer.onPressOutside?.invoke(at)
        }
    }

    /** [at] で押し始め、指を動かさずに離したことを、[pressed] と同じ順に知らせる。 */
    internal fun tapped(at: Offset) {
        for (layer in layers.toList().asReversed()) {
            if (layer.modal) return
            layer.onTapOutside?.invoke(at)
        }
    }
}

internal class LayerEntry {
    var content: @Composable () -> Unit by mutableStateOf({})
    var locals: CompositionLocalContext? by mutableStateOf(null)

    /** 下をどれだけぼかすか（0〜1。1 で [BACKDROP_BLUR]）。null ならぼかさない。 */
    var blurBelow: (() -> Float)? by mutableStateOf(null)

    /** 下の画面を読み上げから外し、押せなくするか。 */
    var modal: Boolean by mutableStateOf(true)

    /** モーダルでないとき、画面を押し始めた位置（画面の根からの座標）を受ける。 */
    var onPressOutside: ((Offset) -> Unit)? = null

    /** モーダルでないとき、指を動かさずに離した押し方の、押し始めた位置を受ける。 */
    var onTapOutside: ((Offset) -> Unit)? = null
}

private val LocalLayerHost = staticCompositionLocalOf<LayerHostState?> { null }

/**
 * Web の `backdrop-blur-[2px]`。CSS の blur は正規分布の標準偏差で、Compose の半径は Skia で
 * 標準偏差 = 0.57735 × 半径 + 0.5 にされるので、標準偏差が 2 になる半径にする。
 */
private val BACKDROP_BLUR = 2.6.dp

/**
 * アプリの画面 [content] と、その上に [Layer] が置いたものを描く。アプリの根で 1 回だけ置く。
 * モーダルな重ねたものの下は、読み上げから外す（Web の `aria-modal`）。下をぼかす [Layer] があれば、その下をぼかす
 * （Web の `backdrop-blur-[2px]`。後ろを暗くする色と一緒に、出てくるにつれて強める）。
 * 重ねたものは、画面の根と同じ所から描くので、`localToRoot` の座標で置ける。
 */
@Composable
fun LayerHost(modifier: Modifier = Modifier, state: LayerHostState = remember { LayerHostState() }, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayerHost provides state) {
        Box(
            modifier.pointerInput(state) {
                // 押した所の部品より先に見て、何も止めない（モーダルでないものは、外を押されたら閉じ、押した所もそのまま押させる）。
                // 指を離すまで見て、動かさずに離したら（ブラウザーの click）、それも知らせる。動かしたら（スクロール）知らせない。
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    state.pressed(down.position)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.any { it.id != down.id && it.pressed }) break
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            state.tapped(down.position)
                            break
                        }
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                    }
                }
            },
        ) {
            val layers = state.layers
            Box(Modifier.fillMaxSize().coveredBy(layers, 0)) { content() }
            layers.forEachIndexed { i, layer ->
                key(layer) {
                    Box(Modifier.fillMaxSize().coveredBy(layers, i + 1)) {
                        val locals = layer.locals
                        if (locals == null) {
                            layer.content()
                        } else {
                            CompositionLocalProvider(locals) { layer.content() }
                        }
                    }
                }
            }
        }
    }
}

/** [from] 番目から上にモーダルな重ねたものがあれば、読み上げから外し、ぼかすものがあればぼかす。 */
private fun Modifier.coveredBy(layers: List<LayerEntry>, from: Int): Modifier {
    val above = layers.drop(from)
    if (above.none { it.modal }) return this
    val blurs = above.mapNotNull { it.blurBelow }
    val blurred = if (blurs.isEmpty()) {
        this
    } else {
        graphicsLayer {
            // 描くときに読むので、ぼかしの量が変わっても、下の画面を組み直さない。
            val radius = BACKDROP_BLUR.toPx() * blurs.maxOf { it() }.coerceIn(0f, 1f)
            renderEffect = if (radius > 0f) BlurEffect(radius, radius, TileMode.Clamp) else null
            clip = true
        }
    }
    return blurred.clearAndSetSemantics { }
}

/**
 * [content] を、[LayerHost] の一番上に重ねて描く。この composable が画面から外れると、重ねたものも消える。
 * [content] は、呼んだ所と同じ CompositionLocal の値（色・文字など）で描く。[blurBelow] があれば、下をその量（0〜1）だけぼかす。
 *
 * [onPressOutside] か [onTapOutside] を渡すと、モーダルでないもの（Radix の `modal={false}`）にする。下の画面を読み上げから外さず、
 * 画面を押し始めるたびに [onPressOutside] を、指を動かさずに離したら [onTapOutside] を、押し始めた位置（画面の根からの座標）で呼ぶ。
 * [content] の部品が無い所は、下の画面の部品が押される。
 */
@Composable
fun Layer(
    blurBelow: (() -> Float)? = null,
    onPressOutside: ((Offset) -> Unit)? = null,
    onTapOutside: ((Offset) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val host = LocalLayerHost.current ?: error("Layer は LayerHost の中で使う")
    val entry = remember { LayerEntry() }
    val locals = currentCompositionLocalContext
    // 組み立てが終わってから渡す（組み立ての途中で、先に読まれた値を書き換えない）。
    SideEffect {
        entry.content = content
        entry.locals = locals
        entry.blurBelow = blurBelow
        entry.modal = onPressOutside == null && onTapOutside == null
        entry.onPressOutside = onPressOutside
        entry.onTapOutside = onTapOutside
    }
    DisposableEffect(host, entry) {
        host.layers.add(entry)
        onDispose { host.layers.remove(entry) }
    }
}
