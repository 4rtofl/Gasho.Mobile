// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.markdown

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.cssBorder
import kotlin.math.roundToInt

/** 表の各行の下端と、表の幅（描くときに使う）。 */
private class TableGeometry {
    var rowBottoms = IntArray(0)
    var width = 0
}

/**
 * Markdown の表（`my-3 overflow-x-auto rounded-lg border` の中の `w-full text-[13px]`。見出しは `bg-surface-raised` と
 * `font-medium whitespace-nowrap`、セルは `px-2.5 py-1.5 align-top`、行の下に線）。列の幅は CSS の表と同じく中身から決め、
 * 枠より広いときは表を横に動かして読む。
 */
@Composable
fun MarkdownTable(table: MdBlock.Table, color: Color) {
    val colors = GashoTheme.colors
    val scale = LocalChatScale.current
    val style = GashoTheme.type.sm.copy(fontSize = 13.sp, lineHeight = 13.sp * 1.625f).scaled(scale)
    val head = style.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
    val columns = table.header.size
    val geometry = remember { TableGeometry() }
    var offset by remember { mutableFloatStateOf(0f) }
    val limit = remember { IntArray(1) }
    val scroll = rememberScrollableState { delta ->
        val next = (offset - delta).coerceIn(0f, limit[0].toFloat())
        val used = offset - next
        offset = next
        used
    }
    val headBg = colors.surfaceRaised
    val headLine = colors.border
    val rowLine = colors.border.copy(alpha = colors.border.alpha * 0.6f)
    val shape = RoundedCornerShape(10.dp)
    Box(Modifier.fillMaxWidth().cssBorder(colors.border, shape).clip(shape)) {
        Layout(
            content = {
                for ((i, cell) in table.header.withIndex()) Cell(cell, head, color, table.aligns[i], nowrap = true)
                for (row in table.rows) for ((i, cell) in row.withIndex()) Cell(cell, style, color, table.aligns[i], nowrap = false)
            },
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .scrollable(scroll, Orientation.Horizontal, reverseDirection = true)
                .drawBehind {
                    val bottoms = geometry.rowBottoms
                    if (bottoms.isEmpty()) return@drawBehind
                    val w = geometry.width.toFloat()
                    val x = -offset
                    val px = 1.dp.toPx()
                    drawRect(headBg, Offset(x, 0f), Size(w, bottoms[0].toFloat()))
                    bottoms.forEachIndexed { r, bottom ->
                        drawRect(if (r == 0) headLine else rowLine, Offset(x, bottom - px), Size(w, px))
                    }
                },
        ) { measurables, constraints ->
            val rowCount = 1 + table.rows.size
            val pad = (20.dp).roundToPx()
            val mins = IntArray(columns)
            val maxes = IntArray(columns)
            measurables.forEachIndexed { k, m ->
                val c = k % columns
                val maxW = m.maxIntrinsicWidth(Constraints.Infinity) + pad
                // 見出しは折り返さないので、いちばん狭くても文字の幅。
                val minW = if (k < columns) maxW else m.minIntrinsicWidth(Constraints.Infinity) + pad
                mins[c] = maxOf(mins[c], minW)
                maxes[c] = maxOf(maxes[c], maxW)
            }
            val available = if (constraints.hasBoundedWidth) constraints.maxWidth else maxes.sum()
            val widths = columnWidths(mins, maxes, available)
            val tableWidth = widths.sum()
            val placeables = measurables.mapIndexed { k, m -> m.measure(Constraints.fixedWidth(widths[k % columns])) }
            val heights = IntArray(rowCount) { r -> (0 until columns).maxOfOrNull { c -> placeables[r * columns + c].height } ?: 0 }
            val bottoms = IntArray(rowCount)
            var y = 0
            for (r in 0 until rowCount) {
                y += heights[r]
                bottoms[r] = y
            }
            geometry.rowBottoms = bottoms
            geometry.width = tableWidth
            val shown = minOf(tableWidth, available).coerceAtLeast(constraints.minWidth)
            limit[0] = (tableWidth - shown).coerceAtLeast(0)
            layout(shown, y) {
                val dx = -offset.coerceIn(0f, limit[0].toFloat()).roundToInt()
                var top = 0
                for (r in 0 until rowCount) {
                    var left = dx
                    for (c in 0 until columns) {
                        placeables[r * columns + c].place(left, top)
                        left += widths[c]
                    }
                    top += heights[r]
                }
            }
        }
    }
}

/**
 * 列の幅（CSS の `table-layout: auto` と `width: 100%` のおおよそ）。どの列も折り返さずに入るなら、余りを中身の幅の割合で
 * 分ける。入らなければ、いちばん狭い幅に、折り返さない幅との差の割合で足す。いちばん狭い幅でも入らなければ、表を広くする。
 */
internal fun columnWidths(mins: IntArray, maxes: IntArray, available: Int): IntArray {
    val maxSum = maxes.sum()
    val minSum = mins.sum()
    if (maxSum <= 0) return IntArray(maxes.size)
    if (maxSum <= available) {
        val extra = available - maxSum
        val out = IntArray(maxes.size) { maxes[it] + (extra.toLong() * maxes[it] / maxSum).toInt() }
        out[out.lastIndex] += available - out.sum()
        return out
    }
    if (minSum >= available) return mins.copyOf()
    val spread = (maxSum - minSum).coerceAtLeast(1)
    val extra = available - minSum
    val out = IntArray(mins.size) { mins[it] + (extra.toLong() * (maxes[it] - mins[it]) / spread).toInt() }
    out[out.lastIndex] += available - out.sum()
    return out
}

@Composable
private fun Cell(inlines: List<MdInline>, style: TextStyle, color: Color, align: MdAlign, nowrap: Boolean) {
    val textAlign = when (align) {
        MdAlign.Center -> TextAlign.Center
        MdAlign.Right -> TextAlign.Right
        else -> TextAlign.Left
    }
    Box(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
        if (nowrap) {
            androidx.compose.foundation.text.BasicText(
                plainText(inlines),
                Modifier.fillMaxWidth(),
                style = style.copy(color = color, textAlign = textAlign),
                softWrap = false,
            )
        } else {
            InlineText(inlines, style.copy(textAlign = textAlign), color, Modifier.fillMaxWidth())
        }
    }
}
