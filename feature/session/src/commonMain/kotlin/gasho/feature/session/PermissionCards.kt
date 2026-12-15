// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.markdown.MarkdownText
import gasho.core.designsystem.medium
import gasho.core.designsystem.relaxed
import gasho.core.protocol.AgentKind
import gasho.core.protocol.AskedQuestion
import gasho.core.protocol.PermissionDecision
import gasho.core.protocol.PermissionRequestInfo
import gasho.core.protocol.PlanMode
import gasho.core.protocol.QuestionAnswer
import gasho.core.protocol.ScreenAsk
import gasho.core.protocol.ScreenLevel
import gasho.core.state.levelText
import gasho.core.state.worktree.agentSpeaker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Web の `components/permission-card.tsx` の写し（Gasho.Web de26cba）。セッションが待っている権限の確認（Claude Code の
// PermissionRequest の hook）に、ここから答える。そのあいだ Claude Code は自分のダイアログを出していて、そちらで答えた確認は、
// ひとりでに一覧から消える。Claude の質問（AskUserQuestion）と承認する計画（ExitPlanMode）は、それぞれのカードで答える。Claude Code は
// 答えか計画が無いと受け取らない（「許可」だけでは、ダイアログが開いたまま残る）。
// 画面の道具の問い（`screen` のある問い。Beta 機能 senju）も、自分のカードで答える（ScreenCard。Gasho.Web c356dfa）。

/** 確認への答え（`permission.answer` の `decision` 以下）。 */
data class PermissionReply(
    val decision: PermissionDecision,
    val answers: List<QuestionAnswer>? = null,
    val mode: PlanMode? = null,
    val message: String? = null,
)

/** 確認に答える。答えられなければ理由を返す。 */
typealias AnswerPermission = suspend (permissionId: String, reply: PermissionReply) -> String?

/**
 * セッションが待っている確認のカード（`PermissionRequests`、`mb-2 min-h-0 space-y-2 overflow-y-auto`）。カードと入力欄が会話の
 * 高さより高くなると（横にしたスマホ、いくつも同時に来た）、この一覧が縮んでスクロールする。入力欄の高さは変えない。
 * [screens]: Beta 機能 senju が有効か。Off のときは、`screen` のある問いも、ふつうの権限の確認のカードで出す（gasho-daemon は
 * Off のときこの問いを出さない前提。答えられずに止まるのを避ける）。[holders]: `screen.holder` のある問いの、今その端末を
 * 操作しているセッションの名前（問いの id ごと）。
 */
@Composable
internal fun PermissionRequests(
    requests: List<PermissionRequestInfo>,
    agent: AgentKind,
    connected: Boolean,
    onAnswer: AnswerPermission,
    modifier: Modifier = Modifier,
    screens: Boolean = false,
    holders: Map<String, String> = emptyMap(),
) {
    if (requests.isEmpty()) return
    Column(modifier.padding(bottom = 8.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (r in requests) {
            androidx.compose.runtime.key(r.id) {
                val questions = r.questions
                val plan = r.plan
                val screen = r.screen
                when {
                    screens && screen != null -> ScreenCard(r, screen, holders[r.id], agent, connected, onAnswer)
                    questions != null -> QuestionCard(r, questions, agent, connected, onAnswer)
                    plan != null -> PlanCard(r, plan, connected, onAnswer)
                    else -> PermissionCard(r, agent, connected, onAnswer)
                }
            }
        }
    }
}

/** カードの枠（`rounded-xl border bg-neutral-900/90 text-sm shadow-lg backdrop-blur-xl`）。枠の色は種類で変える。 */
@Composable
private fun Card(border: Color, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(GashoTheme.tailwind.neutral900.copy(alpha = 0.9f))
            .cssBorder(border, shape),
    ) { content() }
}

/**
 * 答えを送る（`useAnswer`）。[sending]: カードのどの答えを送っている途中か（そのボタンが「送信中…」と言う）。[sent]: 答えを
 * 受け取ってもらい、カードが消えるのを待っている（発言として答える質問は、ダイアログが閉じてから消える）。しばらくたっても残って
 * いれば、答え直せる。
 */
