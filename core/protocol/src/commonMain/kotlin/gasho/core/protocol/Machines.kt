// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable

// working server（Claude Code と gasho-daemon が動くマシン）と、Gasho サーバー自身。

/** working server に入っているエージェント（`AgentInfo`）。 */
@Serializable
data class AgentInfo(
    val status: AgentStatus,
    val version: String? = null,
    val canLaunch: Boolean? = null,
    val operations: List<AgentOperation>? = null,
)

/**
 * working server に保存したエージェントのアカウント（`AgentAccount`）。`id` は、エージェントの元のフォルダー（~/.claude・~/.codex・
 * ~/.gemini）のものが "home"、ほかは乱数。`plan` は Claude の subscriptionType、Codex の planType。`default` は新しいセッションが
 * 使うもの。`api` は、Claude Code の API 接続（4rtofl/Gasho.Epic#715）だけが持つ、名前とモデル。
 */
@Serializable
data class AgentAccount(
    val id: String,
    val status: AgentStatus,
    val email: String? = null,
    val plan: String? = null,
    val default: Boolean,
    val api: Api? = null,
) {
    /** API 接続の、見せてよいところ。URL と API キーは working server から出ない。 */
    @Serializable
    data class Api(val name: String, val model: String)
}

/**
 * 進行中の新しいアカウントのログイン（`AccountLogin`）。`userCode` は Codex の device code、`needsCode` は Claude と Antigravity が
 * コードを待つこと。
 */
@Serializable
data class AccountLogin(
    val loginId: String,
    val url: String,
    val userCode: String? = null,
    val needsCode: Boolean,
    val startedAt: RoundedLong,
    val error: String? = null,
)

/** あるエージェントのアカウントと、進行中のログイン（1 種類に 1 つ）（`AgentAccounts`）。 */
@Serializable
data class AgentAccounts(
    val accounts: List<AgentAccount>,
    val login: AccountLogin? = null,
)

/**
 * working server に保存したアカウントを、エージェントごとに（`MachineAccounts`）。Antigravity のものは、それを扱う gasho-daemon
 * （`canManageAntigravityAccounts`）だけが送る（4rtofl/Gasho.Epic#777）。
 */
@Serializable
data class MachineAccounts(
    val claude: AgentAccounts? = null,
    val codex: AgentAccounts? = null,
    val antigravity: AgentAccounts? = null,
) {
    operator fun get(kind: AgentKind): AgentAccounts? = when (kind) {
        AgentKind.Claude -> claude
        AgentKind.Codex -> codex
        AgentKind.Antigravity -> antigravity
        else -> null
    }
}

/** Claude Code の /model の一覧にあるモデル（`ModelOption`）。 */
@Serializable
data class ModelOption(
    val id: SessionModel,
    val name: String,
)

