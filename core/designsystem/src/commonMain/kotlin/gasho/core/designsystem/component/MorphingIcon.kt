// SPDX-FileCopyrightText: 2026 4rtofl
// SPDX-FileCopyrightText: 2026 Suraj Maurya
//
// SPDX-License-Identifier: MIT
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme

/** Web の framer-motion の `ease: [0.4, 0, 0.2, 1]`。 */
private val EASE = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/**
 * 1 つの所に 2 つの絵を重ね、[active] のあいだ [from] を [to] に変える（Web の `components/ui/morphing-icon.tsx`、
 * EasyUI の Morphing Icon）。消える絵は小さくなりながら回って薄れ、出る絵は逆から戻る（0.3 秒）。動きを減らす設定では
 * すぐ入れ替える。絵は読み上げない（持つボタンが、何をするかを名乗る）。
 */
@Composable
fun MorphingIcon(from: ImageVector, to: ImageVector, active: Boolean, tint: Color, modifier: Modifier = Modifier, size: Dp = 16.dp) {
    val p by animateFloatAsState(
        if (active) 1f else 0f,
        if (GashoTheme.reduceMotion) snap() else tween(300, easing = EASE),
        label = "morph",
    )
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Icon(
            from,
            contentDescription = null,
            size = size,
            tint = tint,
            modifier = Modifier.graphicsLayer {
                alpha = 1f - p
                val s = 1f - 0.35f * p
                scaleX = s
                scaleY = s
                rotationZ = -90f * p
            },
        )
        Icon(
            to,
            contentDescription = null,
            size = size,
            tint = tint,
            modifier = Modifier.graphicsLayer {
                alpha = p
                val s = 0.65f + 0.35f * p
                scaleX = s
                scaleY = s
                rotationZ = 90f * (1f - p)
            },
        )
    }
}