@Stable
private class AnswerState {
    var sending by mutableStateOf<String?>(null)
    var sent by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
}

@Composable
private fun rememberAnswer(permissionId: String, connected: Boolean, onAnswer: AnswerPermission): Pair<AnswerState, (String, PermissionReply) -> Unit> {
    val state = remember(permissionId) { AnswerState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(state.sent) {
        if (!state.sent) return@LaunchedEffect
        delay(15_000)
        state.sent = false
    }
    val send = { which: String, reply: PermissionReply ->
        if (connected && state.sending == null && !state.sent) {
            state.sending = which
            state.error = null
            scope.launch {
                val error = onAnswer(permissionId, reply)
                // 答えたら、確認はセッションの一覧から消え、このカードも消える。
                if (error == null) state.sent = true else state.error = error
                state.sending = null
            }
        }
    }
    return state to send
}

private fun AnswerState.disabled(connected: Boolean) = !connected || sending != null || sent

/** カードのボタンの見た目（`BUTTON`・`PRIMARY`・`SECONDARY`・`QUIET`、拒否は `text-red-400`、文を添えて断るのは赤の地）。 */
private enum class CardButtonKind { Primary, Secondary, Quiet, Deny, Refuse }

/** カードのボタン（`rounded-lg px-3 py-1.5 text-xs font-medium disabled:opacity-50`）。 */
@Composable
private fun CardButton(text: String, kind: CardButtonKind, enabled: Boolean, onClick: () -> Unit, label: String? = null) {
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    val shape = RoundedCornerShape(10.dp)
    val (fill, ink) = when (kind) {
        CardButtonKind.Primary -> colors.primary to colors.primaryForeground
        CardButtonKind.Secondary -> tw.white.copy(alpha = 0.08f) to colors.foreground
        CardButtonKind.Quiet -> tw.black.copy(alpha = 0f) to colors.mutedForeground
        CardButtonKind.Deny -> tw.black.copy(alpha = 0f) to tw.red400
        // 文を添えて断るボタン（`bg-red-500/15 text-red-300`）。
        CardButtonKind.Refuse -> tw.red500.copy(alpha = 0.15f) to tw.red300
    }
    Box(
        Modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape)
            .background(fill)
            .tappable(enabled = enabled, onClick = onClick)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(text, style = GashoTheme.type.xs.medium, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** ボタンの行（`flex flex-wrap items-center gap-2`）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Buttons(modifier: Modifier, content: @Composable () -> Unit) {
    FlowRow(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun Note(text: String, color: Color = GashoTheme.colors.mutedForeground) {
    Text(text, style = GashoTheme.type.xs, color = color)
}

/** 権限の確認（`PermissionCard`）。 */
@Composable
private fun PermissionCard(r: PermissionRequestInfo, agent: AgentKind, connected: Boolean, onAnswer: AnswerPermission) {
    val (answer, send) = rememberAnswer(r.id, connected, onAnswer)
    val disabled = answer.disabled(connected)
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    // 答えを伝えられない gasho-daemon からの質問や計画。「許可」すると、確認を使い切ってしまう。
    val unanswerable = r.toolName == "AskUserQuestion" || r.toolName == "ExitPlanMode"
    var open by remember { mutableStateOf(false) }
    Card(tw.amber500.copy(alpha = 0.4f)) {
        Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Lucide.ShieldExclamationPoint, contentDescription = null, modifier = Modifier.padding(top = 2.dp), size = 16.dp, tint = tw.amber400)
            Column(Modifier.weight(1f)) {
                val title = when (r.toolName) {
                    "AskUserQuestion" -> "${agentSpeaker(agent)} からの質問"
                    "ExitPlanMode" -> "計画の承認"
                    else -> "権限の確認"
                }
                Text(title, style = GashoTheme.type.xs, color = tw.amber300)
                // MCP のツールの長い名前は、会話の畳みと同じく「…」で切る（スマホの幅を超えない）。
                Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    val mono = GashoTheme.type.sm.copy(fontFamily = GashoTheme.type.mono)
                    Text(r.toolName, Modifier.weight(1f, fill = false), style = mono.medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    r.summary?.let {
                        Text(it, Modifier.weight(1f).padding(bottom = 1.dp), style = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono), color = colors.mutedForeground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp)) {
            val turn by animateFloatAsState(if (open) 90f else 0f)
            Row(
                Modifier.tappable(role = Role.Button, onClick = { open = !open }).semantics { contentDescription = if (open) "入力を閉じる" else "入力を開く" },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Lucide.ChevronRight, contentDescription = null, modifier = Modifier.rotate(turn), size = 14.dp, tint = colors.mutedForeground)
                Text("入力", style = GashoTheme.type.xs, color = colors.mutedForeground)
            }
            if (open) Pre(r.input, Modifier.padding(top = 4.dp))
        }
        if (unanswerable) {
            Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
                Note("この working server の gasho-daemon は古いため、Gasho からは答えられません。端末か公式アプリで答えてください。")
            }
        }
        Buttons(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp)) {
            if (!unanswerable) {
                CardButton(if (answer.sending == "allow") "送信中…" else "許可", CardButtonKind.Primary, !disabled, { send("allow", PermissionReply(PermissionDecision.Allow)) })
            }
            val always = r.always
            if (!unanswerable && always != null) {
                CardButton(
                    if (answer.sending == "always") "送信中…" else "今後も許可（$always）",
                    CardButtonKind.Secondary,
                    !disabled,
                    { send("always", PermissionReply(PermissionDecision.Always)) },
                )
            }
            CardButton(
                when {
                    answer.sending == "deny" -> "送信中…"
                    r.toolName == "AskUserQuestion" -> "答えずに止める"
                    else -> "拒否"
                },
                CardButtonKind.Deny,
                !disabled,
                { send("deny", PermissionReply(PermissionDecision.Deny)) },
            )
            answer.error?.let { Note(it, tw.red400) }
        }
    }
}

/**
 * 入力・計画・選択肢の見本を、打ったままの等幅の文字で（`max-h-60 overflow-auto rounded-md bg-black/30 px-2.5 py-2 font-mono
 * text-[11px] leading-relaxed text-foreground/80`）。
 */
@Composable
private fun Pre(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(max = 240.dp)
            .clip(shape)
            .background(GashoTheme.tailwind.black.copy(alpha = 0.3f))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        val style = GashoTheme.type.xs.copy(fontSize = 11.sp, fontFamily = GashoTheme.type.mono).relaxed
        Text(text, style = style, color = GashoTheme.colors.foreground.copy(alpha = 0.8f))
    }
}

/** 1 つの問いで選んでいるもの: 選択肢（番号）と、その下に書いた答えを選んでいるか。 */
private data class Choice(val picked: List<Int> = emptyList(), val other: Boolean = false, val text: String = "")

/** 問いに送る答え。まだ答えが無ければ null。 */
private fun answerOf(c: Choice): QuestionAnswer? {
    val text = if (c.other) c.text.trim() else ""
    if (c.picked.isEmpty() && text.isEmpty()) return null
    return QuestionAnswer(c.picked, text.ifEmpty { null })
}

/** Claude の質問（`QuestionCard`）。問いごとの選択肢と、端末と同じく自分の言葉で答える欄。 */
@Composable
private fun QuestionCard(r: PermissionRequestInfo, questions: List<AskedQuestion>, agent: AgentKind, connected: Boolean, onAnswer: AnswerPermission) {
    val (answer, send) = rememberAnswer(r.id, connected, onAnswer)
    val disabled = answer.disabled(connected)
    val tw = GashoTheme.tailwind
    val choices = remember(r.id) { mutableStateListOf<Choice>().apply { repeat(questions.size) { add(Choice()) } } }
    val answers = questions.indices.map { answerOf(choices.getOrElse(it) { Choice() }) }
    val complete = answers.all { it != null }
    Card(tw.sky500.copy(alpha = 0.4f)) {
        Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.MessageCircleQuestionMark, contentDescription = null, size = 16.dp, tint = tw.sky400)
            Text("${agentSpeaker(agent)} からの質問", style = GashoTheme.type.xs, color = tw.sky300)
        }
        if (r.answerAsMessage == true) {
            Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp)) {
                Note("この質問には、Gasho から直接は答えられません。答えると、端末の質問を閉じてから、答えを次の発言として Claude に送ります。")
            }
        }
        // 問いは、カードの中で画面の高さの 45% までに収めてスクロールする（`max-h-[45vh]`）。
        Column(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp).heightIn(max = screenHeight() * 0.45f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            questions.forEachIndexed { i, q ->
                QuestionField(q, choices.getOrElse(i) { Choice() }, disabled) { change -> choices[i] = change(choices[i]) }
            }
        }
        Buttons(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 10.dp)) {
            CardButton(
                if (answer.sending == "answer") "送信中…" else "回答する",
                CardButtonKind.Primary,
                !disabled && complete,
                { send("answer", PermissionReply(PermissionDecision.Allow, answers = answers.filterNotNull())) },
                label = if (complete) null else "回答する（すべての質問に答えてください）",
            )
            CardButton(if (answer.sending == "stop") "送信中…" else "答えずに止める", CardButtonKind.Quiet, !disabled, { send("stop", PermissionReply(PermissionDecision.Deny)) })
            if (answer.sent) Note("送りました")
            answer.error?.let { Note(it, tw.red400) }
        }
    }
}

