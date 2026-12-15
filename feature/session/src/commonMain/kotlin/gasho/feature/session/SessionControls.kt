// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.atLeastSm
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Popover
import gasho.core.designsystem.component.PopoverAlign
import gasho.core.designsystem.component.PopoverLook
import gasho.core.designsystem.component.PopoverSide
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.ring
import gasho.core.designsystem.tabularNums
import gasho.core.protocol.BackgroundTask
import gasho.core.protocol.BackgroundTaskKind
import gasho.core.protocol.CommandResult
import gasho.core.protocol.EffortLevel
import gasho.core.state.composer.EFFORTS
import gasho.core.state.format.elapsedTime
import gasho.core.ui.rememberNow
import kotlinx.coroutines.launch

// Web の `components/session-controls.tsx` の写し（Gasho.Web de26cba）。Gasho から始めたセッションの入力欄の、モデルの横の操作:
// effort の段階、そのすぐ右のツール（Ultracode と Fast。Beta 機能 prompt-tools が Off のときは、Ultracode は effort のメニューの
// 中）と、バックグラウンドで実行中の一覧を出し隠しするボタン。メニューで選んだものは、次の発言を送るときに（このセッションだけ）
// 切り替える。

/** 入力欄の道具のボタンの文字（`text-[13px] font-medium`）。 */
@Composable
internal fun toolText() = GashoTheme.type.sm.copy(fontSize = 13.sp, lineHeight = 19.5.sp).medium

/**
 * 入力欄の道具のボタン（EasyUI の PromptInput のモデルのボタンと同じ: `h-10 rounded-xl px-2 text-[13px] font-medium
 * text-neutral-500 disabled:opacity-40 sm:h-9 sm:px-2.5`）。[on] のあいだ（メニューを開いている・一覧を出している）は `bg-white/[0.07]
 * text-neutral-100`。
 */
