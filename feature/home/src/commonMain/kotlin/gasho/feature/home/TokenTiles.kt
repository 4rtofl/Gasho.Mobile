// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.tabularNums
import gasho.core.state.format.compactNumber
import kotlin.math.max

/** トークンの種類の色（Web の `TOKEN_KINDS` の `color`）。 */
@Composable
private fun TokenKind.color(): Color = when (this) {
    TokenKind.Input -> GashoTheme.chart.tokenInput
    TokenKind.Output -> GashoTheme.chart.tokenOutput
    TokenKind.CacheWrite -> GashoTheme.chart.tokenCacheWrite
    TokenKind.CacheRead -> GashoTheme.chart.tokenCacheRead
}

/**
 * 過去 24 時間のトークンの内訳（Web の `TokenBreakdown`）: 種類ごとの割合の細い棒と、種類ごとの量と割合、セッションごとの量の棒（多い順に 5 件）。
 * タイルの中が 576dp 以上なら、種類とセッションを左右に並べる（`@xl:grid-cols-2`）。
 */
@Composable
internal fun TokenBreakdown(tokens: TokenTile) {
    if (tokens.total == 0L) {
        Text("過去24時間に使ったトークンはありません。", style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground)
        return
    }
    // `grid grid-cols-1 gap-5 @xl:grid-cols-2`: 幅で並べ方を決める（タイルの高さを聞かれたときも同じ並べ方で答える）。
    Layout(
        content = {
            Kinds(tokens)
            Sessions(tokens)
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val gap = Space.s5.roundToPx()
        val width = constraints.maxWidth
        if (width >= 576.dp.roundToPx()) {
            val half = (width - gap) / 2
            val placeables = measurables.map { it.measure(Constraints(minWidth = half, maxWidth = half)) }
            layout(width, placeables.maxOf { it.height }) {
                placeables[0].place(0, 0)
                placeables[1].place(half + gap, 0)
            }
        } else {
            val placeables = measurables.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
            layout(width, placeables[0].height + gap + placeables[1].height) {
                placeables[0].place(0, 0)
                placeables[1].place(0, placeables[0].height + gap)
            }
        }
    }
}

/** 種類ごと（`space-y-3`）: 全体を種類で分けた棒（間に地の色を 2dp 空ける。文字は載せない）、種類ごとの行、キャッシュの説明。 */
@Composable
private fun Kinds(tokens: TokenTile, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        Row(
            Modifier.fillMaxWidth().height(Space.s2).clip(CircleShape).clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            for (k in tokens.kinds) if (k.value > 0) Box(Modifier.weight(k.value.toFloat()).fillMaxHeight().background(k.kind.color()))
        }
        Column(verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
            for (k in tokens.kinds) {
                Row(
                    Modifier.semantics(mergeDescendants = true) { },
                    horizontalArrangement = Arrangement.spacedBy(Space.s2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(Space.s2).background(k.kind.color(), CircleShape))
                    Text(
                        k.kind.label,
                        modifier = Modifier.weight(1f),
                        style = GashoTheme.type.xs,
                        color = GashoTheme.colors.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(k.amount, style = GashoTheme.type.xs.tabularNums, color = GashoTheme.colors.foreground, maxLines = 1)
                    Text(
                        k.share,
                        modifier = Modifier.width(Space.s16),
                        style = GashoTheme.type.xs.tabularNums,
                        color = GashoTheme.colors.mutedForeground,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                    )
                }
            }
        }
        Text(
            "キャッシュからの読み込みは、それまでの会話を毎回読み直した分です。",
            style = textOf(11.sp, lineHeight = 1.625f),
            color = GashoTheme.colors.mutedForeground,
        )
    }
}

/** セッションごと（`space-y-2`）: 名前と量、その下に、いちばん多いセッションを 100% とした棒（始まりは角張り、終わりは丸い）。 */
@Composable
private fun Sessions(tokens: TokenTile, modifier: Modifier = Modifier) {
    val max = tokens.sessions.firstOrNull()?.total ?: 0L
    val endRound = RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)
    Column(
        modifier.semantics { contentDescription = "セッションごとのトークン" },
        verticalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        for (t in tokens.sessions.take(5)) {
            Column(Modifier.semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(Space.s1)) {
                // `flex items-baseline justify-between gap-2`
                Row(Modifier.fillMaxWidth(), horizontalArrangement = SpaceBetweenWithGap(Space.s2)) {
                    Text(
                        t.label,
                        modifier = Modifier.weight(1f, fill = false).alignByBaseline(),
                        style = GashoTheme.type.xs,
                        color = GashoTheme.colors.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(t.amount, modifier = Modifier.alignByBaseline(), style = GashoTheme.type.xs.tabularNums, color = GashoTheme.colors.foreground)
                }
                val fraction = if (max > 0) max(2.0, t.total.toDouble() / max * 100) / 100 else 0.0
                Box(Modifier.fillMaxWidth().height(Space.s2).background(GashoTheme.tailwind.white.copy(alpha = 0.04f), endRound)) {
                    Box(Modifier.fillMaxWidth(fraction.toFloat()).fillMaxHeight().background(GashoTheme.chart.blue, endRound))
                }
            }
        }
    }
}

/** 1 年の日ごとのトークン（Web の `TokenHeatmap`）。答えを待つ間・送る gasho-daemon が無いとき・まだ使っていないときは、その文を出す。 */
@Composable
internal fun TokenHeatmap(state: TokenHeatmapState) {
    val muted = GashoTheme.colors.mutedForeground
    when (state) {
        TokenHeatmapState.Loading -> Text("読み込んでいます…", style = GashoTheme.type.sm, color = muted)
        TokenHeatmapState.NotReported -> Text(
            "日ごとのトークン数を送る gasho-daemon がありません。gasho-daemon を更新すると、ここに出ます。",
            style = GashoTheme.type.sm,
            color = muted,
        )
        TokenHeatmapState.Empty -> Text(
            "まだトークンの使用量はありません。Gasho から起動したセッションで使うと、ここに日ごとの量が出ます。",
            style = GashoTheme.type.sm,
            color = muted,
        )
        is TokenHeatmapState.Days -> Column {
            ActivityHeatmap(state.days, state.endDate, unit = "トークン", format = ::compactNumber)
            Text(
                "日本時間で1日を区切っています（サブエージェントを含む）。",
                modifier = Modifier.padding(top = Space.s2),
                style = textOf(11.sp),
                color = muted,
            )
        }
    }
}