/** 1 つの問い（`QuestionField`）。1 つだけ選ぶ問いは選択肢か書いた答えのどれか 1 つ、いくつも選べる問いはどれでも。 */
@Composable
private fun QuestionField(q: AskedQuestion, choice: Choice, disabled: Boolean, onChange: ((Choice) -> Choice) -> Unit) {
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    val multi = q.multiSelect == true
    val pick = { k: Int ->
        onChange { c ->
            if (multi) c.copy(picked = if (k in c.picked) c.picked - k else (c.picked + k).sorted()) else c.copy(picked = listOf(k), other = false)
        }
    }
    val chooseOther = { on: Boolean -> onChange { c -> c.copy(other = on, picked = if (on && !multi) emptyList() else c.picked) } }
    val single = if (!multi && choice.picked.size == 1) choice.picked[0] else null
    val preview = single?.let { q.options.getOrNull(it)?.preview }
    Column(Modifier.alpha(if (disabled) 0.5f else 1f)) {
        q.header?.let {
            Box(Modifier.padding(bottom = 4.dp).clip(RoundedCornerShape(6.dp)).background(tw.sky500.copy(alpha = 0.15f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                Text(it, style = GashoTheme.type.xs.copy(fontSize = 11.sp, lineHeight = 16.sp).medium, color = tw.sky300)
            }
        }
        Text(q.question, style = GashoTheme.type.sm.medium)
        if (multi) Text("いくつでも選べます", Modifier.padding(top = 2.dp), style = GashoTheme.type.xs.copy(fontSize = 11.sp), color = colors.mutedForeground)
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            q.options.forEachIndexed { k, o ->
                val on = k in choice.picked
                Row(
                    Modifier
                        .fillMaxWidth()
                        .optionBox(on)
                        .tappable(enabled = !disabled, role = if (multi) Role.Checkbox else Role.RadioButton, onClick = { pick(k) })
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ChoiceMark(on, multi, Modifier.padding(top = 2.dp))
                    Column(Modifier.weight(1f)) {
                        Text(o.label, style = GashoTheme.type.sm)
                        o.description?.let { Text(it, Modifier.padding(top = 2.dp), style = GashoTheme.type.xs, color = colors.mutedForeground) }
                    }
                }
            }
            OtherAnswer(q, choice, multi, disabled, chooseOther, onChange)
        }
        preview?.let { Pre(it, Modifier.padding(top = 8.dp)) }
    }
}

/** 選択肢の枠（`rounded-lg border`。選んでいれば `border-sky-400/60 bg-sky-500/10`）。 */
@Composable
private fun Modifier.optionBox(on: Boolean): Modifier {
    val tw = GashoTheme.tailwind
    val shape = RoundedCornerShape(10.dp)
    return clip(shape)
        .then(if (on) Modifier.background(tw.sky500.copy(alpha = 0.1f)) else Modifier)
        .cssBorder(if (on) tw.sky400.copy(alpha = 0.6f) else GashoTheme.colors.border, shape)
}

/** 「その他（自分の言葉で答える）」。1 行で、書いた分だけ伸びる。書くと、それを選ぶ。 */
@Composable
private fun OtherAnswer(
    q: AskedQuestion,
    choice: Choice,
    multi: Boolean,
    disabled: Boolean,
    chooseOther: (Boolean) -> Unit,
    onChange: ((Choice) -> Choice) -> Unit,
) {
    val state = rememberTextFieldState(choice.text)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            onChange { c -> if (text.isNotBlank()) c.copy(text = text, other = true, picked = if (multi) c.picked else emptyList()) else c.copy(text = text) }
        }
    }
    Row(
        Modifier.fillMaxWidth().optionBox(choice.other).padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ChoiceMark(
            choice.other,
            multi,
            Modifier
                .padding(top = 8.dp)
                .tappable(enabled = !disabled, role = if (multi) Role.Checkbox else Role.RadioButton, onClick = { chooseOther(if (multi) !choice.other else true) })
                .semantics { contentDescription = "その他（自分の言葉で答える）" },
        )
        Field(
            state,
            label = "${q.header ?: q.question}：自分の言葉で答える",
            placeholder = "その他（自分の言葉で答える）",
            enabled = !disabled,
            minHeight = 32.dp,
            maxHeight = 160.dp,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * ブラウザーのラジオボタンとチェックボックス（`size-4 accent-sky-400`）。選んでいなければ白い地に灰色の縁、選んでいれば sky-400。
 * 押すのは、それを含む行。
 */
@Composable
private fun ChoiceMark(on: Boolean, multi: Boolean, modifier: Modifier = Modifier) {
    val tw = GashoTheme.tailwind
    Canvas(modifier.size(16.dp)) {
        val r = size.minDimension / 2
        val line = 1.dp.toPx()
        if (!multi) {
            if (on) {
                drawCircle(tw.sky400, r)
                drawCircle(tw.white, r * 0.62f)
                drawCircle(tw.sky400, r * 0.42f)
            } else {
                drawCircle(tw.white, r)
                drawCircle(tw.neutral400, r - line / 2, style = Stroke(line))
            }
        } else {
            val corner = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
            if (on) {
                drawRoundRect(tw.sky400, cornerRadius = corner)
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * 0.25f, size.height * 0.52f)
                    lineTo(size.width * 0.43f, size.height * 0.7f)
                    lineTo(size.width * 0.76f, size.height * 0.32f)
                }
                drawPath(path, tw.white, style = Stroke(1.8.dp.toPx()))
            } else {
                drawRoundRect(tw.white, cornerRadius = corner)
                drawRoundRect(tw.neutral400, topLeft = androidx.compose.ui.geometry.Offset(line / 2, line / 2), size = androidx.compose.ui.geometry.Size(size.width - line, size.height - line), cornerRadius = corner, style = Stroke(line))
            }
        }
    }
}

