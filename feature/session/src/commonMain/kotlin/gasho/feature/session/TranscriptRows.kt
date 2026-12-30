// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.markdown.LocalChatScale
import gasho.core.designsystem.markdown.MarkdownText
import gasho.core.designsystem.markdown.UserMarkdown
import gasho.core.designsystem.markdown.scaled
import gasho.core.designsystem.medium
import gasho.core.designsystem.relaxed
import gasho.core.designsystem.semibold
import gasho.core.designsystem.tabularNums
import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptRole
import gasho.core.state.ShellOutput
import gasho.core.state.composer.PendingMessage
import gasho.core.state.composer.PendingState
import gasho.core.state.format.clockTime
import gasho.core.state.isShellInput
import gasho.core.ui.LocalTimeZone

// Web の `components/transcript.tsx` の、会話の行を描く所の写し（Gasho.Web de26cba）。

/** 読み込んだ会話のツールの結果（呼び出しの畳みの中に出す）。 */
internal val LocalToolResults = staticCompositionLocalOf { ToolResults(emptyList()) }

/** 会話の文字（`.chat-text` の中の `text-xs`…）。会話の文字の大きさの設定に合わせる。 */
@Composable
private fun chat(size: TextStyle) = size.scaled(LocalChatScale.current)

/** px で書いた会話の文字の大きさ（`text-[length:calc(10px*var(--chat-scale,1))]`）。行の高さは周りの `text-sm` の 20/14 倍。 */
@Composable
private fun chatPx(px: Float, lineHeight: Float? = null) =
    GashoTheme.type.xs.copy(fontSize = px.sp, lineHeight = (lineHeight ?: (px * 20f / 14f)).sp).scaled(LocalChatScale.current)

private fun Color.alpha(a: Float) = copy(alpha = alpha * a)

/** 畳み（`rounded-lg border border-border/60 bg-surface/60 text-xs`）。 */
@Composable
private fun Modifier.foldBox(): Modifier {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(8.dp)
    return clip(shape).background(colors.surface.alpha(0.6f)).cssBorder(colors.border.alpha(0.6f), shape)
}

/** 上の縁の線（`border-t border-border/60`）。 */
@Composable
private fun Modifier.topLine(): Modifier {
    val line = GashoTheme.colors.border.alpha(0.6f)
    return drawBehind { drawRect(line, Offset.Zero, Size(size.width, 1.dp.toPx())) }
}

/** 畳みの開閉の矢印（`ChevronRight`、開くと 90 度回る）。 */
@Composable
private fun Chevron(open: Boolean, tint: Color) {
    val turn by animateFloatAsState(if (open) 90f else 0f, if (GashoTheme.reduceMotion) snap() else tween(150), label = "chevron")
    Icon(Lucide.ChevronRight, contentDescription = null, size = 14.dp, tint = tint, modifier = Modifier.rotate(turn))
}

/** 畳みの見出しの行（`flex items-center gap-2 px-2.5 py-1.5 text-muted-foreground`）。押すと開閉する。 */
@Composable
private fun FoldSummary(open: Boolean, onToggle: () -> Unit, startPadding: Dp = 10.dp, content: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .tappable(onClick = onToggle)
            .semantics { if (open) collapse { onToggle(); true } else expand { onToggle(); true } }
            .padding(start = startPadding, end = 10.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Chevron(open, GashoTheme.colors.mutedForeground)
        content()
    }
}

/** 畳みの中身の 1 つ（入力・結果）。札と、それだけでスクロールする等幅の文字。 */
private data class FoldPart(val label: String, val text: String, val error: Boolean = false)

@Composable
private fun FoldParts(parts: List<FoldPart>, nested: Boolean) {
    val colors = GashoTheme.colors
    for (p in parts) {
        Column(Modifier.fillMaxWidth().padding(start = if (nested) 32.dp else 0.dp).topLine()) {
            Text(
                p.label,
                Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                style = chatPx(10.5f),
                color = if (p.error) GashoTheme.tailwind.red400 else colors.mutedForeground,
            )
            Box(Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                SelectionContainer {
                    Text(
                        p.text,
                        Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                        style = chatPx(11f).copy(fontFamily = GashoTheme.type.mono).relaxed,
                        color = colors.foreground.alpha(0.8f),
                    )
                }
            }
        }
    }
}

