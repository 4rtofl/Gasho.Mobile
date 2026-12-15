// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.ring
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.tabularNums
import gasho.core.state.route.Route
import gasho.core.ui.StatusBadge

/**
 * セッションのタイルの中身（Web の `Sessions`）。カードを 12dp の間で並べ（タイルの幅が 512dp からは 2 列、896dp からは 3 列）、
 * [SESSIONS_SHOWN] 件より多ければ、残りを「すべて表示（N）」で出す。1 件も無ければ、点線の枠の中に起動のボタンを置く。
 */
@Composable
internal fun Sessions(
    cards: List<SessionCard>,
    onOpen: (Route) -> Unit,
    onLaunch: () -> Unit,
    senju: List<SenjuChoice> = emptyList(),
    screens: ScreenGrantActions = ScreenGrantActions.None,
) {
    if (cards.isEmpty()) {
        NoSessions(onLaunch)
        return
    }
    var all by rememberSaveable { mutableStateOf(false) }
    val shown = if (all) cards else cards.take(SESSIONS_SHOWN)
    Column {
        CardGrid(shown, onOpen, senju, screens)
        if (cards.size > SESSIONS_SHOWN) {
            Text(
                if (all) "少なく表示" else "すべて表示（${cards.size}）",
                modifier = Modifier.padding(top = Space.s3).tappable { all = !all },
                style = GashoTheme.type.xs,
                color = GashoTheme.colors.mutedForeground,
            )
        }
    }
}

/**
 * カードの列（`grid grid-cols-1 gap-3 @lg:grid-cols-2 @4xl:grid-cols-3`）。列の数は自分の幅で決め（512dp から 2 列、
 * 896dp から 3 列）、同じ行のカードは高さをそろえる。
 */
@Composable
private fun CardGrid(cards: List<SessionCard>, onOpen: (Route) -> Unit, senju: List<SenjuChoice>, screens: ScreenGrantActions) {
    Layout({ for (card in cards) androidx.compose.runtime.key(card.key) { SessionCardView(card, onOpen, Modifier, senju, screens) } }) { measurables, constraints ->
        val width = constraints.maxWidth
        val columns = when {
            width >= 896.dp.roundToPx() -> 3
            width >= 512.dp.roundToPx() -> 2
            else -> 1
        }
        val gap = Space.s3.roundToPx()
        val columnWidth = (width - gap * (columns - 1)) / columns
        val rows = measurables.chunked(columns).map { row ->
            val h = row.maxOf { it.maxIntrinsicHeight(columnWidth) }
            row.map { it.measure(Constraints.fixed(columnWidth, h)) }
        }
        val height = rows.sumOf { row -> row.maxOf { it.height } } + gap * (rows.size - 1).coerceAtLeast(0)
        layout(width, height) {
            var y = 0
            for (row in rows) {
                row.forEachIndexed { i, p -> p.place(i * (columnWidth + gap), y) }
                y += row.maxOf { it.height } + gap
            }
        }
    }
}

/**
 * セッションのカード（Web の `SessionCard`）。上に状態の札と最後に動いた時刻、名前とその場所、確認を待っていればその文、
 * 下にモデルなどの札と、使ったトークンと費用を並べる。確認待ちのカードは、橙の地と外側の枠にする。上を押すとセッションを開く。
 * 「画面」の帯（[SessionCard.screen]）は、その下の、押してもセッションを開かない所に置く。
 */
@Composable
private fun SessionCardView(card: SessionCard, onOpen: (Route) -> Unit, modifier: Modifier, senju: List<SenjuChoice>, screens: ScreenGrantActions) {
    val tw = GashoTheme.tailwind
    val shape = RoundedCornerShape(Radius.xl)
    val waiting = card.waiting != null
    Column(
        modifier
            // Web の `ring-1` は面の外側に描かれる。
            .ring(if (waiting) tw.amber500.copy(alpha = 0.4f) else tw.white.copy(alpha = 0.06f), Radius.xl)
            .clip(shape)
            .background(if (waiting) tw.amber500.copy(alpha = 0.06f) else tw.white.copy(alpha = 0.03f)),
    ) {
        SessionCardBody(card, onOpen, Modifier.weight(1f))
        card.screen?.let { ScreenGrantsStrip(it, senju, screens) }
    }
}