/**
 * カードの中の書く欄（`FIELD`: `w-full rounded-lg border border-border bg-black/30 px-2.5 py-1.5 text-sm
 * placeholder:text-muted-foreground focus:border-border-hover`）。書いた分だけ伸び、[maxHeight] を超えたらスクロールする。
 */
@Composable
private fun Field(
    state: TextFieldState,
    label: String,
    placeholder: String,
    enabled: Boolean,
    minHeight: Dp,
    maxHeight: Dp,
    modifier: Modifier = Modifier,
    focus: FocusRequester? = null,
) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(10.dp)
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        state = state,
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .then(if (focus != null) Modifier.focusRequester(focus) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = label },
        enabled = enabled,
        textStyle = GashoTheme.type.sm.copy(color = colors.foreground),
        lineLimits = TextFieldLineLimits.MultiLine(),
        cursorBrush = SolidColor(colors.foreground),
        decorator = { field ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight, max = maxHeight)
                    .clip(shape)
                    .background(GashoTheme.tailwind.black.copy(alpha = 0.3f))
                    .border(1.dp, if (focused) colors.borderHover else colors.border, shape)
                    // `px-2.5 py-1.5` と、その外の 1px の枠線。
                    .padding(horizontal = 11.dp, vertical = 7.dp),
            ) {
                if (state.text.isEmpty()) Text(placeholder, style = GashoTheme.type.sm, color = colors.mutedForeground)
                field()
            }
        },
    )
}

