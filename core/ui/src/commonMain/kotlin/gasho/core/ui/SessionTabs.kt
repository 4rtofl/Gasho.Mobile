// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Menu
import gasho.core.designsystem.component.MenuAnchor
import gasho.core.designsystem.component.MenuItem
import gasho.core.designsystem.component.MenuLabel
import gasho.core.designsystem.component.MenuNote
import gasho.core.designsystem.component.MenuSeparator
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.isDesktop
import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentOperation
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionInfo
import gasho.core.state.SessionKey
import gasho.core.state.worktree.SessionAction
import gasho.core.state.worktree.SessionActionRequest
import gasho.core.state.worktree.WorktreeSessions
import gasho.core.state.worktree.agentName
import gasho.core.state.worktree.agentProblem
import gasho.core.state.worktree.arrangeTabs
import gasho.core.state.worktree.canDo
import gasho.core.state.worktree.choosesAgent
import gasho.core.state.worktree.offeredAgents
import gasho.core.state.worktree.putBack
import gasho.core.state.worktree.rememberSessions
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
 * セッションのタブ（始まった順か、[order] の順）、「＋」、起動できなかった理由。[current] のタブに下線を引き、最初に見える所まで動かす。
 *
 * タブを長押しすると、セッションのメニュー（名前の変更・フォーク・削除）を出し、選んだものを [onAction] に渡す（ダイアログは
 * アプリの枠が出す: タブが描き直されても、フォークで画面が変わっても残す）。タブの「×」は、作業を止めるか送信待ちを捨てる
 * ときは [onAction] の削除で先に聞き、それ以外はすぐ [onRemove] で消す。消せなかった理由は、行に場所が無いことがあるので
 * [onNotice] で画面の上に出す。「＋」は既定のエージェントで始め（[onLaunch] に null）、Codex や Antigravity を選べる working server では
 * 長押しでエージェントを選ぶ。[connected]: Gasho サーバーにつながっているか（過去の会話の一覧が、つながり直したら読み直す）。
 * [trailing] は、タブを横に動かしても見えたままにする行の右端のもの（幅の広い形の、ヘッダーを出し入れするボタン。`mr-2`）。
 * [pins]: Beta 機能 session-tab-pin が有効か。有効なら、長押しのメニューで固定と解除をし（[onPin]。できなければ理由を返す）、
 * 固定したタブを左端にまとめて、状態の点とエージェントの印だけを出し、×を出さない（Chrome のタブの固定と同じ）。
 * [order]: この端末で並べたタブの順（Web の `useSavedOrder`。null なら始めた順）。固定したタブは固定したタブの後ろに、解除したタブは
 * 固定していないタブの先頭に置き、その順を [onOrder] で置く（Web はドラッグでも並べるが、アプリは固定と解除のときだけ並べる）。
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
    connected: Boolean,
    history: SessionHistoryActions,
    onOpen: (sessionId: String) -> Unit,
    onLaunch: (agent: AgentKind?) -> Unit,
    onAction: (SessionActionRequest) -> Unit,
    onRemove: suspend (SessionInfo) -> String?,
    onNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
    pins: Boolean = false,
    onPin: suspend (SessionInfo, pinned: Boolean) -> String? = { _, _ -> null },
    order: List<String>? = null,
    onOrder: (List<String>?) -> Unit = {},
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = GashoTheme.colors
    val machine = worktree.machine
    val scope = rememberCoroutineScope()
    val byId = worktree.sessions.associateBy { it.sessionId }
    val isPinned = { id: String -> pins && byId[id]?.pinned == true }
    val started = worktree.sessions.map { it.sessionId }
    val arranged = arrangeTabs(started, order)
    // [ids] を、固定したタブと固定していないタブの 2 つの列に分けたもの（Web の `lists`）。
    val lists = { ids: List<String> -> ids.partition(isPinned).toList() }
    // 答えを待つあいだに、ほかのタブの固定や解除で並びが変わることがある。断られたタブは、最後に描いた並びで、そのタブの列の中で
    // 戻す。始めた順と同じに見えるなら、並びを置かない（Web の `commit`）。
    val putBackTab by rememberUpdatedState { id: String, before: List<String> ->
        val ids = lists(arranged).flatMap { if (id in it) putBack(it, id, before) else it }
        onOrder(if (ids == lists(started).flatten()) null else rememberSessions(ids, order))
    }
    val pin = if (!pins) {
        null
    } else {
        { s: SessionInfo, pinned: Boolean ->
            // 固定したら固定したタブの後ろ、解除したら固定していないタブの先頭（Web の `pin`）。gasho-daemon が答えより先に一覧を送るので
            // 先に置く。断られたら、そのタブだけを前の場所に戻す。
            val shown = lists(arranged).flatten()
            val (p, o) = arranged.filter { it != s.sessionId }.partition(isPinned)
            onOrder(rememberSessions(p + s.sessionId + o, order))
            scope.launch {
                onPin(s, pinned)?.let {
                    putBackTab(s.sessionId, shown)
                    onNotice("「${sessionLabel(s)}」：$it")
                }
            }
            Unit
        }
    }
    val (pinned, others) = arranged.mapNotNull(byId::get).partition { isPinned(it.sessionId) }
    // `px-2 md:px-4`
    val inset = if (isDesktop()) 16.dp else 8.dp
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind {
                val px = 1.dp.toPx()
                drawRect(colors.border, Offset(0f, size.height - px), Size(size.width, px))
            }
            // 下の 1dp は縁の線（Web は、タブの並び `h-9` の外に `border-b` を引く）。
            .padding(bottom = 1.dp)
            .semantics { contentDescription = "この worktree のセッション" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // タブが行に入らなければ、横に動かす。理由の文は、その右の残りの幅に収め、入らない所を「…」にする（Web の
        // `truncate` は、タブの並びの残りの幅まで縮む）。[trailing] は、その右に置く（Web の `nav` の `flex-1` の外）。
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(start = inset, end = if (error == null) inset else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SessionHistory(worktree, connected, history)
                for (s in pinned + others) {
                    key(s.sessionId) {
                        Tab(machine, s, open = s.sessionId == current, unread, marks, onOpen, onAction, onRemove, onNotice, pin)
                    }
                }
                NewSessionButton(machine, launch, onLaunch)
            }
            error?.let { ErrorLine(it, Modifier.weight(1f, fill = false).padding(start = 4.dp, end = inset)) }
        }
        trailing?.let { Box(Modifier.padding(end = 8.dp)) { it() } }
    }
}