/**
 * ツールの名前と、何に対してか（1 行）。長い名前（MCP のツールの名前）でもスマホの幅を超えないよう、どちらも「…」で切る。先に
 * 何に対してかを切り（名前が残した幅だけを使う）、それが無くなってから名前を切る。[trailing] は行の右端（「エラー」）。
 */
@Composable
private fun ToolLabelRow(call: TranscriptBlock.ToolUse, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    val colors = GashoTheme.colors
    val mono = chat(GashoTheme.type.xs).copy(fontFamily = GashoTheme.type.mono)
    Layout(
        content = {
            Text(call.name, style = mono.medium, color = colors.foreground.alpha(0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(call.summary ?: toolSummary(call.input), style = mono, color = colors.mutedForeground, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (trailing != null) Box { trailing() }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val gap = 8.dp.roundToPx()
        val loose = constraints.copy(minWidth = 0)
        val end = measurables.getOrNull(2)?.measure(loose)
        val room = (constraints.maxWidth - (end?.let { it.width + gap } ?: 0)).coerceAtLeast(0)
        val name = measurables[0].measure(Constraints(maxWidth = room))
        val summary = measurables[1].measure(Constraints(maxWidth = (room - name.width - gap).coerceAtLeast(0)))
        val height = maxOf(name.height, summary.height, end?.height ?: 0)
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else name.width + gap + summary.width + (end?.let { gap + it.width } ?: 0)
        layout(width, height) {
            name.placeRelative(0, (height - name.height) / 2)
            if (summary.width > 0) summary.placeRelative(name.width + gap, (height - summary.height) / 2)
            end?.placeRelative(width - end.width, (height - end.height) / 2)
        }
    }
}

/** ツールの呼び出しと、来ていればその結果を 1 つの畳みに。まとまりの中では、まとまりの絵が自分の絵の代わり。 */
@Composable
private fun ToolFold(block: TranscriptBlock.ToolUse, nested: Boolean = false) {
    val result = LocalToolResults.current.of(block.id)
    val red = GashoTheme.tailwind.red400
    var open by rememberSaveable { mutableStateOf(false) }
    Column(if (nested) Modifier.fillMaxWidth().topLine() else Modifier.fillMaxWidth().foldBox()) {
        FoldSummary(open, { open = !open }, startPadding = if (nested) 32.dp else 10.dp) {
            if (!nested) Icon(Lucide.Wrench, contentDescription = null, size = 14.dp, tint = if (result?.isError == true) red else GashoTheme.colors.mutedForeground)
            ToolLabelRow(
                block,
                Modifier.weight(1f),
                trailing = if (result?.isError == true) ({ Text("エラー", style = chat(GashoTheme.type.xs), color = red) }) else null,
            )
        }
        if (open) {
            FoldParts(
                listOf(
                    FoldPart("入力", prettyJson(block.input)),
                    if (result != null) FoldPart(resultLabel(result), result.content.ifEmpty { "（出力なし）" }, result.isError) else FoldPart("結果", "（まだありません）"),
                ),
                nested,
            )
        }
    }
}

/**
 * 続けて呼んだツールを 1 つの畳みに: 何回か、最後の呼び出し（作業中なら動いているもの）、いくつ失敗したか。開くと、呼び出しを
 * それぞれの畳みで並べる。
 */
@Composable
private fun ToolsFold(calls: List<TranscriptBlock.ToolUse>) {
    val results = LocalToolResults.current
    val errors = calls.count { results.of(it.id)?.isError == true }
    val red = GashoTheme.tailwind.red400
    val xs = chat(GashoTheme.type.xs)
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().foldBox()) {
        FoldSummary(open, { open = !open }) {
            Icon(Lucide.Wrench, contentDescription = null, size = 14.dp, tint = if (errors > 0) red else GashoTheme.colors.mutedForeground)
            Text("ツール ${calls.size} 回", style = xs.tabularNums, color = GashoTheme.colors.mutedForeground, maxLines = 1)
            val latest = calls.lastOrNull()
            val trailing: (@Composable () -> Unit)? = if (errors > 0) ({ Text("エラー $errors 回", style = xs, color = red, maxLines = 1) }) else null
            if (latest != null && !open) {
                ToolLabelRow(latest, Modifier.weight(1f), trailing)
            } else {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { trailing?.invoke() }
            }
        }
        if (open) for (c in calls) ToolFold(c, nested = true)
    }
}

/** 呼び出しが読み込まれていない結果を、呼び出しと同じ畳みで。 */
@Composable
private fun OrphanResult(block: TranscriptBlock.ToolResult) {
    if (LocalToolResults.current.called(block.toolUseId)) return
    val red = GashoTheme.tailwind.red400
    val muted = GashoTheme.colors.mutedForeground
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().foldBox()) {
        FoldSummary(open, { open = !open }) {
            Icon(Lucide.Wrench, contentDescription = null, size = 14.dp, tint = if (block.isError) red else muted)
            Text(resultLabel(block), style = chat(GashoTheme.type.xs), color = if (block.isError) red else muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (open) FoldParts(listOf(FoldPart(resultLabel(block), block.content.ifEmpty { "（出力なし）" }, block.isError)), nested = false)
    }
}

/**
 * ファイルの札（`rounded-lg bg-white/[0.06] px-2 py-1 text-xs`）。[onClick] があれば押せる（画像を大きく出す、共有シートに渡す）。
 * [trailing]: 名前の後ろの絵（押すと共有シートに渡す札の共有の絵）。[busy]: 取っている途中なら、[icon] の代わりに回る輪を出す。
 */
@Composable
internal fun FileChip(
    name: String,
    icon: ImageVector = Lucide.Paperclip,
    modifier: Modifier = Modifier,
    trailing: ImageVector? = null,
    busy: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(GashoTheme.tailwind.white.copy(alpha = 0.06f))
            .then(if (onClick != null) Modifier.tappable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) Spinner(14.dp, GashoTheme.colors.foreground) else Icon(icon, contentDescription = null, size = 14.dp, tint = GashoTheme.colors.foreground)
        // 後ろの絵があるときは、長い名前を縮めて絵を残す。
        Text(name, if (trailing != null) Modifier.weight(1f, fill = false) else Modifier, style = chat(GashoTheme.type.xs), maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing?.let { Icon(it, contentDescription = null, size = 14.dp, tint = GashoTheme.colors.mutedForeground) }
    }
}

/** あなたが打った文字。Gasho から送ったファイルは札で出す。ほかは Claude の文字と同じ Markdown か、[markdown] が false なら打ったまま。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserText(text: String, markdown: Boolean, color: Color = GashoTheme.colors.foreground) {
    val parts = userParts(text)
    var i = 0
    while (i < parts.size) {
        val p = parts[i]
        if (p is UserPart.File) {
            // 続く札は、Web と同じく横に並べて折り返す。
            val chips = mutableListOf<UserPart.File>()
            while (i < parts.size && parts[i] is UserPart.File) chips += parts[i++] as UserPart.File
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in chips) FileChip(c.name)
            }
            continue
        }
        val t = (p as UserPart.Text).text
        if (t.isNotBlank()) {
            if (markdown) {
                UserMarkdown(t, color = color)
            } else {
                Text(t.trim('\n'), style = chat(GashoTheme.type.sm).relaxed, color = color)
            }
        }
        i++
    }
}

/** 発言の中の 1 つの塊。Claude の文字とあなたの文字は Markdown（[markdown]）、ほか（システムの発言）は打ったまま。 */
private enum class Md { Claude, User, None }

@Composable
private fun BlockView(block: TranscriptBlock, markdown: Md, color: Color = GashoTheme.colors.foreground) {
    when (block) {
        is TranscriptBlock.Text -> if (markdown == Md.Claude) ReplyMarkdown(block.text, color, block.cards) else UserText(block.text, markdown == Md.User, color)
        is TranscriptBlock.ToolUse -> if (block.sent != null) SentFilesOf(block) else ToolFold(block)
        // 呼び出しの畳みの中に出す。呼び出しが読み込まれていないときだけ、それだけで出す。
        is TranscriptBlock.ToolResult -> OrphanResult(block)
        TranscriptBlock.Image -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.Image, contentDescription = null, size = 14.dp, tint = GashoTheme.colors.mutedForeground)
            Text("画像", style = chat(GashoTheme.type.xs), color = GashoTheme.colors.mutedForeground)
        }
        is TranscriptBlock.Unknown -> Unit
    }
}

/** Claude が送ったファイルと、送れなかったならその理由（結果が言う）。 */
@Composable
private fun SentFilesOf(block: TranscriptBlock.ToolUse) {
    val sent = block.sent ?: return
    val result = LocalToolResults.current.of(block.id)
    SentFilesView(sent, error = if (result?.isError == true) result.content.ifEmpty { "（理由は記録されていません）" } else null)
}

/**
 * あなたの発言の吹き出し（`max-w-[85%] rounded-2xl rounded-br-md bg-primary/10`）。右に寄せる。幅は中身が折り返さずに入る幅
 * （85% まで）で、[fill] なら 85%。下の時刻は、その幅の右に寄る。
 */
@Composable
private fun Bubble(fill: Boolean = false, padded: Boolean = true, content: @Composable () -> Unit) {
    Layout(
        content = {
            val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomEnd = 6.dp, bottomStart = 16.dp)
            Column(
                Modifier
                    .clip(shape)
                    .background(GashoTheme.colors.primary.copy(alpha = 0.1f))
                    .then(if (padded) Modifier.padding(horizontal = 14.dp, vertical = 10.dp) else Modifier),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) { content() }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val max = (constraints.maxWidth * 0.85f).toInt()
        val width = if (fill) max else measurables[0].maxIntrinsicWidth(Constraints.Infinity).coerceAtMost(max)
        val bubble = measurables[0].measure(Constraints.fixedWidth(width))
        layout(constraints.maxWidth, bubble.height) { bubble.place(constraints.maxWidth - bubble.width, 0) }
    }
}

/** 吹き出しの下の時刻や状態（`text-right text-[10px] text-muted-foreground`）。 */
@Composable
private fun BubbleFoot(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.fillMaxWidth(), style = chatPx(10f, 15f), color = GashoTheme.colors.mutedForeground, textAlign = TextAlign.End)
}

/**
 * ここから送って、会話にまだ出ていない発言（Web の `PendingView`）。あなたの発言と同じ所と見た目で、時刻の代わりにどこまで
 * 進んだかを出す。シェルのコマンドは、終わってから記録される: セッションに打ち込んだら、実行している。
 */
@Composable
internal fun PendingView(p: PendingMessage) {
    if (isShellInput(p.text)) {
        val foot = when (p.state) {
            PendingState.Queued -> "送信待ち（作業が終わったら実行します）"
            PendingState.Sent -> "実行中…"
            PendingState.Sending -> "送信中…"
        }
        ShellCard(p.text.substring(1), null, foot)
        return
    }
    Bubble {
        if (p.text.isNotEmpty()) UserText(p.text, markdown = true)
        for (name in p.files) FileChip(name)
        BubbleFoot(
            when {
                p.state == PendingState.Queued -> "送信待ち（作業が終わったら送ります）"
                p.whileWorking -> "送信待ち（今の手順が終わったら届きます）"
                else -> "送信中…"
            },
        )
    }
}

/** 会話の 1 つの発言。何も出さない発言は、前もって外してある（[transcriptItems]）。 */
@Composable
private fun EntryView(entry: TranscriptEntry) {
    val colors = GashoTheme.colors
    val time = clockTime(entry.ts, LocalTimeZone.current)
    if (entry.interrupted == true) {
        val amber = GashoTheme.tailwind.amber400
        val xs = chat(GashoTheme.type.xs)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.TriangleExclamationPoint, contentDescription = null, size = 14.dp, tint = amber)
            Text("割り込まれました", style = xs, color = amber)
            if (time.isNotEmpty()) Text(time, style = xs, color = colors.mutedForeground)
        }
        return
    }
    if (entry.role == TranscriptRole.System) {
        Column { for (b in entry.blocks) SystemBlock(b) }
        return
    }
    val onlyResults = entry.blocks.all { it is TranscriptBlock.ToolResult }
    // Claude がサブエージェントに伝えたことは、サブエージェントの側のあなたの発言として来る: サブエージェントの発言と一緒に、札を付けて出す。
    if (entry.role == TranscriptRole.User && !onlyResults && entry.isSidechain != true) {
        Bubble {
            for (b in entry.blocks) BlockView(b, Md.User)
            if (time.isNotEmpty()) BubbleFoot(time)
        }
        return
    }
    Column(Modifier.padding(start = if (onlyResults) 20.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (entry.isSidechain == true) SidechainLabel()
        for (b in entry.blocks) BlockView(b, if (entry.role == TranscriptRole.Assistant) Md.Claude else Md.User)
    }
}

