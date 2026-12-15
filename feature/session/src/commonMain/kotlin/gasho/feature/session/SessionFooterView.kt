// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Popover
import gasho.core.designsystem.component.PopoverAlign
import gasho.core.designsystem.component.PopoverSide
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.isDesktop
import gasho.core.designsystem.medium
import gasho.core.designsystem.tabularNums
import gasho.core.ui.meterColor
import gasho.core.ui.textColor
import kotlinx.coroutines.delay

// Web の `components/session-footer.tsx` の写し（Gasho.Web de26cba）。

/** 下の欄が使用量を頼みなおす間隔と、読んだ値をどれだけ古くてもよいとするか（欄だけ・詳しい表示を開いているあいだ）。 */
internal const val ASK_EVERY_MS = 60_000L
internal const val FOOTER_MAX_AGE_MS = 5 * 60_000L
internal const val DETAILS_MAX_AGE_MS = 60_000L

@Composable
private fun toneText(tone: Tone): Color = when (tone) {
    Tone.Normal -> GashoTheme.colors.foreground
    Tone.Warn -> GashoTheme.tailwind.amber400
    Tone.Danger -> GashoTheme.tailwind.red400
}

@Composable
private fun toneBar(tone: Tone): Color = when (tone) {
    Tone.Normal -> GashoTheme.colors.foreground.copy(alpha = 0.6f)
    Tone.Warn -> GashoTheme.tailwind.amber500
    Tone.Danger -> GashoTheme.tailwind.red500
}

/** 欄の区切り（`border-l border-border/70`）。 */
@Composable
private fun Modifier.divider(): Modifier {
    val border = GashoTheme.colors.border
    val line = border.copy(alpha = border.alpha * 0.7f)
    return drawBehind { drawRect(line, Offset.Zero, Size(1.dp.toPx(), size.height)) }
}

/** Gasho サーバーとつながっているかの点（`size-2 rounded-full`）。 */
@Composable
private fun Dot(connected: Boolean) {
    Box(Modifier.size(8.dp).background(if (connected) GashoTheme.tailwind.emerald500 else GashoTheme.tailwind.red500, CircleShape))
}

@Composable
private fun Percent(value: Int, style: TextStyle, color: Color = toneText(toneOf(value))) {
    Text("$value%", style = style.medium, color = color, maxLines = 1)
}

