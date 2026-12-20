// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.worktree

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.pageContent
import gasho.core.designsystem.semibold
import gasho.core.protocol.AgentKind
import gasho.core.protocol.CommandResult
import gasho.core.protocol.SessionInfo
import gasho.core.state.worktree.EndOutcome
import gasho.core.state.worktree.LaunchInitial
import gasho.core.state.worktree.SessionActionRequest
import gasho.core.state.worktree.worktreeOrigin
import gasho.core.state.worktree.worktreeTitle
import gasho.core.ui.BackLink
import gasho.core.ui.LaunchButton
import gasho.core.ui.OutsideSessions
import gasho.core.ui.SessionHistoryActions
import gasho.core.ui.SessionTabs
import gasho.core.ui.rememberWorktreeLaunch

// Web の `views/worktree.tsx` の写し（Gasho.Web de26cba）。セッションの無い worktree: working server に登録したリポジトリの
// worktree か、セッションが全部無くなってもこの端末がサイドバーに残しているもの。タブの行から、新しいセッションを始め（「＋」）、
// 過去の会話を開き直せる。

/** worktree の画面でできること。アプリが、Gasho サーバーと画面の移り変わりにつなぐ。 */
class WorktreeActions(
    val onHome: () -> Unit,
    /** この worktree のセッションを開く。[replace] なら、この画面を履歴に残さない。 */
    val onOpenSession: (sessionId: String, replace: Boolean) -> Unit,
    /** worktree の一番上のフォルダーで、[agent]（null なら既定のエージェント）のセッションを始める。 */
    val onLaunch: suspend (agent: AgentKind?) -> CommandResult,
    /** セッションを、聞かずに削除する。失敗したら理由を返す。 */
    val onRemove: suspend (SessionInfo) -> String?,
    /** セッションのメニューで選んだもののダイアログを開く。 */
    val onAction: (SessionActionRequest) -> Unit,
    /** セッションのタブを固定する（false なら解除する）。できなければ理由を返す。 */
    val onPin: suspend (SessionInfo, pinned: Boolean) -> String? = { _, _ -> null },
    /** worktree のタブの並びを、この端末に置く（null なら消す）。 */
    val onTabOrder: (worktree: String, ids: List<String>?) -> Unit = { _, _ -> },
    /** タブの左の過去の会話。 */
    val history: SessionHistoryActions,
    /** 画面の上のお知らせ。 */
    val onNotice: (String) -> Unit,
    /** 「Gasho の外で…」の帯を、今開いている会話が開いているあいだ閉じる。 */
    val onDismissOutside: (worktree: String, sessionIds: List<String>) -> Unit,
    /** Gasho の外の会話の Claude Code を終える。 */
    val onEndOutside: suspend (machine: String, sessionIds: List<String>) -> EndOutcome,
    /** Claude Code がフォルダーを信頼するか聞いた。新しいセッションの欄を、そのフォルダーで開く。 */
    val onAskTrust: (LaunchInitial) -> Unit,
    /** この端末が覚えている worktree を、サイドバーから外してホームへ戻る。 */
    val onForget: () -> Unit,
)

/** [tabOrder]: この端末で並べた、この worktree のタブの順（null なら始めた順）。 */
@Composable
fun WorktreeScreen(ui: WorktreeUiState, actions: WorktreeActions, view: (@Composable () -> Unit)? = null, tabOrder: List<String>? = null) {
    when (ui) {
        is WorktreeUiState.NotFound -> NotFound(ui, actions.onHome)
        is WorktreeUiState.Redirect -> LaunchedEffect(ui.sessionId) { actions.onOpenSession(ui.sessionId, true) }
        is WorktreeUiState.Shown -> Shown(ui, actions, view, tabOrder)
    }
}