/** システムの発言の塊（`text-xs italic text-muted-foreground`）。文字は打ったまま。 */
@Composable
private fun SystemBlock(b: TranscriptBlock) {
    if (b is TranscriptBlock.Text) {
        for (p in userParts(b.text)) {
            when (p) {
                is UserPart.File -> FileChip(p.name)
                is UserPart.Text -> if (p.text.isNotBlank()) {
                    Text(p.text.trim('\n'), style = chat(GashoTheme.type.xs).relaxed.copy(fontStyle = FontStyle.Italic), color = GashoTheme.colors.mutedForeground)
                }
            }
        }
    } else {
        BlockView(b, Md.None)
    }
}

@Composable
private fun SidechainLabel() {
    Text("サブエージェント", style = chatPx(10f, 15f).copy(letterSpacing = 0.025.em), color = GashoTheme.colors.mutedForeground)
}

/**
 * Claude Code のシェルモード（`!`）で動かしたコマンドを、あなたが打ったものと同じ側に、その下に出力を端末のように。失敗した
 * コマンドは stderr に出すので、赤で出す。
 */
@Composable
internal fun ShellCard(command: String?, output: ShellOutput?, footer: String?) {
    val tw = GashoTheme.tailwind
    val colors = GashoTheme.colors
    val stdout = output?.stdout?.trimEnd('\n').orEmpty()
    val stderr = output?.stderr?.trimEnd('\n').orEmpty()
    Bubble(fill = true, padded = false) {
        Column {
            if (command != null) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val mono = chatPx(13f, 13f * 1.625f).copy(fontFamily = GashoTheme.type.mono)
                    Text("!", style = mono.semibold, color = tw.amber400)
                    SelectionContainer { Text(command, style = mono) }
                }
            }
            if (output != null) {
                val line = tw.white.copy(alpha = 0.06f)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .background(tw.black.copy(alpha = 0.25f))
                        .then(if (command != null) Modifier.drawBehind { drawRect(line, Offset.Zero, Size(size.width, 1.dp.toPx())) } else Modifier)
                        .verticalScroll(rememberScrollState()),
                ) {
                    SelectionContainer {
                        Text(
                            buildAnnotatedString {
                                append(stdout)
                                if (stdout.isNotEmpty() && stderr.isNotEmpty()) append('\n')
                                if (stderr.isNotEmpty()) withStyle(SpanStyle(color = tw.red300)) { append(stderr) }
                                if (stdout.isEmpty() && stderr.isEmpty()) withStyle(SpanStyle(color = colors.mutedForeground)) { append("（出力なし）") }
                            },
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            style = chat(GashoTheme.type.xs).relaxed.copy(fontFamily = GashoTheme.type.mono),
                        )
                    }
                }
            }
            if (footer != null) BubbleFoot(footer, Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 8.dp))
        }
    }
}

