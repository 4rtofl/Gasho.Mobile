// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.graph

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.fadeEnd
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.ring

// Web の `components/commit-graph.tsx` の写し（Gasho.Web de26cba）。1 行に 1 つの commit を新しい順に並べ、線を描く。
// ブランチの名前と件名は切らずに 1 行で出し、行ごとに横にスクロールする（スクロールバーは出さない）。右の端は、続きがあると
// 分かるように透かす。パネルが狭いので、書いた人と commit の番号は件名のあとに続ける（Web の `@md`・`@3xl` より狭い幅）。

private val LANE = 14.dp
private val ROW = 32.dp
private val PAD = 4.dp

/** 線の色（線の番号の順に、使い切ったら初めから）。 */
@Composable
private fun laneColor(lane: Int): Color = GashoTheme.chart.graphLanes.let { it[lane % it.size] }

/** commit の履歴（`CommitGraph`）。 */
@Composable
internal fun CommitGraph(commits: List<CommitUi>, layout: GraphLayout) {
    val lanesWidth = PAD * 2 + LANE * layout.width
    val style = GashoTheme.type.xs.copy(fontSize = 13.sp, lineHeight = 1.5.em)
    val muted = GashoTheme.colors.mutedForeground
    Column(Modifier.fillMaxWidth().semantics { contentDescription = "コミットの履歴" }) {
        commits.forEachIndexed { i, c ->
            val row = layout.rows.getOrNull(i) ?: return@forEachIndexed
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(ROW)
                    .then(if (c.head) Modifier.background(GashoTheme.tailwind.emerald500.copy(alpha = 0.07f)) else Modifier)
                    .padding(end = Space.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Lanes(row, lanesWidth, c.head, c.merge)
                Box(Modifier.weight(1f).fadeEnd(Space.s6).horizontalScroll(rememberScrollState())) {
                    Row(
                        Modifier.padding(start = Space.s1, end = Space.s6),
                        horizontalArrangement = Arrangement.spacedBy(Space.s1_5),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        c.refs.forEach { RefBadge(it) }
                        Text(c.subject, style = style, maxLines = 1)
                        Text(c.author, Modifier.padding(start = Space.s2), style = GashoTheme.type.xs, color = muted, maxLines = 1)
                        ShortHash(c)
                    }
                }
                Text(c.time, Modifier.width(64.dp), style = GashoTheme.type.xs, color = muted, textAlign = TextAlign.End, maxLines = 1)
            }
        }
    }
}

/** 1 行の線と点（`Lanes`）。今の commit の点は大きくして輪で囲み、マージの点は中を抜く。 */
@Composable
private fun Lanes(row: GraphRow, width: Dp, head: Boolean, merge: Boolean) {
    val colors = (0..maxOf(row.col, row.through.maxOrNull() ?: 0, row.into.maxOrNull() ?: 0, row.out.maxOrNull() ?: 0)).map { laneColor(it) }
    val background = GashoTheme.colors.background
    Canvas(Modifier.size(width, ROW)) {
        val lane = LANE.toPx()
        val pad = PAD.toPx()
        val h = size.height
        val mid = h / 2
        fun x(l: Int) = pad + lane / 2 + l * lane
        val col = x(row.col)
        val stroke = 2.dp.toPx()
        fun line(l: Int, from: Offset, to: Offset) = drawLine(colors[l], from, to, stroke, StrokeCap.Round)
        fun curve(l: Int, from: Offset, c1: Offset, c2: Offset, to: Offset) {
            val path = Path().apply {
                moveTo(from.x, from.y)
                cubicTo(c1.x, c1.y, c2.x, c2.y, to.x, to.y)
            }
            drawPath(path, colors[l], style = Stroke(stroke, cap = StrokeCap.Round))
        }
        for (i in row.through) line(i, Offset(x(i), 0f), Offset(x(i), h))
        for (i in row.into) {
            if (i == row.col) line(i, Offset(col, 0f), Offset(col, mid)) else curve(i, Offset(x(i), 0f), Offset(x(i), mid), Offset(col, 0f), Offset(col, mid))
        }
        for (k in row.out) {
            if (k == row.col) line(k, Offset(col, mid), Offset(col, h)) else curve(k, Offset(col, mid), Offset(col, h), Offset(x(k), mid), Offset(x(k), h))
        }
        dot(Offset(col, mid), colors[row.col], background, head, merge)
    }
}

private fun DrawScope.dot(center: Offset, color: Color, background: Color, head: Boolean, merge: Boolean) {
    if (head) drawCircle(color, 7.5.dp.toPx(), center, alpha = 0.6f, style = Stroke(1.5.dp.toPx()))
    val r = (if (head) 5 else 4).dp.toPx()
    if (merge) {
        drawCircle(background, r, center)
        drawCircle(color, r, center, style = Stroke(2.dp.toPx()))
    } else {
        drawCircle(color, r, center)
    }
}

/** ブランチ・タグの札（`RefBadge`: `rounded-md px-1.5 py-px font-mono text-[11px] font-medium ring-1`）。 */
@Composable
private fun RefBadge(r: RefUi) {
    val tw = GashoTheme.tailwind
    val (fill, text, edge) = when (r.tone) {
        RefTone.Head -> Triple(tw.emerald500, tw.emerald950, tw.emerald400)
        RefTone.Local -> Triple(tw.emerald500.copy(alpha = 0.1f), tw.emerald300, tw.emerald500.copy(alpha = 0.3f))
        RefTone.Remote -> Triple(tw.sky500.copy(alpha = 0.1f), tw.sky300, tw.sky500.copy(alpha = 0.25f))
        RefTone.Tag -> Triple(tw.amber500.copy(alpha = 0.1f), tw.amber300, tw.amber500.copy(alpha = 0.25f))
    }
    Row(
        Modifier
            .ring(edge, Radius.md)
            .background(fill, RoundedCornerShape(Radius.md))
            .padding(horizontal = 6.dp, vertical = 1.dp)
            .semantics { contentDescription = r.title },
        horizontalArrangement = Arrangement.spacedBy(Space.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (r.tone == RefTone.Tag) Icon(Lucide.Tag, contentDescription = null, size = 12.dp, tint = text)
        Text(r.label, style = GashoTheme.type.xs.medium.copy(fontFamily = GashoTheme.type.mono, fontSize = 11.sp), color = text, maxLines = 1)
        if (r.onRemote) Icon(Lucide.Cloud, contentDescription = "リモートと同じ", size = 12.dp, tint = text, modifier = Modifier.alpha(0.8f))
    }
}

/** commit の番号の 7 字（`ShortHash`）。GitHub のリポジトリなら、押すと GitHub で commit を開く。 */
@Composable
private fun ShortHash(c: CommitUi) {
    val uri = LocalUriHandler.current
    val url = c.url
    Text(
        c.short,
        if (url != null) Modifier.tappable { uri.openUri(url) }.semantics { contentDescription = "GitHub でコミットを開く: ${c.short}" } else Modifier,
        style = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono),
        color = GashoTheme.colors.mutedForeground,
        maxLines = 1,
    )
}
