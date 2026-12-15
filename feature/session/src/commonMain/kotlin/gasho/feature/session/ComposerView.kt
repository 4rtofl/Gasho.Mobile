// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.isDesktop
import gasho.core.designsystem.medium
import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentOperation
import gasho.core.protocol.BackgroundTask
import gasho.core.protocol.CommandResult
import gasho.core.protocol.EffortLevel
import gasho.core.protocol.Hibernation
import gasho.core.protocol.InputFeature
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.PermissionRequestInfo
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionModel
import gasho.core.protocol.SessionStatus
import gasho.core.protocol.SkillInfo
import gasho.core.state.SessionKey
import gasho.core.state.TranscriptState
import gasho.core.state.screenSessionName
import gasho.core.state.composer.Attachment
import gasho.core.state.composer.ComposerDraft
import gasho.core.state.composer.KEEP_MODEL
import gasho.core.state.composer.MAX_LENGTH
import gasho.core.state.composer.PromptModel
import gasho.core.state.composer.SendOutcome
import gasho.core.state.composer.SkillsState
import gasho.core.state.composer.Switches
import gasho.core.state.composer.addAttachments
import gasho.core.state.composer.currentModel
import gasho.core.state.composer.fastModel
import gasho.core.state.composer.inputFeatures
import gasho.core.state.composer.modelOptions
import gasho.core.state.worktree.canDo
import gasho.core.state.worktree.hibernationNote
import gasho.core.state.worktree.sessionAgent
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.mimeType
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import io.github.vinceglb.filekit.size
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone

// Web の `views/session.tsx` の `Composer` の写し（Gasho.Web de26cba）。入力欄と、その上の確認のカード・バックグラウンドで
// 実行中の一覧、下の状態の行。

private const val UNKNOWN_SENT_HEAD =
    "Gasho サーバーとの接続が切れたので、送れたか分かりません。Claude の作業中に届いた指示は、作業が終わってから会話に出ます。"
private const val UNKNOWN_SENT = "${UNKNOWN_SENT_HEAD}出なければ、入力欄に戻して、もう一度送ってください。"

/** 切れているあいだに進んだ会話を、読み直した会話が含んでいないとき: 残りの会話に出ているかもしれない。 */
private const val UNKNOWN_SENT_UNREAD =
    "${UNKNOWN_SENT_HEAD}切れているあいだに進んだ会話は、上に遡ると読み込みます。そこにも出ていなければ、入力欄に戻して、もう一度送ってください。"

/** 入力欄のまわりを描くのに、アプリが持っている状態（セッションの下書き・読んだスキル・一覧を出しているか）。 */
data class ComposerInputs(
    val draft: ComposerDraft? = null,
    val skills: SkillsState? = null,
    val backgroundOpen: Boolean = true,
)

/** 入力欄のまわりに出すもの。 */
data class ComposerUi(
    val key: SessionKey,
    val draft: ComposerDraft,
    val agent: AgentKind,
    val connected: Boolean,
    val busy: Boolean,
    /** 入力欄の下の一言（オフライン・送信待ち・カードの無い確認待ち）。 */
    val status: String?,
    val requests: List<PermissionRequestInfo>,
    /** Beta 機能 senju が有効か。有効なら、`screen` のある問いを、画面の許可のカードで出す。 */
    val screens: Boolean = false,
    /** `screen.holder` のある問いの、今その端末を操作しているセッションの名前（問いの id ごと。[screenSessionName]）。 */
    val holders: Map<String, String> = emptyMap(),
    /** バックグラウンドで実行中のもの。null: このエージェントは一覧を出さない。 */
    val background: List<BackgroundTask>?,
    val backgroundOpen: Boolean,
    val models: List<PromptModel>,
    /** モデルの一覧で選んでいるもの（選んだもの、無ければセッションのもの）。 */
    val model: String,
    /** セッションが使っているモデル（[currentModel]。分からなければ null）。 */
    val current: String?,
    /** 送るときに切り替えるもの（選んだもので、セッションと違うもの）。 */
    val switches: Switches,
    /** effort を選べるか。選べるなら、選んでいるもの（[effort]）とセッションのもの（[effortCurrent]）。 */
    val effortShown: Boolean,
    val effort: EffortLevel?,
    val effortCurrent: EffortLevel?,
    /** Ultracode を選べるか。選べるなら、選んでいるもの（[ultracode]）とセッションのもの（[ultracodeCurrent]）。 */
    val ultracodeShown: Boolean,
    val ultracode: Boolean,
    val ultracodeCurrent: Boolean,
    /**
     * Beta 機能 prompt-tools が有効か。有効なら、Ultracode と Fast を Effort の右のツールのボタンで選ぶ。Off のときは、Ultracode は
     * Effort のメニューの中にあり、Fast は出さない。
     */
    val tools: Boolean = false,
    /**
     * Fast を選べるか（[tools] で、working server が `fast` を受け、選んでいるモデルが Fast を使える）。選べるなら、選んでいるもの
     * （[fast]）とセッションのもの（[fastCurrent]）。
     */
    val fastShown: Boolean = false,
    val fast: Boolean = false,
    val fastCurrent: Boolean = false,
    val files: Boolean,
    val shell: Boolean,
    val commands: List<SkillInfo>?,
    val commandsNote: String?,
    /** 「/」の候補を開いたら、スキルを読み直す。 */
    val loadsSkills: Boolean,
    /** 送るときの会話の発言の数。 */
    val entries: Int,
    /** 結果が来なかった発言の一言（[ComposerDraft.unsent] があるとき）。 */
    val unsentNote: String?,
    /** 休止から戻っているか、戻れなかったときに、入力欄の上に出すもの。 */
    val hibernation: HibernationUi? = null,
)

