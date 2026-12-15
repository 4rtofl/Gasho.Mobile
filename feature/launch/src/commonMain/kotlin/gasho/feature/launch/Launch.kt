// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.launch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Dialog
import gasho.core.designsystem.component.DialogCloseButton
import gasho.core.designsystem.component.DialogHeader
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.medium
import gasho.core.protocol.AgentKind
import gasho.core.protocol.MachineInfo
import gasho.core.state.worktree.LaunchInitial
import gasho.core.state.worktree.choosesAgent

// Web の `views/launch.tsx` の `LaunchPanel`・`LaunchDialog`・`Description` の写し（Gasho.Web de26cba）。同じ欄（[LaunchForm]）を、
// ホームの「新しいセッション」の下と、始められなかったフォルダーのために開くダイアログに出す。

private const val TITLE = "新しいセッションを起動する"

/**
 * ホームの「新しいセッション」の下に出す欄（`rounded-2xl border border-border bg-surface/50 p-4`）。答えを待っているあいだは、
 * 閉じるボタンを押せない（ダイアログと同じく、答えを出すために残す）。始まったら [onClose] を呼ぶ。
 */
@Composable
fun LaunchPanel(
    machines: List<MachineInfo>,
    defaultAgent: AgentKind?,
    actions: LaunchActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var busy by remember { mutableStateOf(false) }
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.xxl)
    LaunchForm(
        machines = machines,
        defaultAgent = defaultAgent,
        actions = actions,
        onLaunched = onClose,
        onBusyChange = { busy = it },
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface.copy(alpha = 0.5f), shape)
            .cssBorder(colors.border, shape)
            .padding(Space.s4),
        header = {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                Column(Modifier.weight(1f)) {
                    Text(TITLE, Modifier.semantics { heading() }, style = GashoTheme.type.sm.medium)
                    Text(description(machines), style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground)
                }
                DialogCloseButton(enabled = !busy, onClick = onClose)
            }
        },
    )
}

/**
 * どの画面からでも開く欄のダイアログ（`DIALOG_PANEL w-[min(36rem,calc(100vw-2rem))]`）。答えを待っているあいだ（起動・新しい
 * フォルダー・clone）は、答えを出すために閉じない。始まったら、[onClose] と [onLaunched] を呼び、新しいセッションを開く。
 * [initial] は、開いた working server とフォルダーと、そこで始められなかった理由。
 */
@Composable
fun LaunchDialog(
    machines: List<MachineInfo>,
    defaultAgent: AgentKind?,
    actions: LaunchActions,
    onClose: () -> Unit,
    initial: LaunchInitial? = null,
    onLaunched: () -> Unit = {},
) {
    var busy by remember { mutableStateOf(false) }
    Dialog(title = TITLE, onDismissRequest = onClose, canDismiss = !busy, maxWidth = 576.dp, header = {}) {
        LaunchForm(
            machines = machines,
            defaultAgent = defaultAgent,
            actions = actions,
            initial = initial,
            onBusyChange = { busy = it },
            onLaunched = {
                onClose()
                onLaunched()
            },
            header = { DialogHeader(TITLE, description(machines), onClose = onClose, closeEnabled = !busy) },
        )
    }
}

/** 欄の説明（`text-xs text-muted-foreground` で描く）。Claude Code のほかのエージェントを選べる working server があれば、エージェントの名前を言わない。 */
@Composable
private fun description(machines: List<MachineInfo>): AnnotatedString =
    if (machines.any(::choosesAgent)) {
        AnnotatedString("working server でセッションを起動します。Gasho から入力できます。")
    } else {
        buildAnnotatedString {
            append("working server で ")
            withStyle(SpanStyle(fontFamily = GashoTheme.type.mono)) { append("claude --remote-control") }
            append(" を起動します。Gasho から入力でき、公式アプリからも操作できます。")
        }
    }
