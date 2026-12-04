package gasho.core.state.worktree

import gasho.core.protocol.AgentKind
import gasho.core.protocol.CommandResult
import gasho.core.protocol.SessionCommand
import gasho.core.state.AppStore
import gasho.core.state.route.Navigator
import gasho.core.state.route.Route
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

// Web の `components/session-menu.tsx` の `removeSession` と `lib/session-launch.ts` の写し（Gasho.Web de26cba）。
// セッションのタブの「×」とメニューの「削除」、worktree の「＋」、「Gasho の外で…」の帯が使う。

/** 削除の答えを待つ時間（Gasho サーバーが Claude Code の終わりを待つより少し長い）。 */
private val REMOVE_WAIT = 50.seconds

/** 新しいセッションの答えを待つ時間（Gasho サーバーより少し長い）。 */
private val LAUNCH_WAIT = 60.seconds

/**
 * セッションを削除する。開いていた画面は、次のタブ（無ければ前のタブ、それも無ければ worktree の画面）へ、履歴を増やさずに移る。
 * gasho-daemon は Claude Code の終わりを待つ前に一覧から外すので、一覧から消えた時点で移る（答えが来るまで「見つかりません」と出さない）。
 * 削除できなかったら、その理由を返す。
 */
suspend fun removeSession(store: AppStore, navigator: Navigator, machine: String, sessionId: String, via: String? = null): String? {
    // 消える前の形から。
    val m = store.state.value.machines.firstOrNull { it.id == machine }
    val session = m?.sessions?.firstOrNull { it.sessionId == sessionId }
    val worktree = if (m != null && session != null) worktreesByLastUse(listOf(m)).firstOrNull { it.id == worktreeId(machine, session) } else null
    fun leave() {
        val route = navigator.current
        if (route !is Route.Session || route.machine != machine || route.sessionId != sessionId) return
        val tab = worktree?.let { tabAfterRemoval(it, sessionId) }
        val path = worktree?.path ?: session?.worktree?.path ?: session?.cwd
        navigator.go(
            when {
                tab != null -> Route.Session(machine, tab.sessionId)
                path != null -> Route.Worktree(machine, path)
                else -> Route.Home
            },
            replace = true,
        )
    }
    return coroutineScope {
        val watch = if (session == null) {
            null
        } else {
            launch {
                store.state.first { s -> s.machines.firstOrNull { it.id == machine }?.sessions?.none { it.sessionId == sessionId } == true }
                leave()
            }
        }
        val r = store.sendCommand(machine, SessionCommand.SessionRemove(sessionId, via), REMOVE_WAIT)
        watch?.cancel()
        if (!r.ok) return@coroutineScope r.error ?: "削除できませんでした。"
        leave()
        null
    }
}

/** worktree の一番上のフォルダー [cwd] で、[agent] のセッションを始める。Claude Code は、エージェントを名乗らずに始める。 */
suspend fun launchSession(store: AppStore, machine: String, cwd: String, agent: AgentKind): CommandResult =
    store.sendCommand(machine, SessionCommand.SessionLaunch(cwd = cwd, agent = agent.takeIf { it == AgentKind.Codex }), LAUNCH_WAIT).result

/** Gasho の外の会話の終わりを待つ時間（Gasho サーバーが Claude Code の終わりを待つより少し長い）。 */
private val END_WAIT = 35.seconds

/** [endOutsideSessions] の結果。終えたら画面に出す知らせ、終えられなかったらその理由。 */
sealed interface EndOutcome {
    data class Ended(val notice: String) : EndOutcome

    data class Failed(val error: String) : EndOutcome
}

/**
 * Gasho の外（Orca や端末）で開いている会話の Claude Code を終える（Web の `components/outside-sessions.tsx` の `EndDialog`）。
 * 会話は worktree の過去の会話に入り、そこから 1 つずつ開き直す（まとめて開くと、多くのセッションが一度に始まりうる）。
 */
suspend fun endOutsideSessions(store: AppStore, machine: String, sessionIds: List<String>): EndOutcome {
    val r = store.sendCommand(machine, SessionCommand.SessionEnd(sessionIds), END_WAIT)
    if (!r.ok) return EndOutcome.Failed(r.error ?: "終了できませんでした。")
    val ended = "${r.result.ended.orEmpty().size} 件の会話の Claude Code を終了しました。タブの左の過去の会話から、Gasho で開き直せます。"
    return EndOutcome.Ended(listOfNotNull(ended, r.result.warning?.takeIf { it.isNotEmpty() }).joinToString(" "))
}
