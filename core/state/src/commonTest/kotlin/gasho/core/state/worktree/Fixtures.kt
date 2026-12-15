// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.AgentInfo
import gasho.core.protocol.AgentKind
import gasho.core.protocol.BackgroundTask
import gasho.core.protocol.DaemonUpdateInfo
import gasho.core.protocol.GashoNotification
import gasho.core.protocol.GitHubRepo
import gasho.core.protocol.Hibernation
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.NotificationKind
import gasho.core.protocol.RcMode
import gasho.core.protocol.RegisteredRepo
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionParent
import gasho.core.protocol.SessionStatus
import gasho.core.protocol.SessionWorktree

// Web の `apps/web/test/sessions.test.ts`・`test/hub.ts` の `session`・`machine` と同じ既定値の見本。

/** Web の `session()`: フォルダーは `/repo`、待機中、Gasho から始めたもの。 */
internal fun session(
    sessionId: String,
    cwd: String = "/repo",
    status: SessionStatus = SessionStatus.Idle,
    managed: Boolean? = true,
    worktree: SessionWorktree? = null,
    startedAt: Long? = null,
    lastActivityAt: Long? = null,
    github: GitHubRepo? = null,
    pid: Int? = null,
    kind: String? = null,
    name: String? = null,
    title: String? = null,
    previousSessionIds: List<String>? = null,
    background: List<BackgroundTask>? = null,
    hibernation: Hibernation? = null,
    launchedBy: SessionParent? = null,
    pendingInputs: Int? = null,
    agent: AgentKind? = null,
): SessionInfo = SessionInfo(
    sessionId = sessionId,
    cwd = cwd,
    status = status,
    rcMode = RcMode.Server,
    prLinks = emptyList(),
    managed = managed,
    worktree = worktree,
    startedAt = startedAt,
    lastActivityAt = lastActivityAt,
    github = github,
    pid = pid,
    kind = kind,
    name = name,
    title = title,
    previousSessionIds = previousSessionIds,
    background = background,
    hibernation = hibernation,
    launchedBy = launchedBy,
    pendingInputs = pendingInputs,
    agent = agent,
)

/** Web の `machine()`: つながっている working server。 */
internal fun machine(
    id: String,
    sessions: List<SessionInfo> = emptyList(),
    name: String = id,
    connected: Boolean = true,
    repos: List<RegisteredRepo>? = null,
    worktreeNames: Map<String, String>? = null,
    canRemoveWorktree: Boolean? = null,
    daemonVersion: String? = null,
    update: DaemonUpdateInfo? = null,
    agents: Map<String, AgentInfo>? = null,
): MachineInfo = MachineInfo(
    id = id,
    name = name,
    connected = connected,
    lastSeen = 0,
    sessions = sessions,
    repos = repos,
    worktreeNames = worktreeNames,
    canRemoveWorktree = canRemoveWorktree,
    daemonVersion = daemonVersion,
    update = update,
    agents = agents,
)

internal fun worktree(path: String, repo: String, branch: String? = null) = SessionWorktree(path = path, repo = repo, branch = branch)

internal fun note(machine: String, sessionId: String, read: Boolean, id: String = "$machine-$sessionId-$read"): GashoNotification =
    GashoNotification(id = id, machine = machine, sessionId = sessionId, at = 0, kind = NotificationKind.Done, title = "", read = read)

internal fun remembered(
    machine: String,
    path: String,
    label: String,
    subfolders: Boolean,
    repo: String? = null,
    branch: String? = null,
    repoFolder: String? = null,
    github: GitHubRepo? = null,
) = RememberedWorktree(machine = machine, path = path, label = label, repo = repo, subfolders = subfolders, branch = branch, repoFolder = repoFolder, github = github)
