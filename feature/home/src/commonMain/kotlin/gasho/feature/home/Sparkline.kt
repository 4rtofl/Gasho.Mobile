// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import kotlin.math.sqrt

/** 3 次ベジェ曲線の 1 区間（前の点から [end] まで、制御点 [c1]・[c2]）。 */
internal data class Cubic(val c1: Offset, val c2: Offset, val end: Offset)

/**
 * 点を通る、行き過ぎない滑らかな曲線（Web の `stat-card.tsx` の `monotonePath`、単調な 3 次エルミート補間）。
 * 隣の点より上や下に膨らまないので、値が 0 の所で線が 0 より下に出ない。区間ごとの曲線を返す（点が 1 つなら空）。
 */
internal fun monotoneCurve(p: List<Offset>): List<Cubic> {
    val n = p.size
    if (n < 2) return emptyList()
    val dx = FloatArray(n - 1) { p[it + 1].x - p[it].x }
    val m = FloatArray(n - 1) { (p[it + 1].y - p[it].y) / (if (dx[it] == 0f) 1e-9f else dx[it]) }
    val t = FloatArray(n)
    t[0] = m[0]
    t[n - 1] = m[n - 2]
    for (i in 1 until n - 1) t[i] = if (m[i - 1] * m[i] <= 0f) 0f else (m[i - 1] + m[i]) / 2f
    for (i in 0 until n - 1) {
        if (m[i] == 0f) {
            t[i] = 0f
            t[i + 1] = 0f
        } else {
            val a = t[i] / m[i]
            val b = t[i + 1] / m[i]
            val s = a * a + b * b
            if (s > 9f) {
                val k = 3f / sqrt(s)
                t[i] = k * a * m[i]
                t[i + 1] = k * b * m[i]
            }
        }
    }
    return List(n - 1) { i ->
        val h = dx[i] / 3f
        Cubic(
            c1 = Offset(p[i].x + h, p[i].y + t[i] * h),
            c2 = Offset(p[i + 1].x - h, p[i + 1].y - t[i + 1] * h),
            end = p[i + 1],
        )
    }
}

/** [monotoneCurve] の線（`M` と `C`）。 */
internal fun monotonePath(points: List<Offset>): Path = Path().apply {
    val first = points.firstOrNull() ?: return@apply
    moveTo(first.x, first.y)
    for (c in monotoneCurve(points)) cubicTo(c.c1.x, c.c1.y, c.c2.x, c.c2.y, c.end.x, c.end.y)
}

/** 線の下を塗る形: 線の終わりから下の辺へ下り、始めの下へ戻って閉じる（Web の `area`）。 */
internal fun areaPath(points: List<Offset>, bottom: Float): Path = monotonePath(points).apply {
    if (points.size < 2) return@apply
    lineTo(points.last().x, bottom)
    lineTo(points.first().x, bottom)
    close()
}

/**
 * 線のグラフの点の位置（Web の `pts`）。幅 [width] に等しい間で並べ、高さ [height] の上 [padTop]・下 [padBottom] を空けて、
 * いちばん小さい値を下、いちばん大きい値を上にする。値がみな同じなら、下に並べる。
 */
internal fun sparkPoints(trend: List<Double>, width: Float, height: Float, padTop: Float, padBottom: Float): List<Offset> {
    if (trend.isEmpty()) return emptyList()
    val min = trend.min()
    val span = (trend.max() - min).takeIf { it != 0.0 } ?: 1.0
    val step = if (trend.size > 1) width / (trend.size - 1) else 0f
    return trend.mapIndexed { i, v ->
        Offset(i * step, padTop + (1f - ((v - min) / span).toFloat()) * (height - padTop - padBottom))
    }
}