/**
 * タブの行の 36dp の四角いボタン（`size-9 rounded-md text-muted-foreground disabled:opacity-40`）。[onLongClick] があれば、
 * 長押しで押した所を渡す（Web の右クリックのメニュー。読み上げでは [longClickLabel] の操作）。
 */
@Composable
internal fun TabSquareButton(
    enabled: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    longClickLabel: String? = null,
    onLongClick: ((Offset) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .size(36.dp)
            .clip(RoundedCornerShape(6.dp))
            .tappable(
                enabled = enabled,
                onLongClickLabel = longClickLabel,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .semantics { contentDescription = label }
            .alpha(if (enabled) 1f else 0.4f),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * 「＋」（Web の `LaunchMenu` を付けたボタン）。押すと既定のエージェントで始める。Claude Code のほかのエージェント（Codex・
 * Antigravity）を選べる working server では、長押しでエージェントを選んで始める（既定のエージェントは変えない）。使えないエージェントは、
 * その理由を添えて押せなくする。
 */
@Composable
private fun NewSessionButton(machine: MachineInfo, launch: LaunchButton, onLaunch: (AgentKind?) -> Unit) {
    val colors = GashoTheme.colors
    var menuAt by remember { mutableStateOf<Offset?>(null) }
    TabSquareButton(
        enabled = launch.canLaunch && !launch.launching,
        label = "この worktree で新しいセッションを起動",
        onClick = { onLaunch(null) },
        longClickLabel = "エージェントを選んで起動",
        onLongClick = if (choosesAgent(machine)) ({ at -> menuAt = at }) else null,
    ) {
        if (launch.launching) Spinner(16.dp, colors.mutedForeground) else Icon(Lucide.Plus, contentDescription = null, size = 16.dp, tint = colors.mutedForeground)
    }
    val at = menuAt ?: return
    val pick = { agent: AgentKind ->
        menuAt = null
        onLaunch(agent)
    }
    Menu(anchor = MenuAnchor.At(at), onDismiss = { menuAt = null }, label = "エージェントを選んで起動") {
        MenuLabel("エージェントを選んで起動")
        val agents = offeredAgents(machine)
        for (agent in agents) MenuItem(agentName(agent), onClick = { pick(agent) }, enabled = agentProblem(machine, agent) == null)
        for (agent in agents) agentProblem(machine, agent)?.let { MenuNote(it) }
    }
}

/**
 * セッションのメニュー（Web の `SessionContextMenu`）。長押しした所 [at] に出す。見出し（セッションの名前）、「名前を変更…」、
 * 「フォーク…」（エージェントがフォークできるときだけ。セッションを始められない working server では押せない）、区切り、
 * 「削除…」。使えないときは押せず、下に理由を出す。選んだものは、メニューを閉じてから [onPick] に渡す。[onPin] があれば、
 * 「フォーク…」の下に「タブを固定」か「固定を解除」を出し、ダイアログを出さずにすぐ送る。
 */
@Composable
private fun SessionMenu(
    machine: MachineInfo,
    s: SessionInfo,
    at: Offset,
    onDismiss: () -> Unit,
    onPick: (SessionActionRequest) -> Unit,
    onPin: ((SessionInfo, Boolean) -> Unit)?,
) {
    val unavailable = sessionActionsUnavailable(machine)
    val label = sessionLabel(s)
    val pick = { action: SessionAction ->
        onDismiss()
        onPick(SessionActionRequest(action, machine, s))
    }
    Menu(anchor = MenuAnchor.At(at), onDismiss = onDismiss, label = label) {
        MenuLabel(label)
        MenuItem("名前を変更…", onClick = { pick(SessionAction.Rename) }, icon = Lucide.Pencil, enabled = unavailable == null)
        if (canDo(machine, s, AgentOperation.Fork)) {
            MenuItem("フォーク…", onClick = { pick(SessionAction.Fork) }, icon = Lucide.GitFork, enabled = unavailable == null && machine.canLaunch == true)
        }
        if (onPin != null) {
            val pinned = s.pinned == true
            MenuItem(
                if (pinned) "固定を解除" else "タブを固定",
                onClick = {
                    onDismiss()
                    onPin(s, !pinned)
                },
                icon = if (pinned) Lucide.PinOff else Lucide.Pin,
                enabled = machine.connected && machine.canPinSessions == true,
            )
        }
        MenuSeparator(inset = true)
        MenuItem("削除…", onClick = { pick(SessionAction.Remove) }, icon = Lucide.Trash, enabled = unavailable == null, destructive = true)
        unavailable?.let { MenuNote(it) }
    }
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
    onAction: (SessionActionRequest) -> Unit,
    onRemove: suspend (SessionInfo) -> String?,
    onNotice: (String) -> Unit,
    onPin: ((SessionInfo, Boolean) -> Unit)?,
) {
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    var menuAt by remember { mutableStateOf<Offset?>(null) }
    // 固定したタブは名前を出さない。読み上げでは名前で呼ぶ。
    val pinned = onPin != null && s.pinned == true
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
                .tappable(onLongClickLabel = "メニューを開く", onLongClick = { at -> menuAt = at }) { if (!open) onOpen(s.sessionId) }
                .semantics(mergeDescendants = true) {
                    selected = open
                    if (pinned) contentDescription = label
                }
                .padding(start = 10.dp, end = if (pinned) 10.dp else 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusDotView(statusDotLook(sessionDot(machine, s, unread)))
            if (marks || pinned) AgentMark(sessionAgent(s))
            if (!pinned) {
                Text(label, Modifier.weight(1f, fill = false), style = GashoTheme.type.xs, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val background = s.background.orEmpty().size
                if (machine.connected && background > 0) {
                    Spinner(12.dp, tw.sky400, contentDescription = "バックグラウンドで $background 件実行中")
                }
            }
        }
        if (!pinned) CloseTabButton(machine, s, label, tint, onAction, onRemove, onNotice)
    }
    menuAt?.let { at -> SessionMenu(machine, s, at, onDismiss = { menuAt = null }, onPick = onAction, onPin = onPin) }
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
    onAction: (SessionActionRequest) -> Unit,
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
                    onAction(SessionActionRequest(SessionAction.Remove, machine, s))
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
private fun ErrorLine(text: String, modifier: Modifier) {
    Text(
        text,
        modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        style = GashoTheme.type.xs,
        color = GashoTheme.tailwind.red400,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