@Composable
internal fun ToolButton(
    on: Boolean,
    enabled: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.(ink: Color) -> Unit,
) {
    val tw = GashoTheme.tailwind
    val ink = if (on) tw.neutral100 else tw.neutral500
    val shape = RoundedCornerShape(14.dp)
    val sm = atLeastSm()
    Row(
        modifier
            .height(if (sm) 36.dp else 40.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .then(if (on) Modifier.background(tw.white.copy(alpha = 0.07f)) else Modifier)
            .tappable(enabled = enabled, onClick = onClick, widenTouch = false)
            .semantics { contentDescription = label }
            .padding(horizontal = if (sm) 10.dp else 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content(ink) }
}

/** 選んだものがセッションの今と違う印。送るときに切り替える（`PendingDot`: `absolute top-1.5 right-1 size-1.5 bg-amber-400`）。 */
@Composable
private fun PendingDot(modifier: Modifier) {
    Box(modifier.size(6.dp).clip(CircleShape).background(GashoTheme.tailwind.amber400))
}

/** メニューのスイッチ（Ultracode・Fast）: 次の発言に選んだもの（[value]）と、セッションが使っているか（[current]）。 */
class ToggleChoice(val value: Boolean, val current: Boolean, val onChange: (Boolean) -> Unit) {
    /** 選んだものがセッションの今と違う（送るときに切り替える）。 */
    val pending: Boolean get() = value != current
}

/**
 * effort の段階（5 つから 1 つ）を選ぶメニュー（`EffortPicker`）。[ultracode] があれば、同じメニューで Ultracode を入れ切りし
 * （メニューは開いたまま）、入れているあいだはボタンにも出す。
 */
@Composable
internal fun EffortPicker(value: EffortLevel?, current: EffortLevel?, onChange: (EffortLevel) -> Unit, ultracode: ToggleChoice?, enabled: Boolean) {
    val tw = GashoTheme.tailwind
    val selected = EFFORTS.firstOrNull { it.id == value }
    val effortPending = value != null && value != current
    val ultraOn = ultracode?.value == true
    val ultraPending = ultracode?.pending == true
    val pending = effortPending || ultraPending
    var open by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val label = "Effort：${selected?.name ?: "不明"}${if (ultraOn) "・Ultracode オン" else ""}${if (pending) "（送るときに切り替えます）" else ""}"
    Box {
        ToolButton(open, enabled, label, { open = !open }, Modifier.onGloballyPositioned { bounds = it.boundsInRoot() }) { ink ->
            Icon(Lucide.Gauge, contentDescription = null, size = 16.dp, tint = ink)
            Text(selected?.name ?: "Effort", style = toolText(), color = ink, maxLines = 1)
            if (ultraOn) Icon(Lucide.Workflow, contentDescription = null, size = 14.dp, tint = ultracodeInk())
            // スマホは道具の行に余裕が無いので、Web と同じく下向きの印を出さない（`hidden sm:block`）。
            if (atLeastSm()) Icon(Lucide.ChevronDown, contentDescription = null, size = 14.dp, tint = ink)
        }
        if (pending) PendingDot(Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = 6.dp))
    }
    if (open) {
        Popover(
            anchor = bounds,
            onDismiss = { open = false },
            side = PopoverSide.Top,
            align = PopoverAlign.Start,
            width = 256.dp,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp),
            label = "Effort",
            // Web は Radix の DropdownMenu（押し始めで閉じる）。
            closeOnPressStart = true,
            look = PopoverLook.Panel,
            gap = 8.dp,
        ) {
            Text("Effort", Modifier.padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 6.dp), style = GashoTheme.type.xs, color = tw.neutral500)
            for (e in EFFORTS) {
                MenuRow(
                    role = Role.RadioButton,
                    checked = e.id == value,
                    onClick = {
                        onChange(e.id)
                        open = false
                    },
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(e.name, style = GashoTheme.type.sm.medium, color = tw.neutral100)
                            if (e.id == current) NowBadge(false)
                        }
                        Text(e.description, style = menuNote(), color = tw.neutral500)
                    }
                    if (e.id == value) Icon(Lucide.Check, contentDescription = null, size = 16.dp, tint = tw.neutral100)
                }
            }
            if (ultracode != null) {
                Box(Modifier.padding(horizontal = 4.dp, vertical = 6.dp).fillMaxWidth().height(1.dp).background(tw.white.copy(alpha = 0.08f)))
                // 開いたまま: そのあとに effort を選べる。
                UltracodeRow(ultracode)
            }
        }
    }
}

/** Ultracode の色（アイコンは `text-violet-300`、スイッチは `bg-violet-500`）と Fast の色（`text-cyan-300`、`bg-cyan-500`）。 */
@Composable
private fun ultracodeInk() = GashoTheme.tailwind.violet300

@Composable
private fun fastInk() = GashoTheme.tailwind.cyan300

/**
 * ツールのボタンの読み上げの名前（「ツール：Ultracode・Fast オン（送るときに切り替えます）」）。オンのものが無ければ「ツール」。
 */
internal fun toolsLabel(ultracode: ToggleChoice?, fast: ToggleChoice?): String {
    val on = listOfNotNull("Ultracode".takeIf { ultracode?.value == true }, "Fast".takeIf { fast?.value == true })
    val pending = ultracode?.pending == true || fast?.pending == true
    return "ツール${if (on.isEmpty()) "" else "：${on.joinToString("・")} オン"}${if (pending) "（送るときに切り替えます）" else ""}"
}

/**
 * Effort の右のツールのボタンとメニュー（`ToolsPicker`、Beta 機能 prompt-tools）。メニューの見出しは「ツール」で、[ultracode] と
 * [fast] のうち選べるもののスイッチを並べる（押してもメニューは閉じない）。オンのものは、ボタンにも小さなアイコンで出す。
 */
