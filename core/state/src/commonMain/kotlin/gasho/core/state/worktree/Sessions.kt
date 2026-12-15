// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.FolderRepo
import gasho.core.protocol.GashoNotification
import gasho.core.protocol.GitHubRepo
import gasho.core.protocol.Hibernation
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.RegisteredRepo
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionStatus
import gasho.core.state.NAME_ORDER
import gasho.core.state.SessionKey
import kotlin.jvm.JvmInline

// Web の `apps/web/src/lib/sessions.ts` の写し（Gasho.Web 26464e6。`workRemovalStops`・`tabAfterRemoval`・`daemonAtLeast`・
// `unreadOfSession` は de26cba）。ドロワーの worktree の一覧と、その行の点と、セッションの画面に使うもの。
// Gasho が出すのは、Gasho から始めたセッションだけ。working server で動くほかのセッションは、その worktree のタブの上に
// 並べるだけにする（そこで終わらせ、Gasho から開き直す）。
// Web が並べ替えに使う `localeCompare` は、`core/state` の [NAME_ORDER] にする。

/** Gasho が出すセッション（Gasho から始めたもの、`managed`）。 */
fun shownSessions(m: MachineInfo): List<SessionInfo> = m.sessions.filter { it.managed == true }

/** 点が出すもの: セッションの状態か、セッションの無い worktree の [None]（Web の `DotStatus`、`SessionStatus | "none"`）。 */
@JvmInline
value class DotStatus(val value: String) {
    override fun toString(): String = value

    companion object {
        val Busy = DotStatus(SessionStatus.Busy.value)
        val Waiting = DotStatus(SessionStatus.Waiting.value)
        val Idle = DotStatus(SessionStatus.Idle.value)
        val Unknown = DotStatus(SessionStatus.Unknown.value)
        val None = DotStatus("none")

        fun of(status: SessionStatus): DotStatus = DotStatus(status.value)
    }
}

/** セッションの点の状態。休止から戻っている途中のセッションは、作業中にする。 */
fun sessionDotStatus(s: SessionInfo): DotStatus =
    if (s.hibernation == Hibernation.Resuming) DotStatus.Busy else DotStatus.of(shownStatus(s))

/** 点。[unread] が true なら、点の代わりにベルを出す（そのセッション、または worktree のセッションのどれかに、読んでいない通知がある）。 */
data class Dot(val status: DotStatus, val unread: Boolean)

/** 読んでいない通知があるセッション。[sessionDot]・[worktreeDot] に渡す。 */
fun unreadSessions(notifications: List<GashoNotification>): Set<SessionKey> =
    notifications.filter { !it.read }.mapTo(HashSet()) { SessionKey(it.machine, it.sessionId) }

/** セッションの通知が届いた id: 今の id と、/clear の前に持っていた id。 */
private fun idsOf(s: SessionInfo): List<String> = listOf(s.sessionId) + s.previousSessionIds.orEmpty()

private fun hasUnread(machine: String, s: SessionInfo, unread: Set<SessionKey>): Boolean =
    idsOf(s).any { SessionKey(machine, it) in unread }

/**
 * セッションに出す状態。Claude の番は終わった（idle）が、始めた作業が裏で動いているあいだは、作業中にする（その作業が
 * 終わると、Claude はたいてい続ける）。`status` は idle のままで、入力をすぐ送るかはそちらで決める。休止したセッションは
 * 何も動かしていない（情報には裏の作業が残っていることがある）ので、idle にする。
 */
fun shownStatus(s: SessionInfo): SessionStatus =
    if (s.status == SessionStatus.Idle && s.hibernation != Hibernation.Hibernated && s.background.orEmpty().isNotEmpty()) SessionStatus.Busy else s.status

/**
 * セッションを削除すると止まるもの（Web の `workRemovalStops`）: Claude が作業中（裏の作業だけでも）か答えを待っているなら、その作業。
 * [pending] は、送るのを待っている入力の数（削除すると捨てる）。どちらかがあれば、削除の前に確かめる。
 */
data class RemovalStops(val working: Boolean, val pending: Int)

fun workRemovalStops(s: SessionInfo): RemovalStops =
    RemovalStops(working = shownStatus(s) == SessionStatus.Busy || s.status == SessionStatus.Waiting, pending = s.pendingInputs ?: 0)

