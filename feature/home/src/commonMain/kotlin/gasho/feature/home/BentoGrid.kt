// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/** タイルの大きさ（plugin-sdk の `TileSize`）。 */
enum class TileSize { Stat, Small, Medium, Large }

/** タイルが取る列と行の数。 */
data class TileSpan(val columns: Int, val rows: Int = 1)

/** 格子の中の場所（左上の行と列）。 */
data class GridCell(val row: Int, val column: Int)

/**
 * ホームの幅で決まる列の数（Web の `TILE_COLUMNS`）: 1 列 210dp と間 16dp が入るだけ並べ、少なくとも 2 列にする。
 * 幅はホームの余白の内側（Web のコンテナクエリ `@container/home` が測る幅）。
 */
fun tileColumns(width: Dp): Int = when {
    width >= 1114.dp -> 5
    width >= 888.dp -> 4
    width >= 662.dp -> 3
    else -> 2
}

/**
 * タイルが取る列と行（Web の `TILE_SPANS` と `TALL`）。2 列のときは、数のタイルが 1 列、ほかは 2 列を取る。
 * 3 列からは、小さいタイルが 1 列、中くらいが 2 列、大きいタイルが横の通知の 1 列を残した全部を取り、[tall] のタイルは 2 行を取る。
 */
fun tileSpan(size: TileSize, tall: Boolean, columns: Int): TileSpan {
    val cols = when (size) {
        TileSize.Stat -> 1
        TileSize.Small -> if (columns >= 3) 1 else 2
        TileSize.Medium -> 2
        TileSize.Large -> when {
            columns >= 5 -> 4
            columns >= 4 -> 3
            else -> 2
        }
    }
    return TileSpan(cols, if (tall && columns >= 3) 2 else 1)
}

/**
 * タイルを、CSS grid の自動の置き方（`grid-auto-flow: row`、詰めない）と同じに置く。左上から順に、置ける最初の場所に置き、
 * 次のタイルはその右から探す（前の空きには戻らない）。
 */
fun placeTiles(spans: List<TileSpan>, columns: Int): List<GridCell> {
    val taken = mutableSetOf<Pair<Int, Int>>()
    var row = 0
    var column = 0
    return spans.map { span ->
        val width = span.columns.coerceAtMost(columns)
        while (true) {
            if (column + width > columns) {
                row++
                column = 0
                continue
            }
            val free = (row until row + span.rows).all { r -> (column until column + width).all { c -> (r to c) !in taken } }
            if (free) break
            column++
        }
        for (r in row until row + span.rows) for (c in column until column + width) taken += r to c
        GridCell(row, column).also { column += width }
    }
}

/**
 * タイルの格子（Web の `grid gap-3`）での、タイルの場所と大きさ。[spans] の順に [placeTiles] で置き、行の高さは、その行だけに入るタイルの
 * 高さ（[natural]: タイルの番号と幅から）の最大にする。2 行を取るタイルが 2 行より高ければ、足りない分を 2 行に分けて足す。
 * タイルは置いた場所いっぱいに広げる（CSS の `stretch`）。長さは px。
 */
internal fun bentoPlaces(spans: List<TileSpan>, columns: Int, gap: Int, width: Int, natural: (index: Int, width: Int) -> Int): BentoPlaces {
    val columnWidth = (width - gap * (columns - 1)).toFloat() / columns
    val cells = placeTiles(spans, columns)
    fun spanWidth(i: Int): Int {
        val c = spans[i].columns.coerceAtMost(columns)
        return (columnWidth * c + gap * (c - 1)).roundToInt()
    }
    val rowCount = cells.indices.maxOfOrNull { cells[it].row + spans[it].rows } ?: 0
    val rowHeights = IntArray(rowCount)
    val heights = IntArray(spans.size) { natural(it, spanWidth(it)) }
    for (i in spans.indices) if (spans[i].rows == 1) rowHeights[cells[i].row] = max(rowHeights[cells[i].row], heights[i])
    for (i in spans.indices) {
        val span = spans[i]
        if (span.rows == 1) continue
        val rows = cells[i].row until cells[i].row + span.rows
        val have = rows.sumOf { rowHeights[it] } + gap * (span.rows - 1)
        val extra = heights[i] - have
        if (extra > 0) for ((k, r) in rows.withIndex()) rowHeights[r] += extra / span.rows + if (k < extra % span.rows) 1 else 0
    }
    val rowTops = IntArray(rowCount)
    for (r in 1 until rowCount) rowTops[r] = rowTops[r - 1] + rowHeights[r - 1] + gap
    val rects = spans.indices.map { i ->
        val rows = cells[i].row until cells[i].row + spans[i].rows
        val left = (columnWidth * cells[i].column + gap * cells[i].column).roundToInt()
        val top = rowTops[cells[i].row]
        IntRect(left, top, left + spanWidth(i), top + rows.sumOf { rowHeights[it] } + gap * (spans[i].rows - 1))
    }
    return BentoPlaces(rects, if (rowCount == 0) 0 else rowTops[rowCount - 1] + rowHeights[rowCount - 1])
}

/** [bentoPlaces] の答え: タイルごとの場所（格子の左上から、px）と、格子の高さ。 */
internal class BentoPlaces(val rects: List<IntRect>, val height: Int)

/**
 * ドラッグしているタイルの行き先（Web の `lib/sortable.ts` の `gridIndex`）。指の下のタイルの前半（左半分。格子の幅いっぱいのタイルは
 * 上半分）なら、その前に、後半なら後ろに入れる。自分の場所の上なら元の場所。タイルの間と空いたマスの上なら null（並びを変えない）。
 *
 * [rects] は動かし始めたときのタイルの場所（[from] の自分を含む）で、今の場所では決めない。大きさの違うタイルは、並びが変わると
 * 動く量が違い、今の場所で決めると、指を止めていても 2 つの並びを行き来することがある。
 */
internal fun gridIndex(rects: List<Rect>, from: Int, p: Offset, gridWidth: Float): Int? {
    val over = rects.indexOfFirst { p.x >= it.left && p.x < it.right && p.y >= it.top && p.y < it.bottom }
    if (over < 0) return null
    if (over == from) return from
    val r = rects[over]
    val after = if (r.width >= gridWidth - 1) p.y >= r.top + r.height / 2 else p.x >= r.left + r.width / 2
    // 動かしているタイルを抜いたあとの、そのタイルの場所。
    val at = if (over > from) over - 1 else over
    return if (after) at + 1 else at
}