/**
 * 休止から戻っているところか、戻れなかった理由（Web の `HibernationNotice`）。[failed] なら「もう一度再開」を出す。
 * [state] はセッションの休止の状態と理由: 再開を頼んで来た失敗は、この値が同じあいだだけ出す。
 */
data class HibernationUi(val note: String, val failed: Boolean, val state: String)

/** working server がつながっていて、休止の知らせがあるときの [HibernationUi]。 */
internal fun hibernationUi(m: MachineInfo, s: SessionInfo): HibernationUi? {
    val note = hibernationNote(s) ?: return null
    if (!m.connected) return null
    return HibernationUi(note, failed = s.hibernation == Hibernation.Hibernated && s.resumeError != null, state = "${s.hibernation}\n${s.resumeError}")
}

/**
 * [s] の入力欄のまわりに出すもの。[tools]: Beta 機能 prompt-tools が有効か（[ComposerUi.tools]）。[screens]: Beta 機能 senju が
 * 有効か（[ComposerUi.screens]）。[machines]: 画面の許可の問いで、今その端末を操作しているセッションの名前を引く。
 */
fun composerUi(
    m: MachineInfo,
    s: SessionInfo,
    transcript: TranscriptState?,
    inputs: ComposerInputs,
    now: Long,
    zone: TimeZone,
    tools: Boolean = false,
    screens: Boolean = false,
    machines: List<MachineInfo> = listOf(m),
): ComposerUi {
    val key = SessionKey(m.id, s.sessionId)
    val draft = inputs.draft ?: ComposerDraft(id = 0)
    val picks = draft.picks
    val agent = sessionAgent(s)
    val canPickFable = agent != AgentKind.Claude || m.claudeSubscriptionType != "pro"
    val picked = if (!canPickFable && picks.model == SessionModel.Fable) null else picks.model
    val reported = currentModel(m, s.model)
    val current = if (!canPickFable && reported == SessionModel.Fable.value) KEEP_MODEL else reported
    val ultracode = s.ultracode == true
    val fast = s.fast == true
    val features = inputFeatures(m, s)
    val model = picked?.value ?: current ?: SessionModel.Default.value
    // Fast を受けない gasho-daemon は、`fast` の付いた入力を拒むので、選べないときは送らない。
    val fastShown = tools && InputFeature.Fast in features && fastModel(m, model, s.model)
    val offersSkills = canDo(m, s, AgentOperation.Skills)
    val canList = m.canListSkills == true
    val skills = inputs.skills
    val offline = !m.connected
    val status = when {
        offline -> "working server がオフラインです。"
        // 戻っているところ、戻れなかった理由は、入力欄の上に出す（回 7）。
        s.hibernation != null -> null
        (s.pendingInputs ?: 0) > 0 -> "送信待ち ${s.pendingInputs} 件。作業が終わったら順に送ります。"
        s.status == SessionStatus.Waiting && s.permissionRequests.isNullOrEmpty() ->
            if (s.waitingFor == "input needed") {
                "この質問は Gasho に届いていないため、端末か公式アプリで答えてください。（質問中の gasho-daemon の再起動や時間切れ、更新前に起動したセッションで起こります）"
            } else {
                "確認を待っています。端末か公式アプリで答えてください。"
            }
        else -> null
    }
    val unsentFirst = draft.unsent.firstOrNull()
    return ComposerUi(
        key = key,
        draft = draft,
        agent = agent,
        connected = m.connected,
        busy = s.status == SessionStatus.Busy,
        status = status,
        requests = s.permissionRequests.orEmpty(),
        screens = screens,
        holders = if (!screens) {
            emptyMap()
        } else {
            s.permissionRequests.orEmpty().mapNotNull { r -> r.screen?.holder?.let { r.id to screenSessionName(it, machines) } }.toMap()
        },
        background = if (canDo(m, s, AgentOperation.Background)) s.background.orEmpty() else null,
        backgroundOpen = inputs.backgroundOpen,
        models = if (InputFeature.Model in features) modelOptions(m, current, s.model, canPickFable, picked, now, zone) else emptyList(),
        model = model,
        current = current,
        switches = Switches(
            // 選んだもので、セッションと違うものだけ（モデルが分からないあいだは、選んだものすべて）。
            model = picked?.takeIf { it.value != current },
            effort = picks.effort?.takeIf { it != s.effort },
            ultracode = picks.ultracode?.takeIf { it != ultracode },
            fast = picks.fast?.takeIf { fastShown && it != fast },
        ),
        effortShown = InputFeature.Effort in features,
        effort = picks.effort ?: s.effort,
        effortCurrent = s.effort,
        ultracodeShown = InputFeature.Ultracode in features,
        ultracode = picks.ultracode ?: ultracode,
        ultracodeCurrent = ultracode,
        tools = tools,
        fastShown = fastShown,
        fast = picks.fast ?: fast,
        fastCurrent = fast,
        files = InputFeature.Files in features,
        shell = canDo(m, s, AgentOperation.Shell),
        commands = if (offersSkills && canList) skills?.list.orEmpty() else if (offersSkills) emptyList() else null,
        commandsNote = when {
            !offersSkills -> null
            !canList -> "この working server の gasho-daemon は古いため、スキルの候補を出せません。gasho-daemon を更新してください。"
            !skills?.list.isNullOrEmpty() -> null
            skills?.error != null -> "スキルを読み込めませんでした：${skills.error}"
            skills == null || skills.loading || skills.list == null -> "スキルを読み込んでいます…"
            else -> null
        },
        loadsSkills = offersSkills && canList,
        entries = transcript?.total ?: 0,
        unsentNote = unsentFirst?.let { u -> if (transcript != null && u.sent.after < transcript.start) UNKNOWN_SENT_UNREAD else UNKNOWN_SENT },
        hibernation = hibernationUi(m, s),
    )
}

