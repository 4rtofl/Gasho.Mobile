// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.isDesktop
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Dialog
import gasho.core.designsystem.component.DialogButtons
import gasho.core.designsystem.component.ErrorText
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.protocol.SessionStatus
import gasho.core.state.worktree.EndOutcome
import gasho.core.state.worktree.WorktreeSessions
import gasho.core.state.worktree.sessionDotStatus
import gasho.core.state.worktree.sessionLabel
import gasho.core.state.worktree.shownStatus
import gasho.core.state.worktree.statusDotLook
import gasho.core.state.format.relativeTime
import kotlinx.coroutines.launch

// Web の `components/outside-sessions.tsx` の写し（Gasho.Web de26cba）。worktree のタブの上に出す。

/**
 * worktree で Gasho の外（Orca や端末）の Claude Code が開いている会話の数の帯（`gap-3 border-b bg-surface px-3 py-1.5
 * text-xs`）。「Gasho に移す」は、一覧を見せて聞いてから、その Claude Code を終える。「×」は、今開いている会話が開いている
 * あいだ閉じる（[dismissed] は、この端末で閉じた会話）。どれも開いていなければ何も出さない。
 */
@Composable
fun OutsideSessions(
    worktree: WorktreeSessions,
    dismissed: List<String>,
    onDismiss: (sessionIds: List<String>) -> Unit,
    onEnd: suspend (sessionIds: List<String>) -> EndOutcome,
    modifier: Modifier = Modifier,
) {
    var confirming by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    val outside = worktree.outside
    val opened = outside.any { it.sessionId !in dismissed }
    if (!opened && notice == null && !confirming) return
    val colors = GashoTheme.colors
    val machine = worktree.machine
    val usable = machine.connected && machine.canEnd == true
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.surface)
            .drawBehind {
                val px = 1.dp.toPx()
                drawRect(colors.border, Offset(0f, size.height - px), Size(size.width, px))
            }
            // `px-3 md:px-4`
            .padding(horizontal = if (isDesktop()) 16.dp else 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            notice ?: "Gasho の外で ${outside.size} 件の会話が開いています",
            Modifier.weight(1f),
            style = GashoTheme.type.xs,
            color = colors.mutedForeground,
        )
        if (notice != null) {
            DismissButton { notice = null }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                val shape = RoundedCornerShape(6.dp)
                Box(
                    Modifier
                        .clip(shape)
                        .tappable(enabled = usable) { confirming = true }
                        .cssBorder(colors.border, shape)
                        .alpha(if (usable) 1f else 0.4f)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text("Gasho に移す", style = GashoTheme.type.xs.copy(fontWeight = FontWeight.Medium), maxLines = 1)
                }
                DismissButton { onDismiss(outside.map { it.sessionId }) }
            }
        }
    }
    if (confirming) {
        EndDialog(worktree, onEnd, onEnded = { notice = it }, onClose = { confirming = false })
    }
}

/** EasyUI の Alert の閉じるボタンを、帯に合わせて小さくしたもの（`size-6 rounded-md` に 14dp の ×。指で触る画面では `pointer-coarse:size-8`）。 */
@Composable
private fun DismissButton(onClick: () -> Unit) {
    Box(
        Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(6.dp))
            .tappable(onClick = onClick)
            .semantics { contentDescription = "閉じる" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Lucide.X, contentDescription = null, size = 14.dp, tint = GashoTheme.colors.mutedForeground)
    }
}

@Composable
private fun EndDialog(worktree: WorktreeSessions, onEnd: suspend (List<String>) -> EndOutcome, onEnded: (String) -> Unit, onClose: () -> Unit) {
    // 開いたときの一覧: 終えた会話は、答えが来る前に worktree の一覧から外れる。
    val outside = remember { worktree.outside }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val muted = GashoTheme.colors.mutedForeground
    val working = outside.any { shownStatus(it) == SessionStatus.Busy || it.status == SessionStatus.Waiting }
    val now = rememberNow()
    val zone = LocalTimeZone.current
    Dialog(title = "この worktree の会話を Gasho に移しますか？", onDismissRequest = onClose, canDismiss = !busy, dismissOnOutside = false) {
        Column(Modifier.padding(top = Space.s2), verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
            Text(
                "Gasho の外（Orca や端末）で開いている次の会話の Claude Code を終了します。" + if (working) "作業中の会話は、作業が途中で止まります。" else "",
                style = GashoTheme.type.sm,
                color = muted,
            )
            Text("会話の記録は ${worktree.machine.name} に残ります。タブの左の過去の会話から、続けたい会話を Gasho で開き直せます。", style = GashoTheme.type.sm, color = muted)
        }
        Column(
            Modifier
                .padding(top = Space.s3)
                .fillMaxWidth()
                .heightIn(max = 240.dp)
                .cssBorder(GashoTheme.colors.border, RoundedCornerShape(Radius.lg))
                .verticalScroll(rememberScrollState())
                .padding(Space.s1),
            verticalArrangement = Arrangement.spacedBy(Space.s0_5),
        ) {
            for (s in outside) {
                Row(
                    Modifier.padding(horizontal = Space.s2, vertical = Space.s1_5),
                    horizontalArrangement = Arrangement.spacedBy(Space.s2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusDotView(statusDotLook(sessionDotStatus(s)))
                    Text(sessionLabel(s), Modifier.weight(1f), style = GashoTheme.type.sm, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(relativeTime(s.lastActivityAt ?: s.startedAt, now, zone), style = GashoTheme.type.xs, color = muted, maxLines = 1)
                }
            }
        }
        error?.let { ErrorText(it, Modifier.padding(top = Space.s3)) }
        DialogButtons {
            Button("キャンセル", onClick = onClose, kind = ButtonKind.Secondary, enabled = !busy)
            Button(
                if (busy) "終了しています…" else "終了する",
                kind = ButtonKind.Danger,
                enabled = !busy && outside.isNotEmpty(),
                onClick = {
                    scope.launch {
                        busy = true
                        error = null
                        when (val r = onEnd(outside.map { it.sessionId })) {
                            is EndOutcome.Failed -> {
                                busy = false
                                error = r.error
                            }
                            is EndOutcome.Ended -> {
                                onEnded(r.notice)
                                onClose()
                            }
                        }
                    }
                },
            )
        }
    }
}