@Serializable
data class MachineInfo(
    val id: String,
    val name: String,
    val connected: Boolean,
    val lastSeen: RoundedLong,
    val daemonVersion: String? = null,
    val pluginApi: String? = null,
    val sessions: List<SessionInfo>,
    /**
     * Gasho サーバーが受けた [sessions] の一覧の数。`machine.sessions` のたびに 1 増える。古い Gasho サーバーは、
     * `machine.sessions` を送らず、これも無い。
     */
    val sessionsSeq: RoundedLong? = null,
    val canLaunch: Boolean? = null,
    val folders: List<String>? = null,
    val folderRepos: List<FolderRepo>? = null,
    val models: List<ModelOption>? = null,
    val modelsAt: RoundedLong? = null,
    val claudeSubscriptionType: String? = null,
    val features: List<InputFeature>? = null,
    val canResume: Boolean? = null,
    val canEnd: Boolean? = null,
    /** `session.pin` を受け付けるか。 */
    val canPinSessions: Boolean? = null,
    val canRemoveWorktree: Boolean? = null,
    val canListSkills: Boolean? = null,
    val canReadUsage: Boolean? = null,
    val canReadAccountUsage: Boolean? = null,
    /** Antigravity のアカウントの使用量も `usage.get` で読むか（4rtofl/Gasho.Epic#1053）。古い gasho-daemon には無い。 */
    val canReadAntigravityUsage: Boolean? = null,
    /** `MachineAgents`。キーは [AgentKind] の値。入っていないエージェントは無い。 */
    val agents: Map<String, AgentInfo>? = null,
    val canManageAccounts: Boolean? = null,
    val accounts: MachineAccounts? = null,
    val canPickAccount: Boolean? = null,
    val canPickCodexAccount: Boolean? = null,
    /** Antigravity の `account.*` に答え、`accounts.antigravity` を送るか（4rtofl/Gasho.Epic#777）。古い gasho-daemon には無い。 */
    val canManageAntigravityAccounts: Boolean? = null,
    /** `session.launch`・`session.fork`・`session.resume` の `account` を Antigravity でも受けるか。 */
    val canPickAntigravityAccount: Boolean? = null,
    /** `account.api.add` に答えるか。 */
    val canAddApiAccount: Boolean? = null,
    val update: DaemonUpdateInfo? = null,
    val repos: List<RegisteredRepo>? = null,
    val worktreeNames: Map<String, String>? = null,
) {
    fun agent(kind: AgentKind): AgentInfo? = agents?.get(kind.value)

    fun accounts(kind: AgentKind): AgentAccounts? = accounts?.get(kind)
}

/** Gasho から gasho-daemon を更新できるか、と更新の進み具合（`DaemonUpdateInfo`）。 */
@Serializable
data class DaemonUpdateInfo(
    val canUpdate: Boolean,
    val reason: String? = null,
    val command: String? = null,
    val installed: List<String>? = null,
    val previous: String? = null,
    val progress: Progress? = null,
    val failed: UpdateFailure? = null,
    val rolledBack: UpdateRollback? = null,
    val trialMs: RoundedLong? = null,
) {
    @Serializable
    data class Progress(val version: String, val step: DaemonUpdateStep, val at: RoundedLong)
}

/** Gasho から Gasho サーバーを更新できるか、と更新の進み具合（`HubUpdateInfo`）。 */
@Serializable
data class HubUpdateInfo(
    val canUpdate: Boolean,
    val reason: String? = null,
    val command: String? = null,
    val installed: List<String>? = null,
    val previous: String? = null,
    val progress: Progress? = null,
    val failed: UpdateFailure? = null,
    val rolledBack: UpdateRollback? = null,
) {
    @Serializable
    data class Progress(val version: String, val step: HubUpdateStep, val at: RoundedLong)
}

/** 切り替える前に失敗した最後の更新（`DaemonUpdateInfo.failed`・`HubUpdateInfo.failed`）。何も変わっていない。 */
@Serializable
data class UpdateFailure(
    val version: String,
    val error: String,
    val at: RoundedLong,
)

/** ひとりでに元の版に戻った最後の更新（`DaemonUpdateInfo.rolledBack`・`HubUpdateInfo.rolledBack`）。 */
@Serializable
data class UpdateRollback(
    val from: String,
    val to: String,
    val error: String? = null,
    val at: RoundedLong,
)

/** Gasho サーバー自身（`ServerInfo`）。 */
@Serializable
data class ServerInfo(
    val version: String,
    val commit: String? = null,
    val pluginApi: String? = null,
    val web: String? = null,
    val update: HubUpdateInfo,
    val defaultAgent: AgentKind? = null,
    val defaultEffort: EffortLevel? = null,
    val defaultModel: SessionModel? = null,
)

/** 公開されている最新の版（`LatestVersions`）。 */
@Serializable
data class LatestVersions(
    val daemon: String? = null,
    val hub: String? = null,
    val hubError: String? = null,
    val checkedAt: RoundedLong? = null,
    val error: String? = null,
    val checking: Boolean? = null,
)
