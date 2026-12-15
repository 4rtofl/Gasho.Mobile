// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.AgentKind
import gasho.core.protocol.CommandResult
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionCommand
import gasho.core.protocol.SessionInfo
import gasho.core.state.AppStore
import gasho.core.state.route.Navigator
import gasho.core.state.route.Route
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

// Web の `components/session-menu.tsx`（`removeSession` とダイアログの命令）・`components/session-history.tsx`・
// `components/hibernation-notice.tsx` と `lib/session-launch.ts` の写し（Gasho.Web de26cba）。セッションのタブの「×」と
// メニュー、過去の会話、worktree の「＋」、「Gasho の外で…」の帯、休止からの再開が使う。

/** セッションのメニューで選べること（Web の `SessionAction`）。 */
enum class SessionAction { Rename, Fork, Remove }

/** メニューの項目を選んだときのセッションと、すること（Web の `SessionActionRequest`）。 */
data class SessionActionRequest(val action: SessionAction, val machine: MachineInfo, val session: SessionInfo)

/** 名前の変更の答えを待つ時間（Gasho サーバーより少し長い）。 */
private val RENAME_WAIT = 50.seconds

/** フォークの答えを待つ時間（Claude Code を始めてから名前を付けるので、Gasho サーバーより少し長い）。 */
private val FORK_WAIT = 95.seconds

/** 過去の会話の一覧の答えを待つ時間。 */
private val HISTORY_WAIT = 20.seconds

/** 過去の会話を開き直す答えを待つ時間（Gasho サーバーが Claude Code の起動を待つより少し長い）。 */
private val RESUME_WAIT = 50.seconds

/** セッションのタブを固定する（[pinned] が false なら解除する）。どの端末でも同じになる。できなければ理由を返す。 */
suspend fun pinSession(store: AppStore, machine: String, sessionId: String, pinned: Boolean): String? {
    val r = store.sendCommand(machine, SessionCommand.SessionPin(sessionId, pinned))
    if (r.ok) return null
    return r.error ?: if (pinned) "タブを固定できませんでした。" else "タブの固定を解除できませんでした。"
}

/** セッションの名前を [name]（前後の空白を除く）に変える。 */
suspend fun renameSession(store: AppStore, machine: String, sessionId: String, name: String): CommandResult =
    store.sendCommand(machine, SessionCommand.SessionRename(sessionId, name.jsTrim()), RENAME_WAIT).result

/** 会話をここまで引き継いだ新しいセッションを、[name]（前後の空白を除く）で始める。 */
suspend fun forkSession(store: AppStore, machine: String, sessionId: String, name: String): CommandResult =
    store.sendCommand(machine, SessionCommand.SessionFork(sessionId, name.jsTrim()), FORK_WAIT).result

/** worktree の過去の会話（どの Claude Code も開いていないもの、新しい順）を読む。 */
suspend fun sessionHistory(store: AppStore, worktree: WorktreeSessions): CommandResult =
    store.sendCommand(worktree.machine.id, SessionCommand.SessionHistory(worktree.path, worktree.subfolders), HISTORY_WAIT).result

/** 過去の会話を、Gasho から始めたセッションとして開き直す。 */
suspend fun resumeConversation(store: AppStore, machine: String, sessionId: String): CommandResult =
    store.sendCommand(machine, SessionCommand.SessionResume(sessionId), RESUME_WAIT).result

/** 休止から戻れなかったセッションを、もう一度戻す。 */
suspend fun wakeSession(store: AppStore, machine: String, sessionId: String): CommandResult =
    store.sendCommand(machine, SessionCommand.SessionWake(sessionId)).result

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

/**
 * フォルダー [cwd] で、[agent] のセッションを [name]（null なら gasho-daemon かエージェントが付ける）で始める。[trust] なら、Claude Code が
 * フォルダーを信頼するか聞いたとき、gasho-daemon が「信頼する」と答える。Claude Code は、エージェントを名乗らずに始める。
 */
suspend fun launchSession(store: AppStore, machine: String, cwd: String, agent: AgentKind, name: String? = null, trust: Boolean = false): CommandResult =
    store.sendCommand(
        machine,
        SessionCommand.SessionLaunch(cwd = cwd, name = name, trust = trust.takeIf { it }, agent = agent.takeIf { it != AgentKind.Claude }),
        LAUNCH_WAIT,
    ).result

/**
 * 新しいセッションの欄を、始められなかったフォルダーのために開くときの中身（Web の `views/launch.tsx` の `LaunchInitial`）:
 * working server とフォルダー、始められなかった理由（[error]）か、Claude Code がフォルダーを信頼するか聞いたこと（[trust] に
 * Claude Code が指摘したこと）と、始めようとしたエージェント（null なら既定のもの）。
 */
data class LaunchInitial(
    val machine: String,
    val folder: String,
    val error: String? = null,
    val trust: List<String>? = null,
    val agent: AgentKind? = null,
)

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
