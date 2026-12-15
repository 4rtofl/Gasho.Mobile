// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.cssBorder

/**
 * 枠で囲み、行のあいだに線を引いた一覧（Web の `divide-y divide-border overflow-hidden rounded-xl border border-border`）。
 * [row] で 1 行ずつ描く。
 */
@Composable
fun <T> BorderedList(items: List<T>, modifier: Modifier = Modifier, row: @Composable (T) -> Unit) {
    val shape = RoundedCornerShape(Radius.xl)
    val line = GashoTheme.colors.border
    Column(modifier.fillMaxWidth().cssBorder(line, shape).clip(shape)) {
        items.forEachIndexed { i, item ->
            // 線は、行の上の 1px を使う（`divide-y` の `border-top`）。
            Box(
                Modifier
                    .fillMaxWidth()
                    .drawBehind { if (i > 0) drawLine(line, Offset(0f, 0.5.dp.toPx()), Offset(size.width, 0.5.dp.toPx()), strokeWidth = 1.dp.toPx()) }
                    .padding(top = if (i > 0) 1.dp else 0.dp),
            ) { row(item) }
        }
    }
}

/** 右端の [width] を、だんだん透かして消す（Web の `mask-image: linear-gradient(to right, black calc(100% - <幅>), transparent)`）。 */
fun Modifier.fadeEnd(width: Dp): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val from = ((size.width - width.toPx()) / size.width).coerceIn(0f, 1f)
    drawRect(Brush.horizontalGradient(0f to Color.Black, from to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
}
