// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.icon.Lucide

/**
 * 回る輪（lucide の `LoaderCircle` と Tailwind の `animate-spin`: 1 秒で 1 回転）。読み込み・起動・削除を待つあいだに出す。
 * 「動きを減らす」設定では回さない（Web の `motion-reduce:animate-none`）。[contentDescription] が null なら読み上げで飛ばす。
 */
@Composable
fun Spinner(size: Dp, tint: Color, modifier: Modifier = Modifier, contentDescription: String? = null) =
    SpinningIcon(Lucide.LoaderCircle, size, tint, modifier, contentDescription)

/** [icon] を [Spinner] と同じに回す（再読み込みのボタンの `RefreshCw` に `animate-spin` を付けたもの）。 */
@Composable
fun SpinningIcon(icon: ImageVector, size: Dp, tint: Color, modifier: Modifier = Modifier, contentDescription: String? = null) {
    if (GashoTheme.reduceMotion) {
        Icon(icon, contentDescription, modifier, size = size, tint = tint)
        return
    }
    val turn = rememberInfiniteTransition(label = "spin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1_000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin",
    )
    Icon(icon, contentDescription, modifier.graphicsLayer { rotationZ = turn.value }, size = size, tint = tint)
}