/** 承認する計画（`PlanCard`）。端末と同じ進め方を選べる。 */
@Composable
private fun PlanCard(r: PermissionRequestInfo, plan: String, connected: Boolean, onAnswer: AnswerPermission) {
    val (answer, send) = rememberAnswer(r.id, connected, onAnswer)
    val disabled = answer.disabled(connected)
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    var revising by remember { mutableStateOf(false) }
    val feedback = rememberTextFieldState()
    val focus = remember { FocusRequester() }
    val revise = {
        val text = feedback.text.toString().trim()
        if (!disabled && text.isNotEmpty()) send("revise", PermissionReply(PermissionDecision.Deny, message = text))
    }
    Card(tw.violet500.copy(alpha = 0.4f)) {
        Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.ClipboardList, contentDescription = null, size = 16.dp, tint = tw.violet400)
            Text("計画の承認", style = GashoTheme.type.xs, color = tw.violet300)
        }
        Box(Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp)) { Note("Claude が計画を立てました。この計画で進めますか？") }
        val box = RoundedCornerShape(10.dp)
        Box(
            Modifier
                .padding(start = 12.dp, end = 12.dp, top = 8.dp)
                .fillMaxWidth()
                .heightIn(max = screenHeight() * 0.4f)
                .clip(box)
                .background(tw.black.copy(alpha = 0.2f))
                .cssBorder(colors.border, box)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) { MarkdownText(plan) }
        if (revising) {
            LaunchedEffect(Unit) { focus.requestFocus() }
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
                Field(
                    feedback,
                    label = "計画の直してほしいところ",
                    placeholder = "直してほしいところを書いてください。Claude は計画を立て直します",
                    enabled = !disabled,
                    minHeight = 84.dp,
                    maxHeight = 240.dp,
                    modifier = Modifier.fillMaxWidth(),
                    focus = focus,
                )
                Buttons(Modifier.padding(top = 8.dp)) {
                    CardButton(if (answer.sending == "revise") "送信中…" else "送る", CardButtonKind.Primary, !disabled && feedback.text.isNotBlank(), revise)
                    CardButton("戻る", CardButtonKind.Quiet, !disabled, { revising = false })
                    answer.error?.let { Note(it, tw.red400) }
                }
            }
        } else {
            Buttons(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
                CardButton(if (answer.sending == "auto") "送信中…" else "はい、auto モードで進める", CardButtonKind.Primary, !disabled, { send("auto", PermissionReply(PermissionDecision.Allow, mode = PlanMode.Auto)) })
                CardButton(
                    if (answer.sending == "default") "送信中…" else "はい、編集はその都度承認する",
                    CardButtonKind.Secondary,
                    !disabled,
                    { send("default", PermissionReply(PermissionDecision.Allow, mode = PlanMode.Default)) },
                )
                CardButton("直してほしいところを伝える", CardButtonKind.Secondary, !disabled, { revising = true })
                CardButton(if (answer.sending == "stop") "送信中…" else "止める", CardButtonKind.Quiet, !disabled, { send("stop", PermissionReply(PermissionDecision.Deny)) })
                answer.error?.let { Note(it, tw.red400) }
            }
        }
    }
}