/** カードの、押すとセッションを開く所。 */
@Composable
private fun SessionCardBody(card: SessionCard, onOpen: (Route) -> Unit, modifier: Modifier) {
    val tw = GashoTheme.tailwind
    val muted = GashoTheme.colors.mutedForeground
    Column(
        modifier
            .fillMaxWidth()
            .tappable { onOpen(card.open) }
            .padding(Space.s3),
        verticalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (card.status != null) {
                    StatusBadge(card.status, card.hibernation)
                } else {
                    Text("オフライン", style = GashoTheme.type.xs, color = muted, maxLines = 1)
                }
            }
            Text(card.time, style = GashoTheme.type.xs, color = muted, maxLines = 1)
        }
        Column {
            Text(
                card.title,
                style = GashoTheme.type.sm.medium,
                color = GashoTheme.colors.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(card.place, style = GashoTheme.type.xs, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (card.waiting != null) Text(card.waiting, style = GashoTheme.type.xs, color = tw.amber400)
        // 下の行は、カードが行の高さまで伸びたときも一番下に置く（`mt-auto`）。
        Box(Modifier.weight(1f), contentAlignment = Alignment.BottomStart) { ChipRow(card) }
    }
}

/**
 * カードの下の行（`flex flex-wrap items-center gap-1.5 text-[11px]`）。札を左から並べ、トークンと費用は右の端に寄せる
 * （`ml-auto`。入らなければ次の行の右の端）。
 */
@Composable
private fun ChipRow(card: SessionCard) {
    val tw = GashoTheme.tailwind
    val muted = GashoTheme.colors.mutedForeground
    val style = textOf(11.sp)
    val trailing = listOfNotNull(card.tokens, card.cost)
    WrapRow(gap = Space.s1_5, pushEndFrom = card.chips.size) {
        for (chip in card.chips) {
            val (background, color) = when (chip.kind) {
                ChipKind.Plain -> tw.white.copy(alpha = 0.06f) to muted
                ChipKind.Ultracode -> tw.violet500.copy(alpha = 0.15f) to tw.violet200
                ChipKind.Fast -> tw.cyan500.copy(alpha = 0.15f) to tw.cyan200
                ChipKind.Pending -> tw.amber500.copy(alpha = 0.1f) to tw.amber300
            }
            Text(
                chip.text,
                modifier = Modifier
                    .background(background, RoundedCornerShape(Radius.md))
                    .padding(horizontal = Space.s1_5, vertical = Space.s0_5),
                style = style,
                color = color,
                maxLines = 1,
            )
        }
        for (text in trailing) Text(text, style = style.tabularNums, color = muted, maxLines = 1)
    }
}

/**
 * 折り返す横の並び（CSS の `flex-wrap items-center` と間 [gap]）。[pushEndFrom] 番目の子に `ml-auto` を付けたのと同じく、
 * その子の行では、その子から後ろを右の端へ寄せる（次の行へ折り返した子は左から並ぶ）。子は自分の幅で測る。
 */
@Composable
private fun WrapRow(gap: Dp, pushEndFrom: Int, content: @Composable () -> Unit) {
    Layout(content, measurePolicy = remember(gap, pushEndFrom) { WrapRowPolicy(gap, pushEndFrom) })
}

/** 子の幅 [widths] を、幅 [max] に間 [gap] で左から詰め、入らなければ次の行にする。行ごとの子の番号を返す。 */
private fun wrapLines(widths: List<Int>, max: Int, gap: Int): List<List<Int>> {
    val lines = mutableListOf<MutableList<Int>>()
    var used = 0
    for ((i, w) in widths.withIndex()) {
        val line = lines.lastOrNull()
        if (line == null || used + gap + w > max) {
            lines += mutableListOf(i)
            used = w
        } else {
            line += i
            used += gap + w
        }
    }
    return lines
}

private class WrapRowPolicy(private val gap: Dp, private val pushEndFrom: Int) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val gapPx = gap.roundToPx()
        val width = constraints.maxWidth
        val placeables = measurables.map { it.measure(Constraints(maxWidth = width)) }
        val lines = wrapLines(placeables.map { it.width }, width, gapPx)
        val heights = lines.map { line -> line.maxOf { placeables[it].height } }
        val height = heights.sum() + gapPx * (lines.size - 1).coerceAtLeast(0)
        return layout(width, height) {
            var y = 0
            for ((k, line) in lines.withIndex()) {
                val lineWidth = line.sumOf { placeables[it].width } + gapPx * (line.size - 1)
                val push = if (pushEndFrom in line) width - lineWidth else 0
                var x = 0
                for (i in line) {
                    val p = placeables[i]
                    if (i == pushEndFrom) x += push
                    p.place(x, y + (heights[k] - p.height) / 2)
                    x += p.width + gapPx
                }
                y += heights[k] + gapPx
            }
        }
    }

    /** 先に高さを測るときも、子を自分の幅で並べた行の数で数える（既定の測り方は、子を 1 つずつ別の行にしてしまう）。 */
    private fun IntrinsicMeasureScope.heightFor(measurables: List<IntrinsicMeasurable>, width: Int): Int {
        val gapPx = gap.roundToPx()
        val widths = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity).coerceAtMost(width) }
        val lines = wrapLines(widths, width, gapPx)
        if (lines.isEmpty()) return 0
        return lines.sumOf { line -> line.maxOf { measurables[it].maxIntrinsicHeight(widths[it]) } } + gapPx * (lines.size - 1)
    }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int = heightFor(measurables, width)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int = heightFor(measurables, width)

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.sumOf { it.maxIntrinsicWidth(height) } + gap.roundToPx() * (measurables.size - 1).coerceAtLeast(0)

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.maxOfOrNull { it.minIntrinsicWidth(height) } ?: 0
}

