// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.client.SentResult
import gasho.core.designsystem.pageContent
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Badge
import gasho.core.designsystem.component.BadgeTone
import gasho.core.designsystem.component.BorderedList
import gasho.core.designsystem.component.Select
import gasho.core.designsystem.component.SelectOption
import gasho.core.designsystem.component.SmallButton
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.WrapAlign
import gasho.core.designsystem.component.WrapBetween
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.markdown.plainTextClip
import gasho.core.designsystem.medium
import gasho.core.designsystem.semibold
import gasho.core.designsystem.tabularNums
import gasho.core.designsystem.tight
import gasho.core.protocol.AgentKind
import gasho.core.protocol.EffortLevel
import gasho.core.protocol.SessionModel
import gasho.core.protocol.TranscriptEntry
import gasho.core.state.composer.EFFORTS
import gasho.core.state.prefs.CHAT_TEXT_DEFAULT
import gasho.core.state.prefs.CHAT_TEXT_MAX
import gasho.core.state.prefs.CHAT_TEXT_MIN
import gasho.core.state.worktree.agentName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Web の `apps/web/src/views/settings.tsx` の写し（Gasho.Web de26cba）。この端末の設定（会話の文字の大きさ）と、Gasho サーバーの
// 設定（既定のエージェント・モデル・Effort。どの端末でも同じ）と、いま動いている Gasho の版。どれも畳める欄で、はじめは畳む。
// 「この端末に通知する」とプラグインの設定の欄は出さない（docs/screens.md の「12. 設定、プラグイン」）。

/** 設定の画面の操作。 */
class SettingsActions(
    /** 会話の文字の大きさを選ぶ（この端末に置く）。 */
    val setChatTextSize: (Int) -> Unit,
    /** 欄を開く・畳む（この端末に置く）。 */
    val setOpen: (key: String, open: Boolean) -> Unit,
    val setDefaultAgent: suspend (AgentKind) -> SentResult,
    val setDefaultModel: suspend (SessionModel) -> SentResult,
    /** null なら、working server の Claude Code の設定のまま起動する。 */
    val setDefaultEffort: suspend (EffortLevel?) -> SentResult,
    /** 端末の画面の、更新の欄を開く。 */
    val openUpdates: () -> Unit,
)

private const val CLAUDE_DEFAULT = "Claude Code の既定"

/** コピーのボタンが、コピーしたかを言っている長さ。 */
private const val COPIED_MS = 2000L

/**
 * 設定の画面（Web の `SettingsView`）。[sample] は、会話の文字の大きさの見本（セッションの画面と同じ行で、見本の発言を、
 * 選んだ大きさで描く）。
 */
@Composable
fun SettingsScreen(ui: SettingsUiState, actions: SettingsActions, sample: @Composable (entries: List<TranscriptEntry>, textSize: Int) -> Unit) {
    val colors = GashoTheme.colors
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).pageContent(768.dp), verticalArrangement = Arrangement.spacedBy(Space.s6)) {
        Column {
            Text("設定", Modifier.semantics { heading() }, style = GashoTheme.type.xl.semibold.tight)
            Text("この端末で使う設定です。スマホと PC で別々に決められます。", style = GashoTheme.type.sm, color = colors.mutedForeground)
        }
        ChatTextSection(ui, actions, sample)
        ui.defaultAgent?.let { DefaultAgentSection(it, ui.agents, "default-agent" in ui.open, actions) }
        if (ui.serverKnown) {
            DefaultModelSection(ui, actions)
            DefaultEffortSection(ui.defaultEffort, "default-effort" in ui.open, actions)
        }
        VersionsSection(ui.versions, "versions" in ui.open, actions)
    }
}

@Composable
private fun ChatTextSection(ui: SettingsUiState, actions: SettingsActions, sample: @Composable (List<TranscriptEntry>, Int) -> Unit) {
    val colors = GashoTheme.colors
    val size = ui.chatTextSize
    AccordionSection(
        title = "会話の文字の大きさ",
        open = "chat-text" in ui.open,
        onOpenChange = { actions.setOpen("chat-text", it) },
        icon = Lucide.Type,
        description = "セッション画面の会話の文字です。入力欄の文字は変わりません。",
        bodySpacing = Space.s4,
        actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    buildAnnotatedString {
                        append("${size}px")
                        if (size == CHAT_TEXT_DEFAULT) withStyle(SpanStyle(color = colors.mutedForeground)) { append("（標準）") }
                    },
                    style = GashoTheme.type.sm.tabularNums,
                )
                if (size != CHAT_TEXT_DEFAULT) SmallButton("標準に戻す", Lucide.RotateCcw, height = 26.dp) { actions.setChatTextSize(CHAT_TEXT_DEFAULT) }
            }
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalAlignment = Alignment.CenterVertically) {
            StepButton("小さくする", GashoTheme.type.xs.medium, enabled = size > CHAT_TEXT_MIN) { actions.setChatTextSize(size - 1) }
            ChatTextSlider(size, CHAT_TEXT_MIN, CHAT_TEXT_MAX, actions.setChatTextSize, "会話の文字の大きさ", Modifier.weight(1f))
            StepButton("大きくする", GashoTheme.type.lg.medium, enabled = size < CHAT_TEXT_MAX) { actions.setChatTextSize(size + 1) }
        }
        val shape = RoundedCornerShape(Radius.xl)
        Column(
            Modifier.fillMaxWidth().background(colors.background, shape).cssBorder(colors.border, shape).padding(Space.s4),
            verticalArrangement = Arrangement.spacedBy(Space.s3),
        ) {
            Text("見本", style = GashoTheme.type.xs, color = colors.mutedForeground)
            sample(SAMPLE, size)
        }
    }
}