/** セッションの点。working server がオフラインのあいだもベルは出す（読んでいないものは、読んでいないまま）。 */
fun sessionDot(m: MachineInfo, s: SessionInfo, unread: Set<SessionKey>): Dot =
    Dot(if (m.connected) sessionDotStatus(s) else DotStatus.Unknown, hasUnread(m.id, s, unread))

/** ドロワーの worktree の行の点: いちばん急ぐセッションの状態。セッションのどれかに読んでいない通知があればベル。 */
fun worktreeDot(w: WorktreeSessions, unread: Set<SessionKey>): Dot {
    val unreadOne = w.sessions.any { hasUnread(w.machine.id, it, unread) }
    if (!w.machine.connected) return Dot(DotStatus.Unknown, unreadOne)
    if (w.sessions.isEmpty()) return Dot(DotStatus.None, false)
    return Dot(DotStatus.of(worktreeStatus(w)), unreadOne)
}

/** 始めた順（同じなら id の順）。worktree のタブの順。 */
private val BY_START: Comparator<SessionInfo> = compareBy<SessionInfo> { it.startedAt ?: 0L }.thenBy(NAME_ORDER) { it.sessionId }

/** セッションを最後に使った時刻: 最後の動き、会話がまだ無ければ始めた時刻。 */
fun lastUsed(s: SessionInfo): Long = s.lastActivityAt ?: s.startedAt ?: 0L

/** working server の worktree と、そこで Gasho が出すセッション。ドロワーの 1 行と、セッションの上のタブになる。 */
data class WorktreeSessions(
    /** すべての working server の中で 1 つ（[worktreeKey]）。 */
    val id: String,
    val machine: MachineInfo,
    /** ブランチ。ブランチを checkout していないか、リポジトリの外のフォルダーなら、フォルダーの名前。 */
    val label: String,
    /** 付けた名前（`MachineInfo.worktreeNames`）。あれば [label] の代わりに出す（[worktreeTitle]）。 */
    val name: String? = null,
    /** リポジトリの名前: GitHub のリポジトリの名前か、フォルダーの名前。リポジトリの外なら null。 */
    val repo: String? = null,
    /** 一番上のフォルダー。「＋」でセッションを始める所で、過去の会話を並べる所。 */
    val path: String,
    /** git の worktree か。そうなら、セッションは [path] の中のフォルダーでも動く。 */
    val subfolders: Boolean,
    /** working server に登録したリポジトリの worktree か。そうなら、git が一覧に出しているあいだ、ドロワーに残る。 */
    val registered: Boolean,
    /** checkout したブランチ。 */
    val branch: String? = null,
    /** リポジトリのフォルダー（`SessionWorktree.repo`）。ドロワーの絞り込みにも使う。 */
    val repoFolder: String? = null,
    val github: GitHubRepo? = null,
    /** 始めた順（タブの順）。登録したリポジトリの worktree と、覚えた worktree では空のことがある。 */
    val sessions: List<SessionInfo>,
    /** この worktree で、Gasho の外（Orca・ターミナル）の Claude Code が開いているセッション（プロセスがあるもの）。始めた順。これだけでは行を作らない。 */
    val outside: List<SessionInfo>,
)

/** セッションが無くなっても、この端末がドロワーに残す worktree（外すまで残す。`RememberedWorktrees.kt`）。 */
data class RememberedWorktree(
    val machine: String,
    val path: String,
    val label: String,
    val repo: String? = null,
    val subfolders: Boolean,
    val branch: String? = null,
    /** リポジトリのフォルダーを覚える前に覚えたものには無い。 */
    val repoFolder: String? = null,
    val github: GitHubRepo? = null,
)

/** セッションがある worktree。リポジトリの外のフォルダーと、worktree を知らせない古い gasho-daemon のセッションは、そのフォルダーの worktree。 */
fun worktreeId(machine: String, s: SessionInfo): String = worktreeKey(machine, s.worktree?.path ?: s.cwd)

/** working server とフォルダーで決まる worktree の key（Web と同じく `\u001f` でつなぐ）。保存する並び・畳んだ親・絞り込みにも、この形で入る。 */
fun worktreeKey(machine: String, path: String): String = "$machine\u001f$path"