/** 入力欄のまわりの操作。 */
class ComposerActions(
    /** 入力欄に打った文字を残す。 */
    val onTyped: (SessionKey, String) -> Unit,
    /** 下書き（添付・選んだもの・結果が来なかった発言）を変える。 */
    val onDraft: (SessionKey, (ComposerDraft) -> ComposerDraft) -> Unit,
    val onSend: (SessionKey, text: String, files: List<Attachment>, Switches, entries: Int) -> Deferred<SendOutcome>,
    /** Claude の作業を止める（`session.interrupt`）。 */
    val onStop: suspend (SessionKey) -> CommandResult,
    val onAnswer: suspend (SessionKey, permissionId: String, PermissionReply) -> String?,
    /** バックグラウンドで実行中のものを止める（[taskId] が null ならすべて）。 */
    val onStopTask: suspend (SessionKey, taskId: String?) -> CommandResult,
    /** 結果が来なかった発言のいちばん古いものを、入力欄に戻す。添付できなかった理由を返す。 */
    val onPutBack: (SessionKey, canAttach: Boolean) -> String?,
    val onLoadSkills: (SessionKey) -> Unit,
    val onToggleBackground: () -> Unit,
    /** 休止から戻れなかったセッションを、もう一度戻す（`session.wake`）。 */
    val onWake: suspend (SessionKey) -> CommandResult,
) {
    companion object {
        /** 何もしない（画面のテスト）。 */
        val None = ComposerActions(
            onTyped = { _, _ -> },
            onDraft = { _, _ -> },
            onSend = { _, _, _, _, _ -> kotlinx.coroutines.CompletableDeferred(SendOutcome()) },
            onStop = { CommandResult(ok = true) },
            onAnswer = { _, _, _ -> null },
            onStopTask = { _, _ -> CommandResult(ok = true) },
            onPutBack = { _, _ -> null },
            onLoadSkills = {},
            onToggleBackground = {},
            onWake = { CommandResult(ok = true) },
        )
    }
}

