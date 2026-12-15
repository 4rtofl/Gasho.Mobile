// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/** 2 つを同じ段に並べたときの縦の位置（Web の `items-start`・`items-center`・`items-end`・`items-baseline`）。 */
enum class WrapAlign { Top, Center, Bottom, Baseline }

/**
 * 2 つを、入れば同じ段の左右に、入らなければ上下に並べる（Web の `flex flex-wrap justify-between`）。入るかは、[first] の中身の幅
 * （[firstBasis] があればその幅。Web の `flex-1 basis-*` で、同じ段では残りの幅に広げる）と [gapX] と [second] の幅で決める。
 * 上下に並べたときは、あいだを [gapY] 空けて、どちらも左に置く。
 */
@Composable
fun WrapBetween(
    gapX: Dp,
    gapY: Dp,
    align: WrapAlign,
    modifier: Modifier = Modifier,
    firstBasis: Dp? = null,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit,
) {
    Layout(content = {
        Box { first() }
        Box { second() }
    }, modifier = modifier.fillMaxWidth()) { measurables, constraints ->
        val width = constraints.maxWidth
        val gx = gapX.roundToPx()
        val b = measurables[1].measure(Constraints(maxWidth = width))
        val wanted = firstBasis?.roundToPx() ?: measurables[0].maxIntrinsicWidth(constraints.maxHeight)
        val together = wanted + gx + b.width <= width
        val firstMax = if (together) width - gx - b.width else width
        val a = measurables[0].measure(Constraints(minWidth = if (firstBasis != null) firstMax else 0, maxWidth = firstMax))
        if (!together) {
            val gy = gapY.roundToPx()
            return@Layout layout(width, a.height + gy + b.height) {
                a.place(0, 0)
                b.place(0, a.height + gy)
            }
        }
        val height: Int
        val ay: Int
        val by: Int
        if (align == WrapAlign.Baseline) {
            val abase = a[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: a.height
            val bbase = b[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: b.height
            val base = maxOf(abase, bbase)
            ay = base - abase
            by = base - bbase
            height = maxOf(ay + a.height, by + b.height)
        } else {
            height = maxOf(a.height, b.height)
            fun y(h: Int) = when (align) {
                WrapAlign.Top -> 0
                WrapAlign.Center -> (height - h) / 2
                else -> height - h
            }
            ay = y(a.height)
            by = y(b.height)
        }
        layout(width, height) {
            a.place(0, ay)
            b.place(width - b.width, by)
        }
    }
}
