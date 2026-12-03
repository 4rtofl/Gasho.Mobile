package gasho.feature.sidebar

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndSelectAll
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Checkbox
import gasho.core.designsystem.component.Dialog
import gasho.core.designsystem.component.DialogButtons
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.TextField
import gasho.core.designsystem.component.tappable
import gasho.core.state.worktree.MAX_SESSION_NAME
import gasho.core.state.worktree.StatusDotLook
import gasho.core.ui.StatusDotView
import gasho.core.state.worktree.WorktreeSessions
import gasho.core.state.worktree.sessionDotStatus
import gasho.core.state.worktree.sessionLabel
import gasho.core.state.worktree.sessionsInWorktree
import gasho.core.state.worktree.shownStatus
import gasho.core.state.worktree.statusDotLook
import gasho.core.state.worktree.worktreeOrigin
import gasho.core.protocol.AgentKind
import gasho.core.protocol.SessionStatus
import kotlinx.coroutines.launch

/** 名前の変更のダイアログに出す値（Web の `NameDialog`）。 */
data class NameDialogUiState(
    /** 今の名前。付けていなければ空。 */
    val current: String,
    /** 名前の欄が空のときに出す文（ブランチ）。 */
    val placeholder: String,
    /** 名前の元と working server（「ブランチ x · mac-studio」）。 */
    val origin: String,
)

fun nameDialogUiState(w: WorktreeSessions) = NameDialogUiState(
    current = w.name.orEmpty(),
    placeholder = w.label,
    origin = "${worktreeOrigin(w)} · ${w.machine.name}",
)

/** 削除のダイアログに出す値（Web の `RemoveDialog`）。セッションは、ダイアログを開いたときの一覧。 */
data class RemoveDialogUiState(
    val path: String,
    val branch: String?,
    val machineName: String,
    val sessions: List<EndingSession>,
    /** 終わるセッションに Codex のものがあるか（文を変える）。 */
    val codex: Boolean,
)

/** 一緒に終わるセッション。 */
data class EndingSession(val id: String, val label: String, val dot: StatusDotLook, val working: Boolean)

fun removeDialogUiState(w: WorktreeSessions): RemoveDialogUiState {
    val sessions = sessionsInWorktree(w.machine, w.path)
    return RemoveDialogUiState(
        path = w.path,
        branch = w.branch,
        machineName = w.machine.name,
        sessions = sessions.map {
            EndingSession(
                id = it.sessionId,
                label = sessionLabel(it),
                dot = statusDotLook(sessionDotStatus(it)),
                working = shownStatus(it) == SessionStatus.Busy || it.status == SessionStatus.Waiting,
            )
        },
        codex = sessions.any { it.agent == AgentKind.Codex },
    )
}

/**
 * 名前の変更（Web の `NameDialog`）。ドロワーで、ブランチの代わりにこの名前を出す。名前を消すとブランチに戻る。
 * [onSave] は名前（空なら消す）を Gasho サーバーに送り、失敗したら理由を返す。答えを待つあいだは閉じない。
 */