@Composable
internal fun ToolsPicker(ultracode: ToggleChoice?, fast: ToggleChoice?, enabled: Boolean) {
    val tw = GashoTheme.tailwind
    val pending = ultracode?.pending == true || fast?.pending == true
    var open by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    Box {
        ToolButton(open, enabled, toolsLabel(ultracode, fast), { open = !open }, Modifier.onGloballyPositioned { bounds = it.boundsInRoot() }) { ink ->
            Icon(Lucide.SlidersHorizontal, contentDescription = null, size = 16.dp, tint = ink)
            if (ultracode?.value == true) Icon(Lucide.Workflow, contentDescription = null, size = 14.dp, tint = ultracodeInk())
            if (fast?.value == true) Icon(Lucide.Zap, contentDescription = null, size = 14.dp, tint = fastInk())
            if (atLeastSm()) Icon(Lucide.ChevronDown, contentDescription = null, size = 14.dp, tint = ink)
        }
        if (pending) PendingDot(Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = 6.dp))
    }
    if (open) {
        Popover(
            anchor = bounds,
            onDismiss = { open = false },
            side = PopoverSide.Top,
            align = PopoverAlign.Start,
            width = 256.dp,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp),
            label = "ツール",
            closeOnPressStart = true,
            look = PopoverLook.Panel,
            gap = 8.dp,
        ) {
            Text("ツール", Modifier.padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 6.dp), style = GashoTheme.type.xs, color = tw.neutral500)
            if (ultracode != null) UltracodeRow(ultracode)
            if (fast != null) {
                ToggleRow(fast, Lucide.Zap, fastInk(), GashoTheme.tailwind.cyan500, "Fast", "出力を速くする（このセッションだけ。使用量のクレジットを使う）")
            }
        }
    }
}

/** メニューの Ultracode のスイッチ。 */
@Composable
private fun UltracodeRow(choice: ToggleChoice) =
    ToggleRow(choice, Lucide.Workflow, ultracodeInk(), GashoTheme.tailwind.violet500, "Ultracode", "どの作業も複数のエージェントで進める（このセッションだけ）")

/**
 * メニューのスイッチの行。オンなら [icon] を [ink] で、スイッチを [track] で描き、セッションが使っていれば「いまオン」、選んだものが今と違えば説明の代わりに
 * 「送るときに切り替えます」。押してもメニューは閉じない。
 */
@Composable
private fun ToggleRow(
    choice: ToggleChoice,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    ink: Color,
    track: Color,
    name: String,
    description: String,
) {
    val tw = GashoTheme.tailwind
    MenuRow(role = Role.Switch, checked = choice.value, onClick = { choice.onChange(!choice.value) }) {
        Icon(icon, contentDescription = null, size = 16.dp, tint = if (choice.value) ink else tw.neutral500)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = GashoTheme.type.sm.medium, color = tw.neutral100)
                if (choice.current) NowBadge(true)
            }
            Text(if (choice.pending) "送るときに切り替えます" else description, style = menuNote(), color = tw.neutral500)
        }
        SwitchLook(choice.value, track)
    }
}

/**
 * メニューの説明の文字（`text-[12px]`）。行の高さは、周りの `text-sm` の比（1.25 / 0.875）を 12px に掛けた 17.1px
 * （Tailwind 4 の `text-sm` は、行の高さを単位の無い比で決めるので、字の大きさを変えた子にもその比が効く）。
 */
@Composable
internal fun menuNote() = GashoTheme.type.xs.copy(lineHeight = (12f * 1.25f / 0.875f).sp)

