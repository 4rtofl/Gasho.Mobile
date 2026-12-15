// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp

/** Web の `#8881`。 */
private val CHECKER = Color(0x11888888)

/**
 * 画像の後ろに、透けている所が分かる市松模様を描く（Web の `bg-[image:repeating-conic-gradient(#8881_0%_25%,transparent_0%_50%)]
 * bg-[length:16px_16px]`: 16dp の四角の右上と左下を [color] で塗る）。
 */
fun Modifier.checkers(color: Color = CHECKER): Modifier = drawBehind {
    val cell = 8.dp.toPx()
    clipRect {
        var row = 0
        var y = 0f
        while (y < size.height) {
            var col = 0
            var x = 0f
            while (x < size.width) {
                if ((row + col) % 2 == 1) drawRect(color, Offset(x, y), Size(cell, cell))
                x += cell
                col++
            }
            y += cell
            row++
        }
    }
}