@Composable
fun NameDialog(ui: NameDialogUiState, onSave: suspend (name: String) -> String?, onClose: () -> Unit) {
    val field = rememberTextFieldState(ui.current)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val unchanged = field.text.toString().trim() == ui.current
    // 打ち直したら、前のエラーを消す。
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { error = null } }
    // 開いたら、名前を選んだ状態で欄に入る（Web の `select()`）。
    LaunchedEffect(Unit) {
        field.setTextAndSelectAll(ui.current)
        focus.requestFocus()
    }
    val save = { given: String ->
        scope.launch {
            busy = true
            error = null
            val problem = onSave(given)
            busy = false
            if (problem == null) onClose() else error = problem
        }
    }
    Dialog(title = "名前を変更", onDismissRequest = onClose, canDismiss = !busy) {
        Text(
            // 「どのブラウザーにも」を、アプリでは「どの端末にも」にする（docs/screens.md）。
            "サイドバーで、ブランチ名の代わりにこの名前を出します。どの端末にも同じ名前が出ます。名前を消すと、ブランチ名に戻ります。",
            style = GashoTheme.type.sm,
            color = GashoTheme.colors.mutedForeground,
            modifier = Modifier.padding(top = Space.s2),
        )
        Text(
            ui.origin,
            style = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono),
            color = GashoTheme.colors.mutedForeground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Space.s3),
        )
        Column(Modifier.padding(top = Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
            Text("名前", style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground)
            TextField(
                state = field,
                label = "名前",
                placeholder = ui.placeholder,
                placeholderColor = GashoTheme.colors.mutedForeground.copy(alpha = 0.6f),
                inputTransformation = InputTransformation.maxLength(MAX_SESSION_NAME),
                enabled = !busy,
                onKeyboardAction = { if (!busy && !unchanged) save(field.text.toString()) },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        error?.let { ErrorText(it, Modifier.padding(top = Space.s2)) }
        DialogButtons(
            leading = if (ui.current.isNotEmpty()) {
                { Button("名前を消す", onClick = { save("") }, kind = ButtonKind.Secondary, enabled = !busy) }
            } else {
                null
            },
        ) {
            Button("キャンセル", onClick = onClose, kind = ButtonKind.Secondary, enabled = !busy)
            Button(if (busy) "変更しています…" else "変更する", onClick = { save(field.text.toString()) }, enabled = !busy && !unchanged)
        }
    }
}

/** 削除の結果。失敗したときは理由と、変更が残っていればその数、終わったセッション。 */
sealed interface RemoveOutcome {
    data object Removed : RemoveOutcome

    data class Failed(val error: String, val changes: Changes? = null, val ended: List<String> = emptyList()) : RemoveOutcome
}

/** 消えてしまう変更の数（Web の `WorktreeChanges`）。 */
data class Changes(val uncommitted: Int, val unpushed: Int) {
    /** 「未コミットの変更 N 件、push していない commit N 件」。 */
    val text: String
        get() = listOfNotNull(
            "未コミットの変更 $uncommitted 件".takeIf { uncommitted > 0 },
            "push していない commit $unpushed 件".takeIf { unpushed > 0 },
        ).joinToString("、")
}

/**
 * worktree の削除（Web の `RemoveDialog`）。フォルダー・ブランチ・working server と、一緒に終わるセッションを出し、ローカルの
 * ブランチも消すかを選ぶ。消えてしまう変更があると答えが来たら、その数を出し、もう一度押す（「変更を捨てて削除」）と消す。
 * [onRemove] は（ブランチも消すか、変更を捨てるか）を受けて削除を送る。答えを待つあいだは閉じない。外を押しても閉じない。
 */
@Composable
fun RemoveDialog(ui: RemoveDialogUiState, onRemove: suspend (deleteBranch: Boolean, force: Boolean) -> RemoveOutcome, onClose: () -> Unit) {
    var sessions by remember { mutableStateOf(ui.sessions) }
    var deleteBranch by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var changes by remember { mutableStateOf<Changes?>(null) }
    val scope = rememberCoroutineScope()
    val muted = GashoTheme.colors.mutedForeground
    val working = sessions.any { it.working }
    Dialog(title = "worktree を削除しますか？", onDismissRequest = onClose, canDismiss = !busy, dismissOnOutside = false) {
        Column(Modifier.padding(top = Space.s2), verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
            val count = sessions.size
            val what = when {
                count == 0 -> "worktree のフォルダーを削除します（git worktree remove）。"
                ui.codex -> "中の $count 件のセッションを終了し、worktree のフォルダーを削除します（git worktree remove）。"
                else -> "中の $count 件のセッションの Claude Code を終了し、worktree のフォルダーを削除します（git worktree remove）。"
            }
            Text(what + if (working) "作業中のセッションは、作業が途中で止まります。" else "", style = GashoTheme.type.sm, color = muted)
            if (count > 0) Text("会話の記録は ${ui.machineName} に残ります。", style = GashoTheme.type.sm, color = muted)
        }
        Fields(ui, Modifier.padding(top = Space.s3))
        if (sessions.isNotEmpty()) {
            Column(
                Modifier
                    .padding(top = Space.s3)
                    .fillMaxWidth()
                    .heightIn(max = 192.dp)
                    .border(1.dp, GashoTheme.colors.border, RoundedCornerShape(Radius.lg))
                    .verticalScroll(rememberScrollState())
                    .padding(Space.s1),
                verticalArrangement = Arrangement.spacedBy(Space.s0_5),
            ) {
                for (s in sessions) {
                    Row(
                        Modifier.padding(horizontal = Space.s2, vertical = Space.s1_5),
                        horizontalArrangement = Arrangement.spacedBy(Space.s2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusDotView(s.dot)
                        Text(s.label, style = GashoTheme.type.sm, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        ui.branch?.let { branch ->
            Row(
                Modifier
                    .padding(top = Space.s3)
                    .tappable(enabled = !busy, role = Role.Checkbox) { deleteBranch = !deleteBranch }
                    .semantics { toggleableState = ToggleableState(deleteBranch) },
                horizontalArrangement = Arrangement.spacedBy(Space.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(deleteBranch)
                val text = buildAnnotatedString {
                    append("ローカルのブランチ ")
                    withStyle(SpanStyle(fontFamily = GashoTheme.type.mono, fontSize = 0.92.em)) { append(branch) }
                    append(" も消す")
                }
                Text(text, style = GashoTheme.type.sm)
            }
        }
        error?.let { ErrorText(it, Modifier.padding(top = Space.s3)) }
        DialogButtons {
            Button("キャンセル", onClick = onClose, kind = ButtonKind.Secondary, enabled = !busy)
            Button(
                when {
                    busy -> "削除しています…"
                    changes != null -> "変更を捨てて削除"
                    else -> "削除する"
                },
                kind = ButtonKind.Danger,
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        val r = onRemove(ui.branch != null && deleteBranch, changes != null)
                        busy = false
                        when (r) {
                            RemoveOutcome.Removed -> onClose()
                            is RemoveOutcome.Failed -> {
                                // 失敗の前に終わったセッションは、一覧から外す。
                                if (r.ended.isNotEmpty()) sessions = sessions.filter { it.id !in r.ended }
                                // 2 回目に別の理由で失敗したときは、その理由を出す。
                                error = r.changes?.let { "${it.text}があるため、削除していません。削除すると、これらは失われます。" } ?: r.error
                                if (r.changes != null) changes = r.changes
                            }
                        }
                    }
                },
            )
        }
    }
}

/** フォルダー・ブランチ・working server の枠（`grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-xs rounded-lg border px-3 py-2`）。 */
@Composable
private fun Fields(ui: RemoveDialogUiState, modifier: Modifier) {
    val muted = GashoTheme.colors.mutedForeground
    val mono = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono)
    Row(
        modifier
            .fillMaxWidth()
            .border(1.dp, GashoTheme.colors.border, RoundedCornerShape(Radius.lg))
            .padding(horizontal = Space.s3, vertical = Space.s2),
        horizontalArrangement = Arrangement.spacedBy(Space.s3),
    ) {
        // 見出しの列は、一番長い見出しの幅（grid の auto）。
        Column(Modifier.width(IntrinsicSize.Max), verticalArrangement = Arrangement.spacedBy(Space.s1)) {
            for (label in listOf("フォルダー", "ブランチ", "working server")) {
                Text(label, style = GashoTheme.type.xs, color = muted, maxLines = 1)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s1)) {
            Text(ui.path, style = mono, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(ui.branch ?: "（なし）", style = mono, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(ui.machineName, style = GashoTheme.type.xs, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ErrorText(text: String, modifier: Modifier) {
    Text(
        text,
        style = GashoTheme.type.sm,
        color = GashoTheme.tailwind.red400,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Assertive },
    )
}