/** セッションが 1 件も無いとき（`min-h-40 rounded-xl border border-dashed p-6`）。 */
@Composable
private fun NoSessions(onLaunch: () -> Unit) {
    val border = GashoTheme.colors.border
    Column(
        Modifier
            .fillMaxSize()
            .heightIn(min = 160.dp)
            .dashedBorder(border, Radius.xl)
            // 点線の枠の 1dp の内側から `p-6`（`cssBorder` と同じ）。
            .padding(1.dp)
            .padding(Space.s6),
        verticalArrangement = Arrangement.spacedBy(Space.s3, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Gasho から起動したセッションはまだありません。",
            style = GashoTheme.type.sm,
            color = GashoTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
        HomeButton("セッションを起動する", Lucide.Rocket, onLaunch, HomeButtonLook.Outline)
    }
}

/** 1dp の点線の枠（CSS の `border-dashed`）。線は 3dp ずつ描いて空ける。 */
internal fun Modifier.dashedBorder(color: Color, radius: Dp): Modifier = drawBehind {
    val w = 1.dp.toPx()
    val dash = 3.dp.toPx()
    drawRoundRect(
        color,
        topLeft = Offset(w / 2, w / 2),
        size = Size(size.width - w, size.height - w),
        cornerRadius = CornerRadius(radius.toPx() - w / 2),
        style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
    )
}

/** ホームのボタンの見た目。 */
internal enum class HomeButtonLook {
    /** 白の地に黒い字（「新しいセッション」。`bg-primary px-3 font-medium`）。 */
    Primary,

    /** 枠だけ（「セッションを起動する」。`border px-3`）。 */
    Outline,

    /** 地も枠も無い薄い字（「並びを元に戻す」。`px-2.5 text-muted-foreground`）。 */
    Plain,
}

/** ホームのボタン（`inline-flex items-center gap-1.5 rounded-lg py-1.5 text-sm`、絵は 16dp）。 */
@Composable
internal fun HomeButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, look: HomeButtonLook) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    val surface = when (look) {
        HomeButtonLook.Primary -> Modifier.background(colors.primary, shape)
        HomeButtonLook.Outline -> Modifier.cssBorder(colors.border, shape)
        HomeButtonLook.Plain -> Modifier
    }
    val color = when (look) {
        HomeButtonLook.Primary -> colors.primaryForeground
        HomeButtonLook.Outline -> GashoTheme.tailwind.neutral300
        HomeButtonLook.Plain -> colors.mutedForeground
    }
    Row(
        Modifier
            .clip(shape)
            .then(surface)
            .tappable(onClick = onClick)
            .padding(horizontal = if (look == HomeButtonLook.Plain) Space.s2_5 else Space.s3, vertical = Space.s1_5),
        horizontalArrangement = Arrangement.spacedBy(Space.s1_5),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, size = 16.dp, tint = color)
        Text(text, style = if (look == HomeButtonLook.Primary) GashoTheme.type.sm.medium else GashoTheme.type.sm, color = color, maxLines = 1)
    }
}