/** 入力欄と、その上の確認のカード・バックグラウンドで実行中の一覧、下の一言（`Composer`）。 */
@Composable
internal fun ComposerView(ui: ComposerUi, actions: ComposerActions) {
    val key = ui.key
    val tw = GashoTheme.tailwind
    val scope = rememberCoroutineScope()
    var error by remember(key) { mutableStateOf<String?>(null) }
    var warning by remember(key) { mutableStateOf<String?>(null) }
    val flash = remember(key) { FlashError() }
    flash.Expire()

    // 入力欄の文字。下書きが、打った文字のほか（送った・戻した）で変わったときだけ置き換える。
    val field = remember(ui.draft.id) { TextFieldState(ui.draft.text) }
    val draftText by rememberUpdatedState(ui.draft.text)
    LaunchedEffect(field, ui.draft.revision) {
        if (field.text.toString() != draftText) field.setTextAndPlaceCursorAtEnd(draftText)
    }
    val currentKey by rememberUpdatedState(key)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { actions.onTyped(currentKey, it) }
    }

    val attach = { incoming: List<Attachment> ->
        var problem: String? = null
        actions.onDraft(key) { d ->
            val (next, why) = addAttachments(d.attachments, incoming)
            problem = why
            d.copy(attachments = next)
        }
        problem?.let(flash::show)
    }
    val onPicked = { files: List<io.github.vinceglb.filekit.PlatformFile>? ->
        if (!files.isNullOrEmpty()) {
            scope.launch {
                val read = files.map { f ->
                    Attachment(
                        id = "${f.name}-${f.size()}-${kotlin.random.Random.nextInt()}",
                        name = f.name,
                        size = f.size(),
                        type = f.mimeType()?.toString().orEmpty(),
                        bytes = f.readBytes(),
                    )
                }
                attach(read)
            }
        }
    }
    val photos = rememberFilePickerLauncher(type = FileKitType.ImageAndVideo, mode = FileKitMode.Multiple(), onResult = onPicked)
    val documents = rememberFilePickerLauncher(type = FileKitType.File(), mode = FileKitMode.Multiple(), onResult = onPicked)

    val offline = !ui.connected
    Column(Modifier.fillMaxWidth()) {
        PermissionRequests(ui.requests, ui.agent, ui.connected, { id, reply -> actions.onAnswer(key, id, reply) }, screens = ui.screens, holders = ui.holders)
        if (ui.background != null) {
            BackgroundTasks(ui.background, ui.connected, ui.backgroundOpen, { id -> actions.onStopTask(key, id) })
        }
        ui.hibernation?.let { h -> HibernationNotice(h) { actions.onWake(key) } }
        PromptInput(
            field = field,
            attachments = ui.draft.attachments,
            onRemoveAttachment = { a -> actions.onDraft(key) { d -> d.copy(attachments = d.attachments.filter { it.id != a.id }) } },
            onPickFiles = if (ui.files) { p -> if (p) photos.launch() else documents.launch() } else null,
            onSend = {
                error = null
                warning = null
                val outcome = actions.onSend(key, field.text.toString(), ui.draft.attachments, ui.switches, ui.entries).await()
                error = outcome.error
                if (outcome.warning != null) warning = outcome.warning
                outcome.ok
            },
            // Claude の作業中、欄が空なら送るボタンが止めるボタンになる。
            streaming = ui.busy,
            onStop = {
                scope.launch {
                    val r = actions.onStop(key)
                    if (!r.ok) error = r.error else if (r.warning != null) warning = r.warning
                }
            },
            models = ui.models,
            model = ui.model,
            onModelChange = { id ->
                actions.onDraft(key) { d -> d.copy(picks = d.picks.copy(model = if (id == KEEP_MODEL) null else SessionModel(id))) }
            },
            placeholder = "Agent への指示を入力…",
            maxLength = MAX_LENGTH,
            showCount = isDesktop(),
            disabled = offline,
            shell = ui.shell,
            commands = ui.commands,
            commandsNote = ui.commandsNote,
            onCommandsOpen = if (ui.loadsSkills) ({ actions.onLoadSkills(key) }) else null,
            history = ui.draft.history,
            flash = flash,
        ) {
            val ultracode = if (ui.ultracodeShown) {
                ToggleChoice(ui.ultracode, ui.ultracodeCurrent) { on -> actions.onDraft(key) { d -> d.copy(picks = d.picks.copy(ultracode = on)) } }
            } else {
                null
            }
            if (ui.effortShown) {
                EffortPicker(
                    value = ui.effort,
                    current = ui.effortCurrent,
                    onChange = { level -> actions.onDraft(key) { d -> d.copy(picks = d.picks.copy(effort = level)) } },
                    // prompt-tools が有効なら、Ultracode はツールのボタンに移る。
                    ultracode = ultracode.takeUnless { ui.tools },
                    enabled = !offline,
                )
            }
            if (ui.tools) {
                val fast = if (ui.fastShown) {
                    ToggleChoice(ui.fast, ui.fastCurrent) { on -> actions.onDraft(key) { d -> d.copy(picks = d.picks.copy(fast = on)) } }
                } else {
                    null
                }
                if (ultracode != null || fast != null) ToolsPicker(ultracode, fast, enabled = !offline)
            }
            if (ui.background != null) BackgroundToggle(ui.background.size, ui.backgroundOpen, actions.onToggleBackground)
        }
        val line = error ?: warning ?: ui.status
        if (line != null) {
            Text(
                line,
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp),
                style = GashoTheme.type.xs,
                color = when {
                    error != null -> tw.red400
                    warning != null -> tw.amber400
                    else -> GashoTheme.colors.mutedForeground
                },
            )
        }
        ui.unsentNote?.let { note -> UnsentRow(ui, note, actions, flash) }
    }
}

