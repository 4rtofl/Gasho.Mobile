// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Popover
import gasho.core.designsystem.component.PopoverAlign
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.protocol.CommandResult
import gasho.core.protocol.PastConversation
import gasho.core.state.format.relativeTime
import gasho.core.state.worktree.WorktreeSessions
import kotlinx.coroutines.launch

// Web の `components/session-history.tsx` の写し（Gasho.Web de26cba。b324e26 と 60a3f3e を含む）。タブの行の左のボタンで、
// worktree の過去の会話（Claude Code がフォルダーに残していて、どの Claude Code も開いていないもの、新しい順）を出す。
// 選ぶと、Gasho から始めたセッションとして開き直す。

/** 過去の会話の一覧が頼むこと。 */
class SessionHistoryActions(
    /** worktree の過去の会話を読む。 */
    val load: suspend () -> CommandResult,
    /** 過去の会話を開き直す。 */
    val resume: suspend (sessionId: String) -> CommandResult,
    /** 開き直したセッションの画面へ移る。 */
    val open: (sessionId: String) -> Unit,
) {
    companion object {
        /** 何もしない（画面のテスト）。 */
        val None = SessionHistoryActions(load = { CommandResult(ok = true, history = emptyList()) }, resume = { CommandResult(ok = false) }, open = {})
    }
}

/** 開き直したが、移る前に伝えることがある（Web の `notice`）。 */
private data class HistoryNotice(val sessionId: String, val text: String)

/**
 * 過去の会話のボタンと一覧（`w-96 max-w-[calc(100vw-24px)] rounded-xl border bg-surface p-1.5 text-sm break-words shadow-xl`）。
 * 開くたびに読み直す。開いているあいだに Gasho サーバーとつながり直したら（[connected]）、読み直す。
 */
@Composable
internal fun SessionHistory(worktree: WorktreeSessions, connected: Boolean, actions: SessionHistoryActions) {
    val machine = worktree.machine
    val usable = machine.connected && machine.canResume == true && machine.canLaunch == true
    var open by remember { mutableStateOf(false) }
    var list by remember { mutableStateOf<List<PastConversation>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var resuming by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<HistoryNotice?>(null) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    // タブの行が無くなったら（ほかのセッションを開いた）、来た答えでは何も開かない（scope ごと止まる）。
    val scope = rememberCoroutineScope()

    fun load() {
        loading = true
        error = null
        scope.launch {
            val r = actions.load()
            loading = false
            if (!r.ok) error = r.error ?: "過去の会話を読み込めませんでした。" else list = r.history.orEmpty()
        }
    }

    fun resume(c: PastConversation) {
        if (resuming != null) return
        resuming = c.sessionId
        error = null
        scope.launch {
            val r = actions.resume(c.sessionId)
            resuming = null
            val id = r.sessionId
            val warning = r.warning
            when {
                !r.ok || id == null -> error = r.error ?: "会話を開き直せませんでした。"
                !warning.isNullOrEmpty() -> notice = HistoryNotice(id, warning)
                else -> {
                    open = false
                    actions.open(id)
                }
            }
        }
    }

    // 開いたときに Gasho サーバーにつながっていなかったか、開いているあいだに切れた: つながり直したら読み直す（最初に描いたときは
    // 閉じている）。
    LaunchedEffect(connected) { if (connected && open) load() }

    val colors = GashoTheme.colors
    TabSquareButton(
        enabled = usable,
        label = "過去の会話",
        onClick = {
            open = true
            notice = null
            load()
        },
        modifier = Modifier.onGloballyPositioned { bounds = it.boundsInRoot() },
    ) {
        Icon(Lucide.RotateCcwClock, contentDescription = null, size = 16.dp, tint = if (open) colors.foreground else colors.mutedForeground)
    }
    if (!open) return
    val muted = colors.mutedForeground
    Popover(
        anchor = bounds,
        onDismiss = { open = false },
        align = PopoverAlign.Start,
        width = 384.dp,
        contentPadding = PaddingValues(6.dp),
        label = "過去の会話",
        gap = 4.dp,
    ) {
        Text("過去の会話", Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 6.dp), style = GashoTheme.type.xs, color = muted)
        val shownNotice = notice
        val shownList = list
        when {
            shownNotice != null -> Column(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AmberNote(shownNotice.text)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button("開く", onClick = {
                        open = false
                        actions.open(shownNotice.sessionId)
                    })
                }
            }
            loading && shownList == null -> Row(
                Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spinner(16.dp, muted)
                Text("読み込んでいます…", style = GashoTheme.type.sm, color = muted)
            }
            shownList != null && shownList.isEmpty() ->
                Text("開いていない過去の会話はありません。", Modifier.padding(horizontal = 8.dp, vertical = 6.dp), style = GashoTheme.type.sm, color = muted)
            else -> Column(Modifier.heightIn(max = 384.dp).verticalScroll(rememberScrollState())) {
                for (c in shownList.orEmpty()) PastRow(c, worktree.path, resuming, onPick = { resume(c) })
            }
        }
        error?.let { Text(it, Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 4.dp), style = GashoTheme.type.xs, color = GashoTheme.tailwind.red400) }
    }
}

/** 過去の会話の 1 行（`rounded-lg px-2 py-1.5`）。題と、いつ・どのフォルダーか（worktree の一番上でなければ）。 */
@Composable
private fun PastRow(c: PastConversation, worktreePath: String, resuming: String?, onPick: () -> Unit) {
    val muted = GashoTheme.colors.mutedForeground
    val now = rememberNow()
    val zone = LocalTimeZone.current
    val sub = when {
        c.cwd == worktreePath -> null
        c.cwd.startsWith("$worktreePath/") -> c.cwd.substring(worktreePath.length + 1)
        else -> c.cwd
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .tappable(enabled = resuming == null, onClick = onPick)
            .alpha(if (resuming != null && resuming != c.sessionId) 0.5f else 1f)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(c.title ?: "（題のない会話）", style = GashoTheme.type.sm, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                relativeTime(c.lastActivityAt, now, zone) + (sub?.let { " · $it" } ?: ""),
                style = GashoTheme.type.xs,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (resuming == c.sessionId) Spinner(16.dp, muted)
    }
}