/** メニューの項目（`ITEM`: `flex w-full items-center gap-2 rounded-xl px-2.5 py-2`）。 */
@Composable
internal fun MenuRow(role: Role, checked: Boolean, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .tappable(role = role, onClick = onClick)
            .semantics {
                selected = checked
                if (role == Role.Switch) stateDescription = if (checked) "オン" else "オフ"
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** セッションが今使っているものの札（`rounded-full bg-white/[0.08] px-1.5 py-px text-[10.5px] text-neutral-400`）。 */
@Composable
internal fun NowBadge(on: Boolean, text: String = if (on) "いまオン" else "いま") {
    val tw = GashoTheme.tailwind
    Box(Modifier.clip(CircleShape).background(tw.white.copy(alpha = 0.08f)).padding(horizontal = 6.dp, vertical = 1.dp)) {
        Text(text, style = GashoTheme.type.xs.copy(fontSize = 10.5.sp, lineHeight = 15.75.sp), color = tw.neutral400)
    }
}

/** メニューの中に描くスイッチ（`h-5 w-9 rounded-full p-0.5`、入れていれば [track]、つまみは `size-4 bg-white shadow-sm`）。 */
@Composable
private fun SwitchLook(on: Boolean, track: Color) {
    val tw = GashoTheme.tailwind
    val x by animateDpAsState(if (on) 16.dp else 0.dp)
    Box(
        Modifier
            .width(36.dp)
            .height(20.dp)
            .clip(CircleShape)
            .background(if (on) track else tw.white.copy(alpha = 0.12f))
            .padding(2.dp),
    ) {
        Box(Modifier.offset(x = x).size(16.dp).shadow(1.dp, CircleShape).background(tw.white, CircleShape))
    }
}

/**
 * 入力欄の上の「バックグラウンドで実行中」の一覧を出し隠しする（`BackgroundToggle`）。何かが動いているあいだだけ出し、その数を言う。
 */
@Composable
internal fun BackgroundToggle(count: Int, open: Boolean, onToggle: () -> Unit) {
    if (count == 0) return
    ToolButton(open, true, "バックグラウンドで実行中（$count 件）${if (open) "（一覧を隠す）" else "（一覧を出す）"}", onToggle) { ink ->
        Spinner(16.dp, GashoTheme.tailwind.sky400)
        Text(count.toString(), style = toolText().tabularNums, color = ink)
    }
}

/** 動いている印の点（`size-2 rounded-full bg-sky-400`）。`animate-ping` の広がる輪は、動きを減らす設定では出さない。 */
@Composable
internal fun PingDot(color: Color) {
    val ping = if (GashoTheme.reduceMotion) {
        null
    } else {
        rememberInfiniteTransition(label = "ping").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1_000, easing = CubicBezierEasing(0f, 0f, 0.2f, 1f))),
            label = "ping",
        )
    }
    Canvas(Modifier.size(8.dp)) {
        val r = size.minDimension / 2
        ping?.value?.let { t ->
            // `@keyframes ping`: 75% と 100% で scale(2) と opacity 0 になる。
            val p = (t / 0.75f).coerceAtMost(1f)
            drawCircle(color.copy(alpha = 0.6f * (1f - p)), r * (1f + p))
        }
        drawCircle(color, r)
    }
}

// Web の `components/background-tasks.tsx` の写し（Gasho.Web de26cba）。Claude Code がセッションのためにバックグラウンドで動かして
// いるもの（Claude が始め、手番が終わっても動き続けるシェル・監視・サブエージェント・ワークフロー）。何かが動いているあいだ入力欄の
// 上に並べ、Claude Code のバックグラウンドのタスクの一覧と同じく止められる（`session.stopTask`。止めたことは Claude に伝わる）。