/**
 * Gasho サーバーの設定を変える処理（Web の各欄の `pick`）。変えられなかったら、その理由を [error] に置く（欄の下に出す）。
 */
private class Picker {
    var error: String? by mutableStateOf(null)
}

@Composable
private fun <T> rememberPick(send: suspend (T) -> SentResult): Pair<Picker, (T) -> Unit> {
    val scope = rememberCoroutineScope()
    val picker = remember { Picker() }
    return picker to { value: T ->
        scope.launch {
            picker.error = null
            val r = send(value)
            if (!r.ok) picker.error = r.error ?: "変えられませんでした。"
        }
    }
}

/** 欄の下の、変えられなかった理由（`text-xs text-red-400`）。 */
@Composable
private fun PickError(error: String?) {
    error?.let { Text(it, style = GashoTheme.type.xs, color = GashoTheme.tailwind.red400) }
}

/** 欄の右の、今の値（`text-sm`）。 */
@Composable
private fun Current(text: String) = Text(text, style = GashoTheme.type.sm)

/**
 * 新しいセッションを起動するエージェント（Web の `DefaultAgentSection`）。Claude Code のほかのエージェントを選べる working server が
 * あるときだけ出す。[agents] は、どこかの working server で選べるもの。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DefaultAgentSection(current: AgentKind, agents: List<AgentKind>, open: Boolean, actions: SettingsActions) {
    val (picker, pick) = rememberPick(actions.setDefaultAgent)
    AccordionSection(
        title = "既定のエージェント",
        open = open,
        onOpenChange = { actions.setOpen("default-agent", it) },
        description = "「＋」で起動するエージェントです。どのブラウザーでも同じです。そのエージェントを使えない working server では、Claude Code を起動します。",
        actions = { Current(agentName(current)) },
    ) {
        FlowRow(
            Modifier.semantics { selectableGroup(); contentDescription = "既定のエージェント" },
            horizontalArrangement = Arrangement.spacedBy(Space.s2),
            verticalArrangement = Arrangement.spacedBy(Space.s2),
        ) {
            for (agent in agents) Choice(agentName(agent), current == agent) { pick(agent) }
        }
        PickError(picker.error)
    }
}

/** 新しい Claude Code のセッションのモデル（Web の `DefaultModelSection`）。選ぶ欄で選ぶ。 */
@Composable
private fun DefaultModelSection(ui: SettingsUiState, actions: SettingsActions) {
    val colors = GashoTheme.colors
    val (picker, pick) = rememberPick(actions.setDefaultModel)
    val selected = ui.models.firstOrNull { it.id == ui.defaultModel }
    AccordionSection(
        title = "既定のモデル",
        open = "default-model" in ui.open,
        onOpenChange = { actions.setOpen("default-model", it) },
        icon = Lucide.Cpu,
        description = "新しく起動する Claude Code のセッション（画面、プラグイン、gasho-daemon session launch）のモデルです。どのブラウザーでも同じです。起動したあとは、入力欄でそのセッションだけ切り替えられます。Codex・Antigravity のセッションと、開き直し・フォークには使いません。",
        actions = { Current(if (ui.defaultModel == SessionModel.Default || selected == null) CLAUDE_DEFAULT else selected.name) },
    ) {
        Column(Modifier.widthIn(max = 384.dp), verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
            Text("既定のモデル", style = GashoTheme.type.xs, color = colors.mutedForeground)
            val options = buildList {
                if (selected == null) add(SelectOption("", "Fable（Pro プランでは使えません）", enabled = false))
                for (m in ui.models) {
                    add(SelectOption(m.id.value, if (m.id == SessionModel.Default) "$CLAUDE_DEFAULT（working server の Claude Code の設定のまま）" else "${m.name}（${m.description}）"))
                }
            }
            Select(selected?.id?.value ?: "", options, onSelect = { pick(SessionModel(it)) }, label = "既定のモデル")
        }
        if (ui.hasPro) {
            Text(
                "Pro プランの working server では Fable を使えません。既定のモデルが Fable でも、Claude Code の既定のモデルで起動します。",
                style = GashoTheme.type.xs,
                color = colors.mutedForeground,
            )
        }
        PickError(picker.error)
    }
}

