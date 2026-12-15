// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.AgentInfo
import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentOperation
import gasho.core.protocol.AgentStatus
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionInfo

// Web の `apps/web/src/lib/agents.ts` の写し（Gasho.Web de26cba）。セッションを動かすエージェント（Claude Code・Codex・
// Antigravity）の呼び名と、各エージェントのセッションでできることと、新しいセッションを始めるエージェント。Antigravity は、
// Web より先に 4rtofl/Gasho.Daemon#130 の形で足した（4rtofl/Gasho.Mobile#18）。

/** 画面での呼び名。知らないエージェントは、その値のまま。 */
fun agentName(agent: AgentKind): String = when (agent) {
    AgentKind.Claude -> "Claude Code"
    AgentKind.Codex -> "Codex"
    AgentKind.Antigravity -> "Antigravity"
    else -> agent.value
}

/** 新しいセッションを始められるエージェント（選ぶ欄に並べる順）。Claude Code のほかは、gasho-daemon が起動できると言うときだけ選べる。 */
val LAUNCH_AGENTS: List<AgentKind> = listOf(AgentKind.Claude, AgentKind.Codex, AgentKind.Antigravity)

/** Gasho で確かめた Codex の版（Gasho の docs/research.md）。 */
const val CODEX_CHECKED_VERSION: String = "0.170.0"

/** ログインするために、working server で実行するコマンド（Web の `AGENT_LOGIN_COMMAND`）。 */
fun agentLoginCommand(agent: AgentKind): String = when (agent) {
    AgentKind.Codex -> "codex login"
    AgentKind.Antigravity -> "agy acp --login"
    else -> "claude auth login"
}

/** エージェントの状態の言葉（Web の `AGENT_STATUS_LABEL`）。知らない状態は、Web と同じく何も出さない。 */
fun agentStatusLabel(status: AgentStatus): String = when (status) {
    AgentStatus.Available -> "使えます"
    AgentStatus.LoginRequired -> "ログインしていません"
    AgentStatus.Unknown -> "状態を確かめられませんでした"
    else -> ""
}

/** この Codex が、Gasho で確かめた版より古いか。版が分からなければ、古いとは言わない。 */
fun codexOutdated(codex: AgentInfo): Boolean = codex.version?.let { compareVersions(it, CODEX_CHECKED_VERSION) < 0 } ?: false

/** セッションのエージェント。名乗らないセッションは Claude Code。 */
fun sessionAgent(s: SessionInfo): AgentKind = s.agent ?: AgentKind.Claude

/** 会話や確認で、エージェントを呼ぶ名前（Web の `AGENT_SPEAKER`）。 */
fun agentSpeaker(agent: AgentKind): String = when (agent) {
    AgentKind.Codex -> "Codex"
    AgentKind.Antigravity -> "Antigravity"
    else -> "Claude"
}

/** セッションがこれをできるか。エージェントのできることを知らせない gasho-daemon は、Claude Code だけを動かす。 */
fun canDo(m: MachineInfo, s: SessionInfo, operation: AgentOperation): Boolean {
    val agent = sessionAgent(s)
    val operations = m.agent(agent)?.operations
    return operations?.contains(operation) ?: (agent == AgentKind.Claude)
}

/**
 * この working server で [agent] を選べる（入っていて、gasho-daemon が起動できる）。Claude Code はいつも選べる。gasho-daemon は、入って
 * いないエージェントと、知らないエージェント（古い gasho-daemon にとっての Antigravity）を知らせないので、それは選べない。
 */
fun agentOffered(m: MachineInfo, agent: AgentKind): Boolean = agent == AgentKind.Claude || m.agent(agent)?.canLaunch == true

/** 選べるエージェントを使えない理由と直し方。使えるなら null。Claude Code は、ここでは止めない。 */
fun agentProblem(m: MachineInfo, agent: AgentKind): String? {
    if (agent == AgentKind.Claude) return null
    return when (m.agent(agent)?.status) {
        AgentStatus.Available -> null
        AgentStatus.LoginRequired -> "${m.name} で ${agentLoginCommand(agent)} を実行すると使えます。"
        else -> "${m.name} の ${agentName(agent)} の状態を確かめられません。"
    }
}

fun agentUsable(m: MachineInfo, agent: AgentKind): Boolean = agentOffered(m, agent) && agentProblem(m, agent) == null

/** この working server で選べるエージェント（[LAUNCH_AGENTS] の順）。 */
fun offeredAgents(m: MachineInfo): List<AgentKind> = LAUNCH_AGENTS.filter { agentOffered(m, it) }

/** この working server で、エージェントを選ぶ欄やメニューを出すか（Claude Code のほかに選べるものがある）。 */
fun choosesAgent(m: MachineInfo): Boolean = LAUNCH_AGENTS.any { it != AgentKind.Claude && agentOffered(m, it) }

/** working server で新しいセッションを始めるエージェント: 既定のもの。それを使えなければ Claude Code。 */
fun launchAgentFor(m: MachineInfo, defaultAgent: AgentKind?): AgentKind =
    if (defaultAgent != null && defaultAgent in LAUNCH_AGENTS && agentUsable(m, defaultAgent)) defaultAgent else AgentKind.Claude

/** どこかで Claude Code のほかのエージェントを使えるようになったら、セッションにエージェントの印を出す。 */
fun showsAgents(machines: List<MachineInfo>): Boolean =
    machines.any { m -> LAUNCH_AGENTS.any { it != AgentKind.Claude && agentUsable(m, it) } }

/** Antigravity を知る最初の gasho-daemon（4rtofl/Gasho.Daemon#130 が入った版）。 */
const val ANTIGRAVITY_DAEMON_VERSION: String = "1.23.2"

/**
 * Antigravity を知る gasho-daemon なのに、Antigravity を知らせない（agy が見つからない）。古い gasho-daemon と、版の分からない
 * gasho-daemon では、入っていないのか知らないのか分からないので、言わない。
 */
fun antigravityMissing(m: MachineInfo): Boolean =
    m.agent(AgentKind.Antigravity) == null && m.daemonVersion?.let { compareVersions(it, ANTIGRAVITY_DAEMON_VERSION) >= 0 } == true
