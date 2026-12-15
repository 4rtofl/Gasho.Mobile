// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Dialog
import gasho.core.designsystem.component.DialogButtons
import gasho.core.designsystem.component.ErrorText
import gasho.core.designsystem.component.Text
import gasho.core.protocol.AgentKind
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionInfo
import gasho.core.state.worktree.sessionAgent
import gasho.core.state.worktree.sessionLabel
import gasho.core.state.worktree.workRemovalStops
import kotlinx.coroutines.launch

/**
 * セッションを削除する前に聞くダイアログ（Web の `components/session-menu.tsx` の `RemoveDialog`。Gasho.Web de26cba）。
 * タブの「×」とメニューの「削除」が出す。[session] は今の形（開いてから作業を始めたかもしれない）。
 * [onRemove] は、削除できなかった理由を返す。削除できたら閉じる。
 */
@Composable
fun RemoveSessionDialog(machine: MachineInfo, session: SessionInfo, onRemove: suspend () -> String?, onClose: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val muted = GashoTheme.colors.mutedForeground
    val stops = workRemovalStops(session)
    val agent = sessionAgent(session)
    val label = sessionLabel(session)
    Dialog(title = "セッションを削除しますか？", onDismissRequest = onClose, canDismiss = !busy, dismissOnOutside = false) {
        Column(Modifier.padding(top = Space.s2), verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
            val first = buildString {
                append(if (agent != AgentKind.Claude) "「$label」を Gasho の一覧から外します。" else "「$label」の Claude Code を終了し、Gasho の一覧から外します。")
                if (stops.working) append("作業の途中で止まります。")
                if (stops.pending > 0) append("送信待ちの ${stops.pending} 件は送りません。")
            }
            Text(first, style = GashoTheme.type.sm, color = muted)
            val second = buildAnnotatedString {
                when {
                    agent == AgentKind.Codex -> append("会話は Codex に残り、${machine.name} の codex resume で開けます。")
                    agent == AgentKind.Antigravity -> append("会話は Antigravity に残ります。タブの左の過去の会話に agy の題名で出て、開き直せます（過去の画像は戻りません）。")
                    machine.canResume == true -> append("会話の記録は ${machine.name} に残ります。タブの左の過去の会話から開き直せます。")
                    else -> {
                        append("会話の記録は ${machine.name} に残ります。端末で ")
                        withStyle(SpanStyle(fontFamily = GashoTheme.type.mono, fontSize = GashoTheme.type.sm.fontSize * 0.92f)) { append("claude --resume") }
                        append(" を使うと開き直せます。")
                    }
                }
            }
            Text(second, style = GashoTheme.type.sm, color = muted)
        }
        error?.let { ErrorText(it, Modifier.padding(top = Space.s3)) }
        DialogButtons {
            Button("キャンセル", onClick = onClose, kind = ButtonKind.Secondary, enabled = !busy)
            Button(
                if (busy) "削除しています…" else "削除する",
                kind = ButtonKind.Danger,
                enabled = !busy,
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        val failed = onRemove()
                        busy = false
                        if (failed == null) onClose() else error = failed
                    }
                },
            )
        }
    }
}
