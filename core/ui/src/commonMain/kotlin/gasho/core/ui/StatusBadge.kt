// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Badge
import gasho.core.designsystem.component.BadgeTone
import gasho.core.designsystem.component.Text
import gasho.core.protocol.Hibernation
import gasho.core.protocol.SessionStatus
import gasho.core.state.format.statusLabel
import gasho.core.state.worktree.DotStatus
import gasho.core.state.worktree.statusDotLook

/**
 * セッションの状態（Web の `components/status-badge.tsx` の `StatusBadge`）。作業中と待機中は点だけを出し（色と、作業中の波紋で
 * 見分ける）、文字は読み上げに渡す。確認待ちと、Gasho が分からない状態は札で文字を出す。休止から戻っている途中は「再開中」。
 * 点だけのときも札と同じ高さ（24dp）を取り、状態が変わっても横のものを動かさない。
 */
@Composable
fun StatusBadge(status: SessionStatus, hibernation: Hibernation? = null, modifier: Modifier = Modifier) {
    if (hibernation == Hibernation.Resuming) {
        Badge("再開中", modifier, tone = BadgeTone.Neutral, dot = true, pulse = true)
        return
    }
    if (status == SessionStatus.Busy || status == SessionStatus.Idle) {
        val label = statusLabel(status)
        Box(
            modifier.height(24.dp).semantics {
                role = Role.Image
                contentDescription = label
            },
            contentAlignment = Alignment.Center,
        ) { StatusDotView(statusDotLook(DotStatus.of(status))) }
        return
    }
    val tone = when (status) {
        SessionStatus.Waiting -> BadgeTone.Warning
        else -> BadgeTone.Neutral
    }
    Badge(statusLabel(status), modifier, tone = tone, dot = true, pulse = status == SessionStatus.Waiting)
}

/**
 * セッションの状態（Web の `views/session.tsx` の `SessionState`）。[status] が null なら、working server がオフライン
 * （`shrink-0 text-xs text-muted-foreground` の「オフライン」）。スマホでは上のバーに、幅の広い形ではヘッダーに出す。
 */
@Composable
fun SessionState(status: SessionStatus?, hibernation: Hibernation?, modifier: Modifier = Modifier) {
    if (status != null) {
        StatusBadge(status, hibernation, modifier)
    } else {
        Text("オフライン", modifier, style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground, maxLines = 1)
    }
}
