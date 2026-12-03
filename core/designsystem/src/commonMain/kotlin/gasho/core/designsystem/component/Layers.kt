package gasho.core.designsystem.component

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
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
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
}

internal class LayerEntry {
    var content: @Composable () -> Unit by mutableStateOf({})
    var locals: CompositionLocalContext? by mutableStateOf(null)

    /** 下をどれだけぼかすか（0〜1。1 で [BACKDROP_BLUR]）。null ならぼかさない。 */
    var blurBelow: (() -> Float)? by mutableStateOf(null)
}

private val LocalLayerHost = staticCompositionLocalOf<LayerHostState?> { null }

/**
 * Web の `backdrop-blur-[2px]`。CSS の blur は正規分布の標準偏差で、Compose の半径は Skia で
 * 標準偏差 = 0.57735 × 半径 + 0.5 にされるので、標準偏差が 2 になる半径にする。
 */
private val BACKDROP_BLUR = 2.6.dp

/**
 * アプリの画面 [content] と、その上に [Layer] が置いたものを描く。アプリの根で 1 回だけ置く。
 * 重ねたものの下は、読み上げから外す（Web の `aria-modal`）。下をぼかす [Layer] があれば、その下をぼかす
 * （Web の `backdrop-blur-[2px]`。後ろを暗くする色と一緒に、出てくるにつれて強める）。
 * 重ねたものは、画面の根と同じ所から描くので、`localToRoot` の座標で置ける。
 */
@Composable
fun LayerHost(modifier: Modifier = Modifier, state: LayerHostState = remember { LayerHostState() }, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayerHost provides state) {
        Box(modifier) {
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

/** [from] 番目から上に重ねたものがあれば、読み上げから外し、ぼかすものがあればぼかす。 */
private fun Modifier.coveredBy(layers: List<LayerEntry>, from: Int): Modifier {
    val above = layers.drop(from)
    if (above.isEmpty()) return this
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
 */
@Composable
fun Layer(blurBelow: (() -> Float)? = null, content: @Composable () -> Unit) {
    val host = LocalLayerHost.current ?: error("Layer は LayerHost の中で使う")
    val entry = remember { LayerEntry() }
    val locals = currentCompositionLocalContext
    // 組み立てが終わってから渡す（組み立ての途中で、先に読まれた値を書き換えない）。
    SideEffect {
        entry.content = content
        entry.locals = locals
        entry.blurBelow = blurBelow
    }
    DisposableEffect(host, entry) {
        host.layers.add(entry)
        onDispose { host.layers.remove(entry) }
    }
}