/** 新しい Claude Code のセッションの Effort（Web の `DefaultEffortSection`）。半円の目盛りで選ぶ。 */
@Composable
private fun DefaultEffortSection(current: EffortLevel?, open: Boolean, actions: SettingsActions) {
    val (picker, pick) = rememberPick(actions.setDefaultEffort)
    AccordionSection(
        title = "既定の Effort",
        open = open,
        onOpenChange = { actions.setOpen("default-effort", it) },
        icon = Lucide.Gauge,
        description = "新しく起動する Claude Code のセッション（画面、プラグイン、gasho-daemon session launch）の Effort です。どのブラウザーでも同じです。モデルにその Effort が無いときは、そのモデルにある近い Effort で起動します。Codex・Antigravity のセッションと、開き直し・フォークには使いません。",
        actions = { Current(EFFORTS.firstOrNull { it.id == current }?.name ?: CLAUDE_DEFAULT) },
    ) {
        SemiGauge(
            steps = EFFORTS.map { GaugeStep(it.id, it.name, it.description) },
            value = current,
            onChange = { pick(it) },
            label = "既定の Effort",
            emptyName = "既定",
            emptyDescription = "working server の Claude Code の設定（effortLevel）のまま起動します",
        ) {
            Choice(CLAUDE_DEFAULT, current == null) { if (current != null) pick(null) }
        }
        PickError(picker.error)
    }
}

/**
 * いま動いている版（Web の `VersionsSection`）。新しい版が公開されている行は、押すと端末の画面の更新の欄を開く。右のボタンで、
 * すべての行を文にしてコピーする。
 */
@Composable
private fun VersionsSection(rows: List<VersionRow>, open: Boolean, actions: SettingsActions) {
    val colors = GashoTheme.colors
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    // コピーするたびに新しいものにして、続けて押しても、言っている時間を数え直す。
    var copied by remember { mutableStateOf(Copied(CopyStatus.Idle)) }
    LaunchedEffect(copied) {
        if (copied.status == CopyStatus.Idle) return@LaunchedEffect
        delay(COPIED_MS)
        copied = Copied(CopyStatus.Idle)
    }
    AccordionSection(
        title = "バージョン",
        open = open,
        onOpenChange = { actions.setOpen("versions", it) },
        icon = Lucide.Info,
        description = "いま動いている Gasho のバージョンです。不具合を伝えるときは、まとめてコピーして貼ってください。",
        actions = {
            CopyButton(copied.status, "バージョンをコピー", "コピーしました", "コピーできません") {
                scope.launch {
                    val ok = try {
                        clipboard.setClipEntry(plainTextClip(versionsText(rows)))
                        true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        false
                    }
                    copied = Copied(if (ok) CopyStatus.Success else CopyStatus.Error)
                }
            }
        },
    ) {
        BorderedList(rows, Modifier.background(colors.background, RoundedCornerShape(Radius.xl))) { r -> VersionLine(r, actions.openUpdates) }
    }
}

/** コピーした結果。押すたびに新しく作る（同じ結果でも、言っている時間を数え直す）。 */
private class Copied(val status: CopyStatus)

/** 版の 1 行（`flex flex-wrap items-center justify-between gap-x-3 gap-y-1.5 p-3`）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VersionLine(r: VersionRow, openUpdates: () -> Unit) {
    val colors = GashoTheme.colors
    val text: @Composable () -> Unit = {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            Text(r.label, Modifier.alignByBaseline(), style = GashoTheme.type.sm.medium)
            // `font-mono text-xs text-foreground/80`
            Text(r.value, Modifier.alignByBaseline(), style = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono), color = colors.foreground.copy(alpha = 0.8f))
            for (d in r.details) Text(d, Modifier.alignByBaseline(), style = GashoTheme.type.xs, color = colors.mutedForeground)
        }
    }
    val newer = r.newer
    if (newer == null) {
        Box(Modifier.fillMaxWidth().padding(Space.s3)) { text() }
        return
    }
    WrapBetween(gapX = Space.s3, gapY = Space.s1_5, align = WrapAlign.Center, modifier = Modifier.padding(Space.s3), first = text) {
        Badge(
            if (newer.updatable) "${newer.version} に更新できます" else "${newer.version} が公開されています",
            Modifier.clip(CircleShape).tappable(onClick = openUpdates),
            tone = if (newer.updatable) BadgeTone.Success else BadgeTone.Neutral,
            dot = true,
        )
    }
}