/** サイドバーに無い worktree（`mx-auto max-w-3xl p-6 text-sm text-muted-foreground`）。 */
@Composable
private fun NotFound(ui: WorktreeUiState.NotFound, onHome: () -> Unit) {
    Column(Modifier.fillMaxSize().pageContent(768.dp, padding = 24.dp)) {
        // まわりの文字は `text-sm`（14px・行の高さ 20px）なので、行の下が 4px 空く。
        BackLink(onHome, Modifier.padding(bottom = 4.dp))
        Text(
            if (ui.loading) "読み込み中…" else "この worktree はサイドバーにありません。",
            Modifier.padding(top = 16.dp),
            style = GashoTheme.type.sm,
            color = GashoTheme.colors.mutedForeground,
        )
    }
}

@Composable
private fun Shown(ui: WorktreeUiState.Shown, actions: WorktreeActions, view: (@Composable () -> Unit)?, tabOrder: List<String>?) {
    val worktree = ui.worktree
    val machine = worktree.machine
    val launch = rememberWorktreeLaunch(worktree.id)
    Column(Modifier.fillMaxSize()) {
        OutsideSessions(
            worktree = worktree,
            dismissed = ui.dismissedOutside,
            onDismiss = { ids -> actions.onDismissOutside(worktree.id, ids) },
            onEnd = { ids -> actions.onEndOutside(machine.id, ids) },
        )
        SessionTabs(
            worktree = worktree,
            current = null,
            unread = ui.unread,
            marks = ui.marks,
            launch = LaunchButton(canLaunch = ui.canLaunch, launching = launch.launching),
            error = launch.error,
            connected = ui.connected,
            history = actions.history,
            onOpen = { id -> actions.onOpenSession(id, false) },
            onLaunch = { agent ->
                if (ui.canLaunch) {
                    launch.launch(
                        run = { actions.onLaunch(agent) },
                        onLaunched = { id -> actions.onOpenSession(id, false) },
                        onAskTrust = { warnings -> actions.onAskTrust(LaunchInitial(machine.id, worktree.path, trust = warnings, agent = agent)) },
                    )
                }
            },
            onAction = actions.onAction,
            onRemove = actions.onRemove,
            onNotice = actions.onNotice,
            pins = ui.pins,
            onPin = actions.onPin,
            order = tabOrder,
            onOrder = { ids -> actions.onTabOrder(worktree.id, ids) },
        )
        // プラグインの画面は、タブの下の本文の代わりに出す（`min-h-0 flex-1 overflow-y-auto`）。
        if (view != null) {
            Box(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) { view() }
        } else {
            WorktreeBody(ui, actions)
        }
    }
}

/** セッションの無い worktree の本文（`mx-auto w-full max-w-3xl space-y-4 p-6 text-sm text-muted-foreground`）。 */
@Composable
private fun ColumnScope.WorktreeBody(ui: WorktreeUiState.Shown, actions: WorktreeActions) {
    val worktree = ui.worktree
    val machine = worktree.machine
    val muted = GashoTheme.colors.mutedForeground
    val type = GashoTheme.type
    Column(
        Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).pageContent(768.dp, padding = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // `space-y-4` の余白はボタンの下に付き、ボタンの行はその余白までの高さになるので、題はボタンの 16px 下に来る。
        BackLink(actions.onHome)
        Column {
            Text(
                worktreeTitle(worktree),
                Modifier.semantics { heading() },
                style = type.lg.semibold.copy(letterSpacing = (-0.025).em),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    if (worktree.name != null) append(worktreeOrigin(worktree)).append(" · ")
                    append(machine.name).append(" · ").append(worktree.path)
                },
                style = type.xs,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            "この worktree にセッションはありません。タブの右の「＋」で新しいセッションを起動するか、左の履歴から過去の会話を開き直せます。",
            style = type.sm,
            color = muted,
        )
        if (worktree.registered) {
            Text(
                "登録したリポジトリ${worktree.repo?.let { "（$it）" }.orEmpty()}の worktree なので、git の一覧にあるあいだはサイドバーに出ます。",
                style = type.sm,
                color = muted,
            )
        } else {
            Button("サイドバーから外す", onClick = actions.onForget, kind = ButtonKind.Secondary)
        }
    }
}