/**
 * Claude Code が文脈を空けるために会話を要約した所を、会話を横切る線で。ここからは、Claude は前のことを要約からしか知らない。
 * 要約は線の下に畳む（Claude Code も、頼まれたときだけ出す）。読み込まれていないあいだは線だけ。
 */
@Composable
private fun CompactionView(item: TranscriptItem.Compaction) {
    val colors = GashoTheme.colors
    val time = clockTime(item.ts, LocalTimeZone.current)
    val summary = item.summary?.takeIf { it.isNotEmpty() }
    var open by rememberSaveable { mutableStateOf(false) }
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (summary != null) Modifier.tappable { open = !open } else Modifier)
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val line = colors.border.alpha(0.6f)
            Box(Modifier.weight(1f).height(1.dp).background(line))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val xs = chat(GashoTheme.type.xs)
                Icon(Lucide.FoldVertical, contentDescription = null, size = 14.dp, tint = colors.mutedForeground)
                Text("会話を要約しました", style = xs, color = colors.mutedForeground, maxLines = 1)
                if (time.isNotEmpty()) Text(time, style = xs.tabularNums, color = colors.mutedForeground, maxLines = 1)
                if (summary != null) Chevron(open, colors.mutedForeground)
            }
            Box(Modifier.weight(1f).height(1.dp).background(line))
        }
        if (open && summary != null) {
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .foldBox()
                    .heightIn(max = 384.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                MarkdownText(summary, color = colors.foreground.alpha(0.8f))
            }
        }
    }
}

/** 会話の 1 行。 */
@Composable
internal fun TranscriptRow(item: TranscriptItem) {
    when (item) {
        is TranscriptItem.Entry -> EntryView(item.entry)
        is TranscriptItem.Shell -> ShellCard(item.command, item.output, clockTime(item.ts, LocalTimeZone.current).ifEmpty { null })
        is TranscriptItem.Compaction -> CompactionView(item)
        is TranscriptItem.Tools -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (item.isSidechain) SidechainLabel()
            ToolsFold(item.calls)
        }
    }
}