/** リポジトリの名前: GitHub のリポジトリの名前か、フォルダーの名前（bare のリポジトリは `.git` を除く）。 */
private fun repoName(folder: String, github: GitHubRepo?): String = github?.name ?: basename(folder).removeSuffix(".git")

/** 登録したリポジトリの名前。 */
fun registeredRepoName(r: RegisteredRepo): String = repoName(r.path, r.github)

/** 登録できるリポジトリの名前: フォルダーの名前。 */
fun folderRepoName(r: FolderRepo): String = repoName(r.path, null)

/** 組み立てている途中の worktree（Web は `WorktreeSessions` の object をそのまま書き換える）。 */
private class Building(
    val id: String,
    val machine: MachineInfo,
    var label: String,
    val path: String,
    val subfolders: Boolean,
    var registered: Boolean,
    repo: String?,
    branch: String?,
    repoFolder: String?,
    val github: GitHubRepo?,
) {
    // 空の文字列は無いものにする（Web の `known()`）。
    val repo: String? = repo.truthy()
    var branch: String? = branch.truthy()
    val repoFolder: String? = repoFolder.truthy()
    val sessions = mutableListOf<SessionInfo>()
    val outside = mutableListOf<SessionInfo>()

    fun build(): WorktreeSessions = WorktreeSessions(
        id = id,
        machine = machine,
        label = label,
        name = machine.worktreeNames?.get(path).truthy(),
        repo = repo,
        path = path,
        subfolders = subfolders,
        registered = registered,
        branch = branch,
        repoFolder = repoFolder,
        github = github,
        sessions = sessions.toList(),
        outside = outside.sortedWith(BY_START),
    )
}

/**
 * すべての working server の、Gasho が出すセッションの worktree（ドロワーの一覧）。最後に使ったものが先。
 * そのあとに、各 working server に登録したリポジトリのほかの worktree を git の一覧の順に、そのあとに、今セッションの無い
 * [remembered] を渡した順に並べる。登録したリポジトリの中の覚えた worktree は出さない（まだあるかは、リポジトリの一覧で分かる）。
 */
fun worktreesByLastUse(machines: List<MachineInfo>, remembered: List<RememberedWorktree> = emptyList()): List<WorktreeSessions> {
    val byId = LinkedHashMap<String, Building>()
    for (machine in machines) {
        for (s in shownSessions(machine)) {
            val id = worktreeId(machine.id, s)
            val found = byId[id]
            if (found != null) {
                found.sessions += s
                continue
            }
            val w = s.worktree
            val path = w?.path ?: s.cwd
            val repo = if (w != null) repoName(w.repo, s.github) else s.github?.name
            byId[id] = Building(
                id, machine, label = w?.branch ?: basename(path), path, subfolders = w != null, registered = false,
                repo = repo, branch = w?.branch, repoFolder = w?.repo, github = s.github,
            ).also { it.sessions += s }
        }
    }
    val worktrees = byId.values.toMutableList()
    for (w in worktrees) w.sessions.sortWith(BY_START)
    worktrees.sortWith(compareByDescending<Building> { worktreeLastUsed(it.sessions) ?: 0L }.thenBy(NAME_ORDER) { it.id })
    for (machine in machines) {
        for (r in machine.repos.orEmpty()) {
            for (t in r.worktrees) {
                val id = worktreeKey(machine.id, t.path)
                val label = t.branch ?: basename(t.path)
                val found = byId[id]
                if (found != null) {
                    // git の一覧は、セッションの worktree より頻繁に読み直される。
                    found.label = label
                    found.registered = true
                    found.branch = t.branch.truthy()
                    continue
                }
                val w = Building(
                    id, machine, label, t.path, subfolders = true, registered = true,
                    repo = repoName(r.path, r.github), branch = t.branch, repoFolder = r.path, github = r.github,
                )
                byId[id] = w
                worktrees += w
            }
        }
    }
    for (r in remembered) {
        val machine = machines.firstOrNull { it.id == r.machine } ?: continue
        val id = worktreeKey(r.machine, r.path)
        if (id in byId || machine.repos?.any { it.path == r.repoFolder } == true) continue
        val w = Building(id, machine, r.label, r.path, r.subfolders, registered = false, r.repo, r.branch, r.repoFolder, r.github)
        byId[id] = w
        worktrees += w
    }
    for (machine in machines) {
        for (s in machine.sessions) {
            if (s.managed != true && (s.pid ?: 0) != 0) byId[worktreeId(machine.id, s)]?.outside?.add(s)
        }
    }
    return worktrees.map { it.build() }
}