/**
 * 画面の道具の問い（`ScreenCard`。`PermissionRequestInfo.screen`）：端末と段を出し、「今回だけ」（allow）、「このセッションのあいだ」
 * （always。説明は問いの `always` の文）、「断る」（deny。添えた文はエージェントに伝わる）で答える。ほかのセッションがその端末を
 * 操作しているとき（`holder`）は「今回だけ」を出さず、always を「このセッションに移す」にする。[holderName] は、そのセッションの名前。
 */
@Composable
private fun ScreenCard(
    r: PermissionRequestInfo,
    screen: ScreenAsk,
    holderName: String?,
    agent: AgentKind,
    connected: Boolean,
    onAnswer: AnswerPermission,
) {
    val (answer, send) = rememberAnswer(r.id, connected, onAnswer)
    val disabled = answer.disabled(connected)
    val tw = GashoTheme.tailwind
    val holder = screen.holder
    val level = levelText(screen.level)
    val speaker = agentSpeaker(agent)
    var refusing by remember(r.id) { mutableStateOf(false) }
    val reason = rememberTextFieldState()
    val focus = remember { FocusRequester() }
    val refuse = {
        if (!disabled) send("deny", PermissionReply(PermissionDecision.Deny, message = reason.text.toString().trim().ifEmpty { null }))
    }
    Card(tw.amber500.copy(alpha = 0.4f)) {
        Row(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp).semantics { contentDescription = "画面の許可" },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Lucide.MonitorSmartphone, contentDescription = null, modifier = Modifier.padding(top = 2.dp), size = 16.dp, tint = tw.amber400)
            Column(Modifier.weight(1f)) {
                Text("画面の許可", style = GashoTheme.type.xs, color = tw.amber300)
                Text("${screen.deviceName} の画面を$level", Modifier.padding(top = 2.dp), style = GashoTheme.type.sm.medium)
                when {
                    holder != null -> Box(Modifier.padding(top = 4.dp)) {
                        Note("今は「${holderName ?: holder.name ?: holder.sessionId.take(8)}」が操作しています。このセッションに移すと、あちらは操作できなくなります。")
                    }
                    screen.level == ScreenLevel.Operate -> Box(Modifier.padding(top = 4.dp)) { Note("操作するには、見るのも含みます。") }
                }
            }
        }
        if (refusing) {
            LaunchedEffect(Unit) { focus.requestFocus() }
            Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
                Field(
                    reason,
                    label = "$speaker に伝えること",
                    placeholder = "断る理由や、代わりにしてほしいことを $speaker に伝えます（書かなくても断れます）",
                    enabled = !disabled,
                    minHeight = 56.dp,
                    maxHeight = 160.dp,
                    modifier = Modifier.fillMaxWidth(),
                    focus = focus,
                )
                Buttons(Modifier.padding(top = 8.dp)) {
                    CardButton(if (answer.sending == "deny") "送信中…" else "断る", CardButtonKind.Refuse, !disabled, refuse)
                    CardButton("戻る", CardButtonKind.Quiet, !disabled, { refusing = false })
                    answer.error?.let { Note(it, tw.red400) }
                }
            }
        } else {
            Buttons(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)) {
                if (holder == null) {
                    CardButton(
                        if (answer.sending == "allow") "送信中…" else "今回だけ",
                        CardButtonKind.Primary,
                        !disabled,
                        { send("allow", PermissionReply(PermissionDecision.Allow)) },
                        label = "今回だけ（この 1 回だけ許します）",
                    )
                }
                CardButton(
                    when {
                        answer.sending == "always" -> "送信中…"
                        holder != null -> "このセッションに移す"
                        else -> "このセッションのあいだ"
                    },
                    if (holder != null) CardButtonKind.Primary else CardButtonKind.Secondary,
                    !disabled,
                    { send("always", PermissionReply(PermissionDecision.Always)) },
                    label = when {
                        holder != null -> "このセッションに移す（操作する許可を、このセッションに移します）"
                        else -> "このセッションのあいだ（${r.always ?: "このセッションのあいだ、画面を$level"}）"
                    },
                )
                CardButton("断る", CardButtonKind.Deny, !disabled, { refusing = true }, label = "断る（このセッションでは聞き直しません。添えた文は $speaker に伝わります）")
                answer.error?.let { Note(it, tw.red400) }
            }
        }
    }
}

/** 画面の高さ（CSS の `vh` の 100 倍）。 */
@Composable
internal fun screenHeight(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
