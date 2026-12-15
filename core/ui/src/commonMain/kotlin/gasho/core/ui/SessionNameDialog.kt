// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndSelectAll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Dialog
import gasho.core.designsystem.component.DialogButtons
import gasho.core.designsystem.component.ErrorText
import gasho.core.designsystem.component.Field
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.TextField
import gasho.core.protocol.AgentKind
import gasho.core.protocol.CommandResult
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionInfo
import gasho.core.state.worktree.MAX_SESSION_NAME
import gasho.core.state.worktree.forkName
import gasho.core.state.worktree.jsTrim
import gasho.core.state.worktree.nameProblem
import gasho.core.state.worktree.sessionAgent
import gasho.core.state.worktree.sessionLabel
import kotlinx.coroutines.launch

/**
 * セッションの名前の変更か、新しい名前でのフォーク（Web の `components/session-menu.tsx` の `NameDialog`、Gasho.Web de26cba）。
 * [onSubmit] は名前を送った答え。フォークが始まったら [onOpen] で開き、伝えることがあれば、入力の代わりにそれを出す。
 * 答えを待つあいだは閉じない。
 */
@Composable
fun SessionNameDialog(
    fork: Boolean,
    machine: MachineInfo,
    session: SessionInfo,
    onSubmit: suspend (name: String) -> CommandResult,
    onOpen: (sessionId: String) -> Unit,
    onClose: () -> Unit,
) {
    val current = sessionLabel(session)
    val first = remember { if (fork) forkName(current) else current }
    val field = rememberTextFieldState(first)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // 済んだが、伝えることがある（入力の代わりに出す）。
    var notice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val name = field.text.toString()
    val unchanged = !fork && name.jsTrim() == current
    val muted = GashoTheme.colors.mutedForeground
    // 打ち直したら、前のエラーを消す。
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { error = null } }
    val submit = submit@{
        if (busy || unchanged) return@submit
        nameProblem(name)?.let {
            error = it
            return@submit
        }
        busy = true
        error = null
        scope.launch {
            val r = onSubmit(name)
            busy = false
            if (!r.ok) {
                error = r.error ?: if (fork) "フォークできませんでした。" else "名前を変えられませんでした。"
                return@launch
            }
            val id = r.sessionId
            if (fork && id != null) onOpen(id)
            val warning = r.warning
            if (!warning.isNullOrEmpty()) notice = warning else onClose()
        }
        Unit
    }
    Dialog(title = if (fork) "フォーク" else "名前を変更", onDismissRequest = onClose, canDismiss = !busy) {
        // 開いたら、名前を選んだ状態で欄に入る（Web の `select()`）。
        LaunchedEffect(Unit) {
            field.setTextAndSelectAll(first)
            focus.requestFocus()
        }
        val shownNotice = notice
        if (shownNotice != null) {
            Text(if (fork) "フォークしたセッションを開きました。" else "名前を変えました。", Modifier.padding(top = Space.s2), style = GashoTheme.type.sm, color = muted)
            AmberNote(shownNotice, Modifier.padding(top = Space.s3))
            DialogButtons { Button("閉じる", onClick = onClose) }
            return@Dialog
        }
        Column(Modifier.padding(top = Space.s2), verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
            if (fork) {
                Text("会話をここまで引き継いだ新しいセッションを、同じフォルダーで起動します。元のセッションは、そのまま続けられます。", style = GashoTheme.type.sm, color = muted)
                Text(
                    "${machine.name} · ${session.cwd}",
                    style = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono),
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    when (sessionAgent(session)) {
                        AgentKind.Codex -> "Gasho と Codex での名前を変えます。"
                        AgentKind.Antigravity -> "Gasho での名前を変えます。Antigravity の会話の題名は変わりません。"
                        else -> "Gasho と公式アプリでの名前を変えます。Claude Code には /rename で伝えます（作業中なら、作業が終わってから）。"
                    },
                    style = GashoTheme.type.sm,
                    color = muted,
                )
            }
        }
        Field(if (fork) "新しいセッションの名前（公式アプリにもこの名前で出ます）" else "名前", Modifier.padding(top = Space.s4)) {
            TextField(
                state = field,
                label = if (fork) "新しいセッションの名前" else "名前",
                inputTransformation = InputTransformation.maxLength(MAX_SESSION_NAME),
                enabled = !busy,
                onKeyboardAction = { submit() },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        error?.let { ErrorText(it, Modifier.padding(top = Space.s2)) }
        DialogButtons {
            Button("キャンセル", onClick = onClose, kind = ButtonKind.Secondary, enabled = !busy)
            Button(
                when {
                    busy -> if (fork) "起動しています…" else "変更しています…"
                    fork -> "フォークする"
                    else -> "変更する"
                },
                onClick = { submit() },
                enabled = !busy && !unchanged && name.jsTrim().isNotEmpty(),
            )
        }
    }
}

/** 済んだことに添える、黄色い知らせ（`rounded-lg bg-amber-500/10 px-3 py-2 text-sm text-amber-200`）。 */
@Composable
fun AmberNote(text: String, modifier: Modifier = Modifier) {
    AmberNote(modifier) { Text(text, style = GashoTheme.type.sm, color = GashoTheme.tailwind.amber200) }
}

/** 何行かの黄色い知らせ。中の文は `text-amber-200`（`GashoTheme.tailwind.amber200`）で描く。 */
@Composable
fun AmberNote(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(GashoTheme.tailwind.amber500.copy(alpha = 0.1f), RoundedCornerShape(Radius.lg))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = verticalArrangement,
        content = content,
    )
}