private class TaskKind(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private fun taskKind(kind: BackgroundTaskKind): TaskKind = when (kind) {
    BackgroundTaskKind.Monitor -> TaskKind("監視", Lucide.Radio)
    BackgroundTaskKind.Agent -> TaskKind("サブエージェント", Lucide.Bot)
    BackgroundTaskKind.Workflow -> TaskKind("ワークフロー", Lucide.Workflow)
    else -> TaskKind("シェル", Lucide.SquareTerminal)
}

/** 止めた結果の知らせ。[error] なら赤、そうでなければ琥珀色。 */
private data class StopMessage(val text: String, val error: Boolean)

/**
 * バックグラウンドで実行中の一覧（`BackgroundTasks`）。[open] でなければ出さない（入力欄の横のボタンで出し隠しする）。[onStop] は
 * [taskId] のもの（null ならすべて）を止め、結果を返す。
 */
@Composable
internal fun BackgroundTasks(
    tasks: List<BackgroundTask>,
    connected: Boolean,
    open: Boolean,
    onStop: suspend (taskId: String?) -> CommandResult,
    modifier: Modifier = Modifier,
) {
    val tw = GashoTheme.tailwind
    val now = rememberNow(10_000)
    var stopping by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<StopMessage?>(null) }
    val scope = rememberCoroutineScope()
    // 止めた結果は、そのときの作業についてのもの: 何も動かなくなったら、あとで始まった作業には出さない。
    val idle = tasks.isEmpty()
    LaunchedEffect(idle) { if (idle) message = null }
    if (!open || tasks.isEmpty()) return

    val stop = { taskId: String? ->
        stopping = taskId ?: "all"
        message = null
        scope.launch {
            try {
                val r = onStop(taskId)
                message = when {
                    !r.ok -> StopMessage(r.error ?: "止められませんでした。", true)
                    r.warning != null -> StopMessage(r.warning!!, false)
                    else -> null
                }
            } finally {
                stopping = null
            }
        }
        Unit
    }
    val disabled = !connected || stopping != null
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .shadow(12.dp, shape, clip = false, ambientColor = tw.black, spotColor = tw.black)
            .ring(tw.white.copy(alpha = 0.1f), 18.dp)
            .clip(shape)
            .background(GashoTheme.colors.popover)
            .semantics { contentDescription = "バックグラウンドで実行中" },
    ) {
        Row(
            Modifier.heightIn(min = 40.dp).padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PingDot(tw.sky400)
            Text("バックグラウンドで実行中", style = GashoTheme.type.xs.medium, color = tw.neutral400, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.semantics { contentDescription = "${tasks.size} 件" }) { NowBadge(false, tasks.size.toString()) }
            Box(Modifier.weight(1f))
            if (tasks.size > 1) {
                StopButton(if (stopping == "all") "止めています…" else "すべて止める", tw.neutral500, ring = false, enabled = !disabled) { stop(null) }
            }
        }
        Column(Modifier.heightIn(max = 176.dp).verticalScroll(rememberScrollState()).padding(start = 6.dp, end = 6.dp, bottom = 6.dp)) {
            for (t in tasks) {
                androidx.compose.runtime.key(t.id) {
                    val kind = taskKind(t.kind)
                    val since = t.startedAt?.let { "${elapsedTime(it, now)}前から" }
                    val command = t.command?.takeIf { it != t.title }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val tile = RoundedCornerShape(10.dp)
                        Box(
                            Modifier.size(32.dp).ring(tw.white.copy(alpha = 0.06f), 10.dp).clip(tile).background(tw.white.copy(alpha = 0.05f)),
                            contentAlignment = Alignment.Center,
                        ) { Icon(kind.icon, contentDescription = kind.label, size = 16.dp, tint = tw.neutral300) }
                        // 行の高さは、ページの既定の 1.5 倍（まわりに `text-sm` が無い）。
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = GashoTheme.type.sm.copy(fontSize = 13.5.sp, lineHeight = (13.5f * 1.5f).sp).medium, color = tw.neutral100, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                buildAnnotatedString {
                                    append(listOfNotNull(kind.label, since).joinToString(" · "))
                                    if (command != null) {
                                        append(" · ")
                                        withStyle(SpanStyle(fontFamily = GashoTheme.type.mono, fontSize = 11.5.sp)) { append(command) }
                                    }
                                },
                                style = GashoTheme.type.xs.copy(lineHeight = 18.sp),
                                color = tw.neutral500,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        StopButton(if (stopping == t.id) "止めています…" else "止める", tw.neutral300, ring = true, enabled = !disabled) { stop(t.id) }
                    }
                }
            }
        }
        message?.let { m ->
            Text(
                m.text,
                Modifier
                    .fillMaxWidth()
                    .drawBehind { drawRect(tw.white.copy(alpha = 0.06f), size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                style = GashoTheme.type.xs,
                color = if (m.error) tw.red400 else tw.amber400,
            )
        }
    }
}

/** 止めるボタン（`STOP`: `h-8 rounded-lg px-2.5 text-[12.5px] font-medium disabled:opacity-40`）。 */
@Composable
private fun StopButton(text: String, ink: Color, ring: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val tw = GashoTheme.tailwind
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .height(32.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .then(if (ring) Modifier.ring(tw.white.copy(alpha = 0.08f), 10.dp) else Modifier)
            .clip(shape)
            .tappable(enabled = enabled, onClick = onClick, widenTouch = false)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = GashoTheme.type.xs.copy(fontSize = 12.5.sp, lineHeight = 17.5.sp).medium, color = ink, maxLines = 1)
    }
}