/** コンテキストの使用率の輪（12dp、線の太さ 2）。 */
@Composable
private fun Ring(percent: Int) {
    val color = toneText(toneOf(percent))
    Canvas(Modifier.size(12.dp)) {
        val stroke = 2.dp.toPx()
        val inset = stroke / 2
        val arc = Size(size.width - stroke, size.height - stroke)
        drawArc(color.copy(alpha = color.alpha * 0.25f), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
        if (percent > 0) drawArc(color, -90f, 360f * percent / 100f, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

/**
 * 下の欄（`border-t px-2 tabular-nums`。スマホは `h-9 text-[13px]`、幅の広い形は `h-7 text-[11.5px]`）。Gasho サーバーとの接続と
 * メモリ、コンテキスト、プランの使用量の上限を、区切って 1 行に。コンテキストと上限（スマホではメモリも）を押すと、詳しい表示を開く。
 * スマホは数だけを出し、幅の広い形は名前と棒も出して右に寄せる。欄の幅が広いほど、トークンの数・メモリの量・上限が戻るまでも出す
 * （Web の `@4xl`・`@5xl`・`@6xl`）。入らない上限は出さない。
 * [visible] のあいだ、working server に使用量を読み直させる（読んだ値が、欄だけなら 5 分、詳しい表示を開いていれば 1 分より古いとき）。
 */
@Composable
internal fun SessionFooterView(ui: SessionFooterUi, onReadUsage: (maxAgeMs: Long) -> Unit, visible: Boolean) {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(ui.canReadUsage, visible, open) {
        if (!ui.canReadUsage || !visible) return@LaunchedEffect
        while (true) {
            onReadUsage(if (open) DETAILS_MAX_AGE_MS else FOOTER_MAX_AGE_MS)
            delay(ASK_EVERY_MS)
        }
    }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val phone = !isDesktop()
    val colors = GashoTheme.colors
    val muted = colors.mutedForeground
    val label = if (open) colors.foreground else muted
    val style = (if (phone) GashoTheme.type.xs.copy(fontSize = 13.sp, lineHeight = 18.sp) else GashoTheme.type.xs.copy(fontSize = 11.5.sp, lineHeight = 16.sp)).tabularNums
    val toggle = { open = !open }
    val details = if (phone) "詳細を開く" else "使用量の詳細を開く"
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .background(colors.background)
            .drawBehind { drawRect(colors.border, Offset.Zero, Size(size.width, 1.dp.toPx())) }
            .padding(top = 1.dp),
    ) {
        val width = maxWidth
        Row(
            Modifier.fillMaxWidth().height(if (phone) 36.dp else 28.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (phone) {
                Item(first = true) {
                    Opener(open, toggle, "${if (ui.connected) "接続中" else "再接続中"}。${memoryWords(ui)}。詳細を開く") {
                        Dot(ui.connected)
                        Text("MEM", style = style, color = label)
                        val m = ui.memory
                        if (m != null) Percent(m.percent, style, m.level.textColor()) else Text(if (ui.machineConnected) "–" else "オフライン", style = style, color = muted)
                    }
                }
            } else {
                Item(first = true) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Dot(ui.connected)
                        Text(
                            (if (ui.connected) "接続中" else "再接続中…") + (ui.deviceName?.let { " · $it" } ?: ""),
                            Modifier.widthIn(max = 192.dp),
                            style = style,
                            color = muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Item { MemoryItem(ui, style, showAmount = width >= 1024.dp) }
            }
            Row(
                Modifier.weight(1f).fillMaxHeight(),
                horizontalArrangement = if (phone) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ui.context?.let { c ->
                    val p = clampPercent(c.percent.toDouble())
                    Item {
                        Opener(open, toggle, "コンテキスト $p% 使用。$details") {
                            Ring(p)
                            if (!phone) Text("コンテキスト", style = style, color = label, maxLines = 1)
                            Percent(p, style)
                            if (!phone && width >= 896.dp) Text("${shortTokens(c.used)} / ${shortTokens(c.size)}", style = style, color = label, maxLines = 1)
                        }
                    }
                }
                if (ui.limits.isNotEmpty()) {
                    Box(Modifier.weight(1f, fill = false).hideIfNarrow().fillMaxHeight().divider().padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
                        Opener(open, toggle, ui.limits.joinToString("、", postfix = "。$details") { "${it.row.label} ${it.percent}%" }) {
                            FitRow {
                                ui.limits.forEachIndexed { i, limit ->
                                    Row(
                                        Modifier
                                            .fillMaxHeight()
                                            .then(if (i > 0) Modifier.divider().padding(start = 6.dp) else Modifier)
                                            .padding(end = if (i < ui.limits.size - 1) 6.dp else 0.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(shortLabel(limit.row, phone), style = style, color = label, maxLines = 1)
                                        if (!phone) Bar(limit.percent, toneBar(toneOf(limit.percent)))
                                        Percent(limit.percent, style)
                                        val reset = limit.reset
                                        if (!phone && reset != null && width >= 1152.dp) Text(reset, style = style, color = label, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (open) {
        Popover(anchor = bounds, onDismiss = { open = false }, side = PopoverSide.Top, align = if (phone) PopoverAlign.Center else PopoverAlign.End, label = "使用量") {
            UsageDetailsView(ui, phone, onRetry = { onReadUsage(0) })
        }
    }
}

/** 「ubuntu のメモリ 62%（注意）、9.9 / 16.0 GB」（読み上げ）。 */
private fun memoryWords(ui: SessionFooterUi): String {
    val m = ui.memory ?: return "${ui.machineName} のメモリ ${if (ui.machineConnected) "不明" else "オフライン"}"
    return "${ui.machineName} のメモリ ${m.percent}%${m.level.word?.let { "（$it）" } ?: ""}、${m.amount}"
}

/**
 * 幅の広い形のメモリ（ホームのタイルと同じく、割合と量、段階を色で）。オフラインなら古い値を出さず、メモリを言わない gasho-daemon なら
 * そう言う。
 */
@Composable
private fun MemoryItem(ui: SessionFooterUi, style: TextStyle, showAmount: Boolean) {
    val muted = GashoTheme.colors.mutedForeground
    val m = ui.memory
    Row(
        if (m == null) Modifier else Modifier.semantics(mergeDescendants = true) { contentDescription = memoryWords(ui) },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${ui.machineName} メモリ", Modifier.widthIn(max = 160.dp), style = style, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (m == null) {
            Text(if (ui.machineConnected) "未対応" else "オフライン", style = style, color = muted, maxLines = 1)
        } else {
            Bar(m.percent, m.level.meterColor())
            Percent(m.percent, style, m.level.textColor())
            if (showAmount) Text(m.amount, style = style, color = muted, maxLines = 1)
        }
    }
}

/** 小さな割合の棒（`h-1 w-8 rounded-full bg-foreground/10`）。 */
@Composable
private fun Bar(percent: Int, color: Color) {
    val track = GashoTheme.colors.foreground.copy(alpha = 0.1f)
    Box(
        Modifier
            .size(32.dp, 4.dp)
            .clip(CircleShape)
            .background(track)
            .drawBehind { drawRoundRect(color, size = Size(size.width * percent / 100f, size.height), cornerRadius = CornerRadius(size.height / 2)) },
    )
}

/** 区切られた 1 つ（`flex h-full shrink-0 items-center px-1.5`）。 */
@Composable
private fun Item(first: Boolean = false, content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxHeight().then(if (first) Modifier else Modifier.divider()).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** 押すと詳しい表示を開閉する（`-mx-1 h-[calc(100%-6px)] gap-1.5 rounded px-1`）。開いているあいだは字を明るく。 */
@Composable
private fun Opener(open: Boolean, onToggle: () -> Unit, label: String, content: @Composable () -> Unit) {
    Row(
        Modifier
            .padding(vertical = 3.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(4.dp))
            .tappable(onClick = onToggle)
            .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

/**
 * 最初の上限も入らない幅なら、上限の欄ごと出さない（Web は、欄の最小の幅（`min-w-min`）が入らないと、見えない 2 行目に送る）。
 * 欄の最小の幅は [FitRow] の最初の 1 つと、まわりの余白。
 */
private fun Modifier.hideIfNarrow(): Modifier = layout { measurable, constraints ->
    if (measurable.minIntrinsicWidth(constraints.maxHeight) > constraints.maxWidth) {
        layout(0, 0) {}
    } else {
        val p = measurable.measure(constraints)
        layout(p.width, p.height) { p.placeRelative(0, 0) }
    }
}

/**
 * 中身を左から並べ、幅に入らないものは出さない（Web は折り返して、見えない 2 行目に送る）。最初の 1 つはいつも出す。最小の幅は
 * 最初の 1 つの幅（[hideIfNarrow] が見る）。
 */
@Composable
private fun FitRow(content: @Composable () -> Unit) {
    Layout(content, measurePolicy = FitRowPolicy)
}

private object FitRowPolicy : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val loose = constraints.copy(minWidth = 0)
        var x = 0
        val placed = mutableListOf<Pair<Placeable, Int>>()
        for ((i, m) in measurables.withIndex()) {
            val p = m.measure(Constraints(maxHeight = loose.maxHeight, minHeight = loose.minHeight))
            if (i > 0 && x + p.width > constraints.maxWidth) break
            placed += p to x
            x += p.width
        }
        val height = placed.maxOfOrNull { it.first.height } ?: 0
        return layout(x.coerceAtMost(constraints.maxWidth), height) {
            for ((p, at) in placed) p.placeRelative(at, (height - p.height) / 2)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.firstOrNull()?.maxIntrinsicWidth(height) ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables.sumOf { it.maxIntrinsicWidth(height) }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.maxOfOrNull { it.minIntrinsicHeight(Constraints.Infinity) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.maxOfOrNull { it.maxIntrinsicHeight(Constraints.Infinity) } ?: 0
}

/** 割合の棒（`h-1.5 rounded-full bg-foreground/10`）。 */
@Composable
private fun Meter(label: String, percent: Int, tone: Tone) {
    val track = GashoTheme.colors.foreground.copy(alpha = 0.1f)
    val bar = toneBar(tone)
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(CircleShape)
            .background(track)
            .semantics { contentDescription = "$label $percent%" }
            .drawBehind { drawRoundRect(bar, size = Size(size.width * percent / 100f, size.height), cornerRadius = CornerRadius(size.height / 2)) },
    )
}

/** 見出しと割合（`flex items-baseline justify-between gap-3 text-[13px] font-medium`）。 */
@Composable
private fun Heading(label: String, percent: Int?, color: Color = GashoTheme.colors.foreground) {
    val style = GashoTheme.type.xs.copy(fontSize = 13.sp, lineHeight = 18.sp).medium
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (percent != null) Text("$percent%", style = style.tabularNums, color = color)
    }
}

@Composable
private fun Small(text: String, color: Color = GashoTheme.colors.mutedForeground) {
    Text(text, style = GashoTheme.type.xs.tabularNums, color = color)
}

/** 上の縁の線と、その下の空き（`border-t border-border pt-3`）。 */
@Composable
private fun Modifier.sectionLine(on: Boolean): Modifier {
    if (!on) return this
    val line = GashoTheme.colors.border
    return drawBehind { drawRect(line, Offset.Zero, Size(size.width, 1.dp.toPx())) }.padding(top = 13.dp)
}

/**
 * 詳しい表示（Web の `UsageDetails`）: コンテキストとプランの使用量の上限。スマホでは、下の欄が点と割合だけで出す接続とメモリも出す。
 */
@Composable
private fun UsageDetailsView(ui: SessionFooterUi, phone: Boolean, onRetry: () -> Unit) {
    val d = ui.details
    val muted = GashoTheme.colors.mutedForeground
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (phone) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(ui.connected)
                Small((if (ui.connected) "接続中" else "再接続中…") + (ui.deviceName?.let { " · $it" } ?: ""))
            }
        }
        val memory = ui.memory?.takeIf { phone }
        if (memory != null) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Heading("${ui.machineName} のメモリ", memory.percent, memory.level.textColor())
                Small(memory.amount)
            }
        }
        d.context?.let { c ->
            Column(Modifier.sectionLine(memory != null), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Heading("コンテキスト", c.percent)
                Meter("コンテキストの使用率", c.percent, toneOf(c.percent))
                Small(c.tokens)
                Small(c.at)
            }
        }
        Column(Modifier.sectionLine(d.context != null || memory != null)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (line in d.lines) {
                    when (line) {
                        is LimitLine.Note -> Small(line.text)
                        is LimitLine.Limit -> Column(Modifier.alpha(if (line.percent == null) 0.6f else 1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Heading(line.row.label, line.percent)
                            line.percent?.let { Meter(line.row.label, it, toneOf(it)) }
                            line.reset?.let { Small(it) }
                        }
                    }
                }
            }
            // 読んだ結果（1 分ほどかかる）は、読み上げにも伝える。空のあいだも置いておき（来たものだけを読む）、空きは取らない。
            val live = d.note != null || d.problem != null
            Column(
                Modifier
                    .padding(top = if (live && d.lines.isNotEmpty()) 8.dp else 0.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                d.note?.let { Small(it) }
                d.problem?.let { problem ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Text(problem, Modifier.weight(1f), style = GashoTheme.type.xs, color = GashoTheme.tailwind.amber400)
                        if (d.canRetry) {
                            val shape = RoundedCornerShape(6.dp)
                            Box(
                                Modifier
                                    .height(24.dp)
                                    .alpha(if (d.reading) 0.5f else 1f)
                                    .clip(shape)
                                    .background(GashoTheme.colors.surface)
                                    .tappable(enabled = !d.reading, onClick = onRetry)
                                    .cssBorder(GashoTheme.colors.border, shape)
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("読み直す", style = GashoTheme.type.xs.medium)
                            }
                        }
                    }
                }
            }
            if (!ui.machineConnected) {
                Box(Modifier.padding(top = if (live || d.lines.isNotEmpty()) 8.dp else 0.dp)) { Small("working server がオフラインです。最後に受け取った値を出しています。") }
            }
        }
    }
}
