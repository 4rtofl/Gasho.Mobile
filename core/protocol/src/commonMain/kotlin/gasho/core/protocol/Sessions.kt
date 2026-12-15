// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable

// セッションと、その中のもの。元は Gasho.Web の packages/protocol/src/index.ts（core/protocol/reference/index.ts）。
// 省けるフィールドは null を既定にし、「無い」を null、「空」を空のリストで読む（受ける側の決まり 2）。

/** Claude Code が裏で動かしている作業（`BackgroundTask`）。 */
@Serializable
data class BackgroundTask(
    val id: String,
    val kind: BackgroundTaskKind,
    val title: String,
    val command: String? = null,
    val startedAt: RoundedLong? = null,
)

@Serializable
data class GitHubRepo(
    val owner: String,
    val name: String,
    val url: String,
)

@Serializable
data class PrLink(
    val number: RoundedInt,
    val url: String,
    val repository: String,
)

/** フォルダーの中にある Git のリポジトリ（`SessionRepo`）。 */
@Serializable
data class SessionRepo(
    val path: String,
    val branch: String? = null,
    val github: GitHubRepo? = null,
)

/** セッションのフォルダーがある worktree（`SessionWorktree`）。 */
@Serializable
data class SessionWorktree(
    val path: String,
    val repo: String,
    val branch: String? = null,
)

/** working server に登録したリポジトリ（`RegisteredRepo`）。 */
@Serializable
data class RegisteredRepo(
    val path: String,
    val github: GitHubRepo? = null,
    val worktrees: List<RepoWorktree>,
    val error: String? = null,
)

@Serializable
data class RepoWorktree(
    val path: String,
    val branch: String? = null,
)

/** `MachineInfo.folders` があるリポジトリ（`FolderRepo`）。 */
@Serializable
data class FolderRepo(
    val path: String,
    val worktreeCount: RoundedInt,
)

@Serializable
data class SessionInfo(
    val sessionId: String,
    val agent: AgentKind? = null,
    val pid: RoundedInt? = null,
    val cwd: String,
    val name: String? = null,
    val title: String? = null,
    val kind: String? = null,
    val status: SessionStatus,
    val waitingFor: String? = null,
    val startedAt: RoundedLong? = null,
    val bridgeSessionId: String? = null,
    val rcMode: RcMode,
    val gitBranch: String? = null,
    val github: GitHubRepo? = null,
    val prLinks: List<PrLink>,
    val costUSD: Double? = null,
    val lastActivityAt: RoundedLong? = null,
    val managed: Boolean? = null,
    val pendingInputs: RoundedInt? = null,
    val previousSessionIds: List<String>? = null,
    val account: String? = null,
    val repos: List<SessionRepo>? = null,
    val worktree: SessionWorktree? = null,
    val model: String? = null,
    val effort: EffortLevel? = null,
    val ultracode: Boolean? = null,
    /** Claude Code の Fast がこのセッションでオンか（Gasho から起動したセッション）。 */
    val fast: Boolean? = null,
    /** タブを固定しているか（Beta 機能 session-tab-pin が有効なときだけ載る）。 */
    val pinned: Boolean? = null,
    val tokens: TokenUsage? = null,
    val tokenHours: List<TokenHour>? = null,
    val context: ContextWindow? = null,
    val limits: PlanLimits? = null,
    val permissionRequests: List<PermissionRequestInfo>? = null,
    val background: List<BackgroundTask>? = null,
    val hibernation: Hibernation? = null,
    val resumeError: String? = null,
    val launchedBy: SessionParent? = null,
    /**
     * このセッションが今使ってよい Senju の画面（Beta 機能 senju）。人の always の答えか screen.grant で付き、gasho-daemon の
     * メモリーにだけある。セッションのカードに出すためのもので、Gasho サーバーはこれを、命令を通す根拠にしない。
     */
    val screenGrants: List<ScreenGrant>? = null,
)

/** `gasho-daemon session launch` でセッションを始めたセッション（`SessionParent`）。 */
@Serializable
data class SessionParent(
    val sessionId: String,
    val cwd: String,
)

/** Claude Code がツールを使う前に求める権限の確認（`PermissionRequestInfo`）。 */
@Serializable
data class PermissionRequestInfo(
    val id: String,
    val toolName: String,
    val input: String,
    val summary: String? = null,
    val at: RoundedLong,
    val always: String? = null,
    val questions: List<AskedQuestion>? = null,
    val plan: String? = null,
    val answerAsMessage: Boolean? = null,
    /**
     * gasho-daemon が、セッションの画面の道具が Senju を使う前に自分で聞く問い（Beta 機能 senju）。allow はこの 1 回、
     * always はこのセッションのあいだ（説明は [always] の文）、deny は断る（添えた文はエージェントに伝わる）。
     * [ScreenAsk.holder] があるときは allow を出さず、always で許可をこのセッションに移す。
     */
    val screen: ScreenAsk? = null,
)

/** AskUserQuestion の 1 つの問い（`AskedQuestion`）。 */
@Serializable
data class AskedQuestion(
    val question: String,
    val header: String? = null,
    val options: List<AskedOption>,
    val multiSelect: Boolean? = null,
)

@Serializable
data class AskedOption(
    val label: String,
    val description: String? = null,
    val preview: String? = null,
)

/** AskUserQuestion の 1 つの問いへの答え（`QuestionAnswer`）。`picked` は `options` の番号。 */
@Serializable
data class QuestionAnswer(
    val picked: List<RoundedInt>,
    val text: String? = null,
)
