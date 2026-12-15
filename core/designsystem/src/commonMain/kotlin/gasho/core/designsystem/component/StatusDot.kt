// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.icon.Lucide

/** 状態の点の直径（`size-2.5`）。 */
private val DOT = 10.dp

/** Tailwind の `animate-ping` の動き（1 秒ごとに、75% の所で 2 倍の大きさになって消える）。 */
private val PingEasing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

/**
 * 状態の点（Web の `components/status-badge.tsx` の `StatusDot`）。直径 [size]（既定は 10dp）の [color] の丸。[color] が null なら塗らない
 * （場所だけを取る）。札の中の点（`Badge` の `dot`、6dp）も、これで描く。
 * [ping] なら、Claude が作業中か答えを待っているあいだ、点から広がる波紋を出す（`animate-ping opacity-60`）。
 * 「動きを減らす」設定のときは、波紋を止める（Web の `motion-reduce:animate-none`。止めた波紋は点と重なって見えない）。
 */
@Composable
fun StatusDot(color: Color?, ping: Boolean, modifier: Modifier = Modifier, size: Dp = DOT) {
    Box(modifier.size(size)) {
        if (color == null) return@Box
        if (ping && !GashoTheme.reduceMotion) {
            val transition = rememberInfiniteTransition(label = "ping")
            val progress = transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    keyframes {
                        durationMillis = 1000
                        0f at 0 using PingEasing
                        1f at 750
                        1f at 1000
                    },
                    RepeatMode.Restart,
                ),
                label = "ping",
            )
            Box(
                Modifier
                    .size(size)
                    .graphicsLayer {
                        val p = progress.value
                        scaleX = 1f + p
                        scaleY = 1f + p
                        alpha = 0.6f * (1f - p)
                    }
                    .background(color, CircleShape),
            )
        }
        Box(Modifier.size(size).background(color, CircleShape))
    }
}

/** 読んでいない通知があるときの読み上げの名前（Web の `UNREAD`）。 */
const val UNREAD_LABEL = "読んでいない通知があります"

/** ベルの揺れ（Web の `SHAKE`: 0.5 秒で、-12°・10°・-8°・6°・-2° と揺れて戻る）。 */
private val ShakeAngles = listOf(0f, -12f, 10f, -8f, 6f, -2f, 0f)

/**
 * 状態の点の代わりに出すベル（Web の `StatusDot` の `unread`）。Claude の答えや質問を、まだ見ていないことを知らせる。
 * 点と同じ 10dp の場所に、少し大きい 14dp のベル（線の太さ 2.5、`amber-500`）を重ね、出たときに揺らす。
 */
@Composable
fun UnreadBell(modifier: Modifier = Modifier) {
    val reduceMotion = GashoTheme.reduceMotion
    val angle = remember { Animatable(0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) return@LaunchedEffect
        angle.animateTo(
            0f,
            keyframes {
                durationMillis = 500
                ShakeAngles.forEachIndexed { i, a -> a at (500 * i / (ShakeAngles.size - 1)) using FastOutSlowInEasing }
            },
        )
    }
    Box(
        modifier
            .size(DOT)
            .semantics {
                role = Role.Image
                contentDescription = UNREAD_LABEL
            },
    ) {
        Icon(
            icon = Lucide.BellStroke2_5,
            contentDescription = null,
            size = DOT + 4.dp,
            tint = GashoTheme.tailwind.amber500,
            // 10dp の箱より大きく描き、真ん中をそろえる（上下左右に 2dp はみ出す）。
            modifier = Modifier.wrapContentSize(Alignment.Center, unbounded = true).rotate(angle.value),
        )
    }
}