/** worktree の見出し: 付けた名前か、ブランチ（かフォルダーの名前）。 */
fun worktreeTitle(w: WorktreeSessions): String = w.name ?: w.label

/** 付けた名前が何の代わりか: ブランチか、フォルダー。 */
fun worktreeOrigin(w: WorktreeSessions): String = w.branch?.let { "ブランチ $it" } ?: "フォルダー ${w.label}"

/**
 * ドロワーでの worktree の状態: いちばん急ぐセッションの状態（確認待ち、作業中、待機中の順）。working server がオフラインの
 * あいだと、セッションが無いときは unknown（セッションが無い点は [worktreeDot] が [DotStatus.None] にする）。
 */
fun worktreeStatus(machine: MachineInfo, sessions: List<SessionInfo>): SessionStatus {
    if (!machine.connected) return SessionStatus.Unknown
    return listOf(SessionStatus.Waiting, SessionStatus.Busy, SessionStatus.Idle).firstOrNull { st -> sessions.any { shownStatus(it) == st } }
        ?: SessionStatus.Unknown
}

fun worktreeStatus(w: WorktreeSessions): SessionStatus = worktreeStatus(w.machine, w.sessions)

/** worktree を最後に使った時刻: セッションを最後に使った時刻のうち、いちばん新しいもの。セッションが無ければ null。 */
fun worktreeLastUsed(sessions: List<SessionInfo>): Long? = sessions.maxOfOrNull(::lastUsed)

fun worktreeLastUsed(w: WorktreeSessions): Long? = worktreeLastUsed(w.sessions)

/** セッションが無くなったあとも、ドロワーが worktree について覚えておくもの。付けた名前は Gasho サーバーが持つので覚えない。 */
fun rememberedOf(w: WorktreeSessions): RememberedWorktree = RememberedWorktree(
    machine = w.machine.id,
    path = w.path,
    label = w.label,
    repo = w.repo,
    subfolders = w.subfolders,
    branch = w.branch,
    repoFolder = w.repoFolder,
    github = w.github,
)

/** ドロワーを絞り込めるリポジトリ: 1 つの working server の、worktree が属すリポジトリ。 */
data class RepoChoice(
    /** working server とリポジトリのフォルダーの [worktreeKey]。worktree の key は [repoKeyOf]。 */
    val key: String,
    val name: String,
    val machine: MachineInfo,
)

fun repoKeyOf(w: WorktreeSessions): String? = w.repoFolder?.let { worktreeKey(w.machine.id, it) }

/** これらの worktree のリポジトリ。名前の順（同じなら working server の名前の順）。 */
fun repoChoices(worktrees: List<WorktreeSessions>): List<RepoChoice> {
    val byKey = LinkedHashMap<String, RepoChoice>()
    for (w in worktrees) {
        val key = repoKeyOf(w) ?: continue
        if (key !in byKey) byKey[key] = RepoChoice(key, w.repo ?: basename(w.repoFolder ?: ""), w.machine)
    }
    return byKey.values.sortedWith(compareBy(NAME_ORDER) { it: RepoChoice -> it.name }.thenBy(NAME_ORDER) { it.machine.name })
}

/** [picked]（[repoChoices] から選んだもの）のリポジトリの worktree を、渡した順のまま。何も選んでいなければ全部。 */
fun narrowWorktrees(worktrees: List<WorktreeSessions>, picked: List<RepoChoice>): List<WorktreeSessions> {
    if (picked.isEmpty()) return worktrees.toList()
    val keys = picked.mapTo(HashSet()) { it.key }
    return worktrees.filter { w -> repoKeyOf(w)?.let { it in keys } == true }
}

/**
 * [sessionId] を開いていた画面が移る先のセッション: /clear のあと、Claude Code は同じプロセスで新しい id になる
 * （`SessionInfo.previousSessionIds`）。working server が [sessionId] を一覧に出しているあいだと、それを持っていたセッションが
 * 無いときは null。
 */
