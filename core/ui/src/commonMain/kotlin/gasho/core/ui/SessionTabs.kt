package gasho.core.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionInfo
import gasho.core.state.SessionKey
import gasho.core.state.worktree.WorktreeSessions
import gasho.core.state.worktree.sessionActionsUnavailable
import gasho.core.state.worktree.sessionAgent
import gasho.core.state.worktree.sessionDot
import gasho.core.state.worktree.sessionLabel
import gasho.core.state.worktree.statusDotLook
import gasho.core.state.worktree.workRemovalStops
import kotlinx.coroutines.launch

// Web の `components/session-tabs.tsx` の写し（Gasho.Web de26cba）。セッションの画面と worktree の画面の上に出す。

/** タブの行の「＋」の状態（Web の `useWorktreeLaunch`）。 */
data class LaunchButton(val canLaunch: Boolean, val launching: Boolean)

/**
 * worktree のセッションのタブの行（`flex items-center border-b` の中の `nav`）。左から、過去の会話のボタン、Gasho が出す
 * セッションのタブ（始まった順）、「＋」、起動できなかった理由。[current] のタブに下線を引き、最初に見える所まで動かす。
 *
 * タブの「×」は、作業を止めるか送信待ちを捨てるときは [onAskRemove] で先に聞き、それ以外はすぐ [onRemove] で消す。
 * 消せなかった理由は、行に場所が無いことがあるので [onNotice] で画面の上に出す。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SessionTabs(
    worktree: WorktreeSessions,
    current: String?,
    unread: Set<SessionKey>,
    marks: Boolean,
    launch: LaunchButton,
    error: String?,
    onOpen: (sessionId: String) -> Unit,
    onHistory: () -> Unit,
    onLaunch: () -> Unit,
    onAskRemove: (SessionInfo) -> Unit,
    onRemove: suspend (SessionInfo) -> String?,
    onNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GashoTheme.colors
    val machine = worktree.machine
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val px = 1.dp.toPx()
                drawRect(colors.border, Offset(0f, size.height - px), Size(size.width, px))
            }
            // 下の 1dp は縁の線（Web は、タブの並び `h-9` の外に `border-b` を引く）。
            .padding(bottom = 1.dp)
            .horizontalScroll(rememberScrollState())
            .semantics { contentDescription = "この worktree のセッション" }
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val historyUsable = machine.connected && machine.canResume == true && machine.canLaunch == true
        SquareButton(enabled = historyUsable, label = "過去の会話", onClick = onHistory) {
            Icon(Lucide.RotateCcwClock, contentDescription = null, size = 16.dp, tint = colors.mutedForeground)
        }
        for (s in worktree.sessions) {
            key(s.sessionId) {
                Tab(machine, s, open = s.sessionId == current, unread, marks, onOpen, onAskRemove, onRemove, onNotice)
            }
        }
        SquareButton(enabled = launch.canLaunch && !launch.launching, label = "この worktree で新しいセッションを起動", onClick = onLaunch) {
            if (launch.launching) Spinner(16.dp, colors.mutedForeground) else Icon(Lucide.Plus, contentDescription = null, size = 16.dp, tint = colors.mutedForeground)
        }
        error?.let { ErrorLine(it) }
    }
}

/** タブの行の 36dp の四角いボタン（`size-9 rounded-md text-muted-foreground disabled:opacity-40`）。 */
@Composable
private fun SquareButton(enabled: Boolean, label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(6.dp))
            .tappable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label }
            .alpha(if (enabled) 1f else 0.4f),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tab(
    machine: MachineInfo,
    s: SessionInfo,
    open: Boolean,
    unread: Set<SessionKey>,
    marks: Boolean,
    onOpen: (String) -> Unit,
    onAskRemove: (SessionInfo) -> Unit,
    onRemove: suspend (SessionInfo) -> String?,
    onNotice: (String) -> Unit,
) {
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    val tint = if (open) colors.foreground else colors.mutedForeground
    val label = sessionLabel(s)
    val requester = remember { BringIntoViewRequester() }
    if (open) LaunchedEffect(Unit) { requester.bringIntoView() }
    Row(
        Modifier
            .height(36.dp)
            .widthIn(max = 224.dp)
            .bringIntoViewRequester(requester)
            .drawBehind {
                if (!open) return@drawBehind
                val inset = 6.dp.toPx()
                val h = 2.dp.toPx()
                drawRoundRect(colors.foreground, Offset(inset, size.height - h), Size(size.width - inset * 2, h), CornerRadius(h / 2))
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .weight(1f, fill = false)
                .fillMaxHeight()
                .tappable { if (!open) onOpen(s.sessionId) }
                .semantics(mergeDescendants = true) { selected = open }
                .padding(start = 10.dp, end = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDotView(statusDotLook(sessionDot(machine, s, unread)))
            if (marks) AgentMark(sessionAgent(s))
            Text(label, Modifier.weight(1f, fill = false), style = GashoTheme.type.xs, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val background = s.background.orEmpty().size
            if (machine.connected && background > 0) {
                Spinner(12.dp, tw.sky400, contentDescription = "バックグラウンドで $background 件実行中")
            }
        }
        CloseTabButton(machine, s, label, tint, onAskRemove, onRemove, onNotice)
    }
}

/**
 * タブの右の「×」（EasyUI の Badge の `onRemove` の ×。`size-5 rounded-full opacity-60`。指で触る画面では `pointer-coarse:size-8`
 * で、× と回る輪も 14dp）。削除が作業を止めるか送信待ちを
 * 捨てるときは先に聞き、それ以外はすぐ消して、消えるまで回る。メニューの項目が使えるときに使える。
 */
@Composable
private fun CloseTabButton(
    machine: MachineInfo,
    s: SessionInfo,
    label: String,
    tint: Color,
    onAskRemove: (SessionInfo) -> Unit,
    onRemove: suspend (SessionInfo) -> String?,
    onNotice: (String) -> Unit,
) {
    val unavailable = sessionActionsUnavailable(machine)
    val stops = workRemovalStops(s)
    val asks = stops.working || stops.pending > 0
    var removing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val enabled = unavailable == null && !removing
    Box(
        Modifier
            .padding(end = 6.dp)
            .size(32.dp)
            .clip(CircleShape)
            .tappable(enabled = enabled) {
                if (asks) {
                    onAskRemove(s)
                    return@tappable
                }
                removing = true
                scope.launch {
                    // 消えたら、タブは一覧と一緒に無くなる。それまで回る。
                    val error = onRemove(s) ?: return@launch
                    removing = false
                    onNotice("「$label」：$error")
                }
            }
            .semantics { contentDescription = "$label を削除" }
            .alpha(if (removing || enabled) 0.6f else 0.25f),
        contentAlignment = Alignment.Center,
    ) {
        if (removing) Spinner(14.dp, tint) else Icon(Lucide.X, contentDescription = null, size = 14.dp, tint = tint)
    }
}

@Composable
private fun ErrorLine(text: String) {
    Text(
        text,
        Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        style = GashoTheme.type.xs,
        color = GashoTheme.tailwind.red400,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
