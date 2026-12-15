// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme

/** チェックの線を描く速さ（Web の `pathLength` の 0.28 秒、`ease [0.65, 0, 0.35, 1]`）。 */
private val DrawEasing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
private val SettleEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * チェックの四角（Web の `components/ui/draw-checkbox.tsx` の `DrawCheckbox`）。16dp の角の丸い四角で、入っていれば
 * `primary` の色に塗り、チェックの線を描く。入れたときだけ、線を描きながら少し大きくなって戻る（「動きを減らす」設定では動かさない）。
 * 押す所と読み上げは、この四角を置く行（メニューの項目など）が受け持つ。
 */
@Composable
fun Checkbox(checked: Boolean, modifier: Modifier = Modifier) {
    val colors = GashoTheme.colors
    val reduceMotion = GashoTheme.reduceMotion
    val shape = RoundedCornerShape(4.dp)
    // 開いたときに入っていたものは、もう描き終えている（Web の initial={false}）。
    val drawn = remember { Animatable(if (checked) 1f else 0f) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(checked, reduceMotion) {
        if (!checked) {
            drawn.snapTo(0f)
            return@LaunchedEffect
        }
        if (drawn.value == 1f) return@LaunchedEffect
        if (reduceMotion) {
            drawn.snapTo(1f)
            return@LaunchedEffect
        }
        scale.snapTo(0.9f)
        scale.animateTo(1f, keyframes { durationMillis = 320; 0.9f at 0 using SettleEasing; 1.04f at 160 using SettleEasing; 1f at 320 })
    }
    LaunchedEffect(checked, reduceMotion) {
        if (checked && !reduceMotion && drawn.value < 1f) drawn.animateTo(1f, tween(280, easing = DrawEasing))
    }
    Box(
        modifier
            .size(16.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .background(if (checked) colors.primary else colors.surfaceRaised, shape)
            .border(1.dp, if (checked) colors.primary else colors.border, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            val ink = colors.primaryForeground
            Canvas(Modifier.size(12.dp)) {
                // Web の SVG（16 の中の `M3.5 8.5 L6.5 11.5 L12.5 5`、線の太さ 2.4）を 12dp に縮めて描く。
                val unit = size.width / 16f
                val path = Path().apply {
                    moveTo(3.5f * unit, 8.5f * unit)
                    lineTo(6.5f * unit, 11.5f * unit)
                    lineTo(12.5f * unit, 5f * unit)
                }
                val measure = PathMeasure().apply { setPath(path, false) }
                val part = Path()
                measure.getSegment(0f, measure.length * drawn.value, part, true)
                drawPath(part, ink, style = Stroke(width = 2.4f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
