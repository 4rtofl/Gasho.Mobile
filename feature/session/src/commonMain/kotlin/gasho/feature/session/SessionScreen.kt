package gasho.feature.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.protocol.CommandResult
import gasho.core.protocol.SessionInfo
import gasho.core.state.route.SessionPanel
import gasho.core.state.worktree.EndOutcome
import gasho.core.ui.LaunchButton
import gasho.core.ui.OutsideSessions
import gasho.core.ui.RemoveSessionDialog
import gasho.core.ui.SessionTabs
import gasho.core.ui.rememberWorktreeLaunch

/** セッションの画面でできること。アプリが、Gasho サーバーと画面の移り変わりにつなぐ。 */
class SessionActions(
    val onHome: () -> Unit,
    /** 同じ worktree のほかのセッションを開く。 */
    val onOpenSession: (sessionId: String) -> Unit,
    /** パネル（ブランチのグラフ・ファイル）を開く。スマホでは、セッションの代わりに出す。 */
    val onOpenPanel: (SessionPanel) -> Unit,
    /** 読み込んだ所の前の会話を頼む。 */
    val onLoadOlder: () -> Unit,
    /** 最新の会話を頼み直す。 */
    val onRetry: () -> Unit,
    /** working server に、プランの使用量を読ませる（読んだ値が [maxAgeMs] より古ければ）。 */
    val onReadUsage: (maxAgeMs: Long) -> Unit,
    /** worktree の一番上のフォルダーで、既定のエージェントのセッションを始める。 */
    val onLaunch: suspend () -> CommandResult,
    /** セッションを削除する。失敗したら理由を返す。 */
    val onRemove: suspend (SessionInfo) -> String?,
    /** 画面の上のお知らせ。 */
    val onNotice: (String) -> Unit,
    /** 「Gasho の外で…」の帯を、今開いている会話が開いているあいだ閉じる。 */
    val onDismissOutside: (worktree: String, sessionIds: List<String>) -> Unit,
    /** Gasho の外の会話の Claude Code を終える。 */
    val onEndOutside: suspend (machine: String, sessionIds: List<String>) -> EndOutcome,
    /** Claude Code がフォルダーを信頼するか聞いた。無ければ、始められなかった理由として出す（信頼のダイアログは回 8 で作る）。 */
    val onAskTrust: ((warnings: List<String>) -> Unit)? = null,
    val composer: ComposerActions = ComposerActions.None,
)

/**
 * セッションの画面（Web の `views/session.tsx` の `SessionView`）。上から「Gasho の外で…」の帯、タブの行、ヘッダー
 * （[headerShown] のときだけ）、会話、下の欄。[visible]: アプリが見えているか（見えているあいだだけ、使用量を頼む）。
 */
@Composable
fun SessionScreen(ui: SessionUiState, actions: SessionActions, headerShown: Boolean, visible: Boolean = true) {
    when (ui) {
        is SessionUiState.NotShown -> SessionNotShown(ui, actions.onHome)
        is SessionUiState.Shown -> Shown(ui, actions, headerShown, visible)
    }
}

@Composable
private fun Shown(ui: SessionUiState.Shown, actions: SessionActions, headerShown: Boolean, visible: Boolean) {
    val worktree = ui.worktree
    val launch = rememberWorktreeLaunch(worktree.id)
    var removing by remember { mutableStateOf<SessionInfo?>(null) }
    Column(Modifier.fillMaxSize()) {
        OutsideSessions(
            worktree = worktree,
            dismissed = ui.dismissedOutside,
            onDismiss = { ids -> actions.onDismissOutside(worktree.id, ids) },
            onEnd = { ids -> actions.onEndOutside(worktree.machine.id, ids) },
        )
        SessionTabs(
            worktree = worktree,
            current = ui.session.sessionId,
            unread = ui.unread,
            marks = ui.marks,
            launch = LaunchButton(canLaunch = ui.canLaunch, launching = launch.launching),
            error = launch.error,
            onOpen = actions.onOpenSession,
            // 過去の会話の一覧は回 7 で作る（docs/screens.md）。
            onHistory = {},
            onLaunch = {
                if (ui.canLaunch) launch.launch(actions.onLaunch, onLaunched = actions.onOpenSession, onAskTrust = actions.onAskTrust)
            },
            onAskRemove = { removing = it },
            onRemove = actions.onRemove,
            onNotice = actions.onNotice,
        )
        if (headerShown) SessionHeaderView(ui.header, actions.onHome, actions.onOpenPanel)
        Box(Modifier.fillMaxWidth().weight(1f)) {
            // セッションが変わったら、スクロールと開いた畳みを捨てる。
            key(ui.machine.id, ui.session.sessionId) {
                Transcript(
                    state = ui.transcript,
                    source = ui.media,
                    onLoadOlder = actions.onLoadOlder,
                    onRetry = actions.onRetry,
                    pending = ui.pending,
                    footer = { ComposerView(ui.composer, actions.composer) },
                )
            }
        }
        SessionFooterView(ui.footer, actions.onReadUsage, visible)
    }
    removing?.let { s ->
        key(s.sessionId) {
            RemoveSessionDialog(
                machine = worktree.machine,
                session = s,
                onRemove = { actions.onRemove(s) },
                onClose = { removing = null },
            )
        }
    }
}

/**
 * Gasho が出さないセッションのページ（Web の `SessionNotShown`、`mx-auto max-w-3xl p-6 text-sm`）。この端末から始めた
 * ばかりなら、working server が一覧に載せるまで、起動していると言う。
 */
@Composable
private fun SessionNotShown(ui: SessionUiState.NotShown, onHome: () -> Unit) {
    val muted = GashoTheme.colors.mutedForeground
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        // まわりの文字は `text-sm`（14px・行の高さ 20px）なので、行の下が 4px 空く。
        BackLink(onHome, Modifier.padding(bottom = 4.dp))
        if (ui.starting) {
            Row(
                Modifier.padding(top = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spinner(16.dp, muted)
                Text(ui.text, style = GashoTheme.type.sm, color = muted)
            }
        } else {
            Text(ui.text, Modifier.padding(top = 16.dp), style = GashoTheme.type.sm, color = muted)
        }
    }
}