fun movedSession(m: MachineInfo?, sessionId: String): SessionInfo? {
    if (m == null || m.sessions.any { it.sessionId == sessionId }) return null
    return m.sessions.firstOrNull { it.previousSessionIds?.contains(sessionId) == true }
}

/** タブを削除したあとに開くタブ: 次のタブ、無ければ前のタブ。ほかに無ければ null。 */
fun tabAfterRemoval(w: WorktreeSessions, sessionId: String): SessionInfo? {
    val i = w.sessions.indexOfFirst { it.sessionId == sessionId }
    if (i < 0) return null
    return w.sessions.getOrNull(i + 1) ?: w.sessions.getOrNull(i - 1)
}

/** working server の gasho-daemon が `major.minor` 以上か（古いものには、あとで足した操作が無い）。 */
fun daemonAtLeast(m: MachineInfo, major: Int, minor: Int): Boolean {
    val parts = (m.daemonVersion ?: "").split('.').map { jsParseInt(it)?.toInt() ?: 0 }
    val a = parts.getOrElse(0) { 0 }
    val b = parts.getOrElse(1) { 0 }
    return a > major || (a == major && b >= minor)
}

/**
 * セッションのタブとメニューの操作（削除・名前・fork）を使えない理由（Web の `components/session-menu.tsx` の
 * `sessionActionsUnavailable`）。使えるなら null。
 */
fun sessionActionsUnavailable(m: MachineInfo): String? {
    if (!m.connected) return "${m.name} はオフラインです。"
    if (!daemonAtLeast(m, 0, 9)) return "${m.name} の gasho-daemon を 0.9.0 以上に更新すると使えます。"
    return null
}

/**
 * 休止から戻っているセッションか、戻れなかったセッションについて、入力欄の上に出す文（Web の `hibernationNote`、
 * Gasho.Web de26cba）。動いているあいだと、休止しているあいだは null（入力すると戻るので、待機中と同じに見せる）。
 */
fun hibernationNote(s: SessionInfo): String? {
    val pending = s.pendingInputs ?: 0
    if (s.hibernation == Hibernation.Resuming) return "Claude Code を再開しています。" + if (pending > 0) "送信待ち $pending 件は、再開してから送ります。" else ""
    if (s.hibernation != Hibernation.Hibernated || s.resumeError.isNullOrEmpty()) return null
    return "再開できませんでした：${s.resumeError}" + if (pending > 0) " 送信待ち $pending 件は預かっています。" else ""
}

/** [sessionId] を開いている画面のセッションの、読んでいない通知。/clear の前の id に届いたものも入れる。 */
fun unreadOfSession(notifications: List<GashoNotification>, machines: List<MachineInfo>, machine: String, sessionId: String): List<GashoNotification> {
    val s = machines.firstOrNull { it.id == machine }?.sessions?.firstOrNull { it.sessionId == sessionId }
    val ids = s?.let(::idsOf) ?: listOf(sessionId)
    return notifications.filter { !it.read && it.machine == machine && it.sessionId in ids }
}

/**
 * 各 worktree で最後に開いたセッションを覚える（[worktree] は [worktreeId]）。Web はページを開いているあいだだけ覚えるので、
 * アプリもプロセスのあいだだけ持ち、保存しない。Web はセッションの画面が、Gasho が出すセッションを開いたときに呼ぶ。
 */
fun rememberOpened(lastOpened: Map<String, String>, worktree: String, sessionId: String): Map<String, String> =
    lastOpened + (worktree to sessionId)

/** ドロワーで worktree を押したときに開くセッション: 最後に開いたもの（[lastOpened]、[rememberOpened]）、無ければ最後に使ったもの。 */
fun sessionToOpen(w: WorktreeSessions, lastOpened: Map<String, String>): SessionInfo? {
    val id = lastOpened[w.id]
    return w.sessions.firstOrNull { it.sessionId == id } ?: w.sessions.sortedByDescending(::lastUsed).firstOrNull()
}

/** 通知を出すか。ほかの所で始めたと分かっているセッションの通知は出さない。 */
fun notificationShown(n: GashoNotification, machines: List<MachineInfo>): Boolean {
    val s = machines.firstOrNull { it.id == n.machine }?.sessions?.firstOrNull { it.sessionId == n.sessionId }
    return s == null || s.managed == true
}
