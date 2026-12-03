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
    val canLaunch: Boolean? = null,
    val folders: List<String>? = null,
    val folderRepos: List<FolderRepo>? = null,
    val models: List<ModelOption>? = null,
    val modelsAt: RoundedLong? = null,
    val claudeSubscriptionType: String? = null,
    val features: List<InputFeature>? = null,
    val canResume: Boolean? = null,
    val canEnd: Boolean? = null,
    val canRemoveWorktree: Boolean? = null,
    val canListSkills: Boolean? = null,
    val canReadUsage: Boolean? = null,
    /** `MachineAgents`。キーは [AgentKind] の値。入っていないエージェントは無い。 */
    val agents: Map<String, AgentInfo>? = null,
    val update: DaemonUpdateInfo? = null,
    val repos: List<RegisteredRepo>? = null,
    val worktreeNames: Map<String, String>? = null,
) {
    fun agent(kind: AgentKind): AgentInfo? = agents?.get(kind.value)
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
