package gasho.core.state.worktree

import gasho.core.protocol.AgentInfo
import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentOperation
import gasho.core.protocol.AgentStatus
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionInfo

// Web の `apps/web/src/lib/agents.ts` の写し（Gasho.Web de26cba）。セッションを動かすエージェント（Claude Code・Codex）の
// 呼び名と、各エージェントのセッションでできることと、新しいセッションを始めるエージェント。

/** 画面での呼び名。知らないエージェントは、その値のまま。 */
fun agentName(agent: AgentKind): String = when (agent) {
    AgentKind.Claude -> "Claude Code"
    AgentKind.Codex -> "Codex"
    else -> agent.value
}

/** Gasho で確かめた Codex の版（Gasho の docs/research.md）。 */
const val CODEX_CHECKED_VERSION: String = "0.170.0"

/** ログインするために、working server で実行するコマンド（Web の `AGENT_LOGIN_COMMAND`）。 */
fun agentLoginCommand(agent: AgentKind): String = if (agent == AgentKind.Codex) "codex login" else "claude auth login"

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
fun agentSpeaker(agent: AgentKind): String = if (agent == AgentKind.Codex) "Codex" else "Claude"

/** セッションがこれをできるか。エージェントのできることを知らせない gasho-daemon は、Claude Code だけを動かす。 */
fun canDo(m: MachineInfo, s: SessionInfo, operation: AgentOperation): Boolean {
    val agent = sessionAgent(s)
    val operations = m.agent(agent)?.operations
    return operations?.contains(operation) ?: (agent == AgentKind.Claude)
}

/** この working server で Codex を選べる（入っていて、gasho-daemon が起動できる）。 */
fun codexOffered(m: MachineInfo): Boolean = m.agent(AgentKind.Codex)?.canLaunch == true

/** Codex を選べる working server で、Codex を使えない理由。使えるなら null。 */
fun codexProblem(m: MachineInfo): String? = when (m.agent(AgentKind.Codex)?.status) {
    AgentStatus.Available -> null
    AgentStatus.LoginRequired -> "${m.name} で codex login を実行すると使えます。"
    else -> "${m.name} の Codex の状態を確かめられません。"
}

fun codexUsable(m: MachineInfo): Boolean = codexOffered(m) && codexProblem(m) == null

/** working server で新しいセッションを始めるエージェント: 既定のもの。それを使えなければ Claude Code。 */
fun launchAgentFor(m: MachineInfo, defaultAgent: AgentKind?): AgentKind =
    if (defaultAgent == AgentKind.Codex && codexUsable(m)) AgentKind.Codex else AgentKind.Claude

/** どこかで Codex を使えるようになったら、セッションにエージェントの印を出す。 */
fun showsAgents(machines: List<MachineInfo>): Boolean = machines.any(::codexUsable)
