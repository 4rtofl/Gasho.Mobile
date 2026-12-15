// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.settings

import gasho.core.protocol.AgentKind
import gasho.core.protocol.EffortLevel
import gasho.core.protocol.LatestVersions
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.ServerInfo
import gasho.core.protocol.SessionModel
import gasho.core.state.AppBuild
import gasho.core.state.AppState
import gasho.core.state.composer.MODELS
import gasho.core.state.composer.ModelChoice
import gasho.core.state.worktree.LAUNCH_AGENTS
import gasho.core.state.worktree.choosesAgent
import gasho.core.state.worktree.hubNewerPublished
import gasho.core.state.worktree.hubUpdateTo
import gasho.core.state.worktree.newerPublished
import gasho.core.state.worktree.offeredAgents
import gasho.core.state.worktree.updateTo

// Web の `apps/web/src/views/settings.tsx` の、欄を出すかと中身を決める所と、`lib/versions.ts` の写し（Gasho.Web de26cba）。

/** 設定の画面に出す値。 */
data class SettingsUiState(
    /** 会話の文字の大きさ（この端末の設定）。 */
    val chatTextSize: Int,
    /** 開いている欄のキー（この端末の設定）。 */
    val open: Set<String>,
    /** 既定のエージェント。Claude Code のほかのエージェントを選べる working server が無いあいだは null（欄を出さない）。 */
    val defaultAgent: AgentKind?,
    /** 既定にできるエージェント（どこかの working server で選べるもの）。 */
    val agents: List<AgentKind>,
    /** Gasho サーバーの設定を受け取ったか。受け取るまでは、既定のモデルと Effort の欄を出さない。 */
    val serverKnown: Boolean,
    val defaultModel: SessionModel,
    /** 既定にできるモデル。すべての working server が Pro プランなら、Fable を除く。 */
    val models: List<ModelChoice>,
    /** Pro プランの working server があるか。 */
    val hasPro: Boolean,
    /** 既定の Effort。null なら working server の Claude Code の設定のまま。 */
    val defaultEffort: EffortLevel?,
    val versions: List<VersionRow>,
)

/** [state] と、この端末の設定（[chatTextSize]・[open]）と、動いているアプリ（[build]）から、設定の画面に出す値を作る。 */
fun settingsUiState(state: AppState, chatTextSize: Int, open: Set<String>, build: AppBuild): SettingsUiState {
    val server = state.server
    val machines = state.machines
    // 既定のモデルは、プランが分からないものも含めて、すべての working server に効く。
    val offersFable = machines.isEmpty() || machines.any { it.claudeSubscriptionType != "pro" }
    return SettingsUiState(
        chatTextSize = chatTextSize,
        open = open,
        defaultAgent = server?.defaultAgent?.takeIf { machines.any(::choosesAgent) },
        agents = LAUNCH_AGENTS.filter { agent -> agent == server?.defaultAgent || machines.any { agent in offeredAgents(it) } },
        serverKnown = server != null,
        defaultModel = server?.defaultModel ?: SessionModel.Default,
        models = MODELS.filter { offersFable || it.id != SessionModel.Fable },
        hasPro = machines.any { it.claudeSubscriptionType == "pro" },
        defaultEffort = server?.defaultEffort,
        versions = versionRows(server, machines, state.latest, build),
    )
}

/**
 * 版の欄の 1 行: 何の（[label]）どの版（[value]）か。[details] は版の横に添えること（clone の commit、gasho-daemon のプラグインの API、
 * working server がオフライン）。[newer] は公開されている新しい版と、Gasho から今それに更新できるか（押すと端末の画面の更新の欄を開く）。
 */
data class VersionRow(val key: String, val label: String, val value: String, val details: List<String>, val newer: Newer? = null) {
    data class Newer(val version: String, val updatable: Boolean)
}

private const val UNKNOWN = "不明"

/**
 * 版の欄の行: Gasho サーバー、アプリ、プラグインの API、working server ごとの gasho-daemon。Web の「画面のビルド」の行は、
 * アプリの端末と版にする（アプリは Gasho サーバーが配る画面を使わない）。
 */
fun versionRows(server: ServerInfo?, machines: List<MachineInfo>, latest: LatestVersions?, build: AppBuild): List<VersionRow> {
    val hubNewer = latest?.hub?.takeIf { hubNewerPublished(server, latest) }?.let { VersionRow.Newer(it, hubUpdateTo(server, latest) != null) }
    return listOf(
        VersionRow("hub", "Gasho サーバー（gasho-hub）", server?.version ?: UNKNOWN, listOfNotNull(server?.commit?.takeIf { it.isNotEmpty() }?.let { "commit $it" }), hubNewer),
        VersionRow("app", "アプリ（${build.platform}）", build.version, emptyList()),
        VersionRow("plugin-api", "プラグインの API", server?.pluginApi ?: UNKNOWN, emptyList()),
    ) + machines.map { m ->
        val newer = latest?.daemon?.takeIf { newerPublished(m, latest) }?.let { VersionRow.Newer(it, updateTo(m, latest) != null) }
        VersionRow(
            "daemon:${m.id}",
            "gasho-daemon（${m.name}）",
            m.daemonVersion ?: UNKNOWN,
            listOfNotNull(m.pluginApi?.takeIf { it.isNotEmpty() }?.let { "プラグインの API $it" }, "オフライン".takeIf { !m.connected }),
            newer,
        )
    }
}

/** 貼るための文: 1 行ずつ「名前: 版（添えること）」。 */
fun versionsText(rows: List<VersionRow>): String =
    rows.joinToString("\n") { r -> "${r.label}: ${r.value}${if (r.details.isNotEmpty()) "（${r.details.joinToString("・")}）" else ""}" }