/** 結果が来なかった発言の一言と、「入力欄に戻す」「閉じる」。 */
@Composable
private fun UnsentRow(ui: ComposerUi, note: String, actions: ComposerActions, flash: FlashError) {
    val tw = GashoTheme.tailwind
    val unsent = ui.draft.unsent
    val first = unsent.first()
    // ファイルだけが残っていて、入力欄が今は受け取れない。
    val canPutBack = first.text.isNotEmpty() || (ui.connected && ui.files)
    val link = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium))
    val text = buildAnnotatedString {
        append(note)
        append("  ")
        val back = if (unsent.size > 1) "入力欄に戻す（残り ${unsent.size} 件）" else "入力欄に戻す"
        if (canPutBack) {
            withLink(LinkAnnotation.Clickable("back", link) { actions.onPutBack(ui.key, ui.connected && ui.files)?.let(flash::show) }) { append(back) }
        } else {
            withStyle(SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium, color = tw.amber400.copy(alpha = 0.5f))) { append(back) }
        }
        append("   ")
        // 会話に別の形で出た（スラッシュコマンドの知らせ）もの。いちばん古いものだけを閉じる。
        withLink(LinkAnnotation.Clickable("close", link) { actions.onDraft(ui.key) { d -> d.copy(unsent = d.unsent.drop(1)) } }) { append("閉じる") }
    }
    Text(text, Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp), style = GashoTheme.type.xs, color = tw.amber400)
}

/**
 * 休止から戻っているところか、戻れなかった理由と「もう一度再開」（Web の `components/hibernation-notice.tsx`、Gasho.Web de26cba。
 * 548c86f を含む）。長いパスは、行の端で折り返す。再開を頼んで来た失敗は、セッションの休止の状態が頼んだときのままのあいだだけ出す
 * （戻ったか、また別の理由で失敗したら、そちらを出す）。
 */
@Composable
private fun HibernationNotice(ui: HibernationUi, onWake: suspend () -> CommandResult) {
    val tw = GashoTheme.tailwind
    // 失敗の文と、頼んだときの休止の状態。
    var error by remember { mutableStateOf<Pair<String, String>?>(null) }
    var asking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
            .semantics { liveRegion = if (ui.failed) LiveRegionMode.Assertive else LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shown = error?.takeIf { it.second == ui.state }?.first ?: ui.note
        Text(shown, Modifier.weight(1f), style = GashoTheme.type.xs, color = if (ui.failed) tw.red400 else GashoTheme.colors.mutedForeground)
        if (ui.failed) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(tw.white.copy(alpha = 0.08f))
                    .tappable(enabled = !asking) {
                        val state = ui.state
                        asking = true
                        error = null
                        scope.launch {
                            val r = onWake()
                            asking = false
                            if (!r.ok && r.error != null) error = r.error!! to state
                        }
                    }
                    .alpha(if (asking) 0.5f else 1f)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text("もう一度再開", style = GashoTheme.type.xs.medium, color = GashoTheme.colors.foreground)
            }
        }
    }
}
