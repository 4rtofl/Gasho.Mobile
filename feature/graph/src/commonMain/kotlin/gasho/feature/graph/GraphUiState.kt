// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.graph

import gasho.core.protocol.GitBranch
import gasho.core.protocol.GitCommit
import gasho.core.protocol.GitGraph
import gasho.core.protocol.GitRefKind
import gasho.core.state.AppState
import gasho.core.state.GraphKey
import gasho.core.state.NAME_ORDER
import gasho.core.state.format.clockTime
import gasho.core.state.format.githubCommitUrl
import gasho.core.state.format.githubTreeUrl
import gasho.core.state.format.relativeTime
import gasho.core.state.panel.panelMissingText
import gasho.core.state.panel.panelRepo
import gasho.core.state.panel.panelSession
import kotlinx.datetime.TimeZone

// Web の `views/graph.tsx` と `components/commit-graph.tsx` の写し（Gasho.Web de26cba）。セッションが作業するリポジトリの
// ブランチと、すべてのブランチの最近の commit を、セッションのパネルに出す。

/** ブランチの上流との違い（`UpstreamState`）。 */
sealed interface Upstream {
    /** 上流は削除済み・上流なし・同期済み。 */
    data class Note(val text: String) : Upstream

    /** 上流 [upstream] にまだ push していない commit の数と、まだ取り込んでいない commit の数（0 は出さない）。 */
    data class Counts(val upstream: String, val ahead: Int, val behind: Int) : Upstream
}

/** ブランチの一覧の 1 行（`BranchRow`）。 */
data class BranchUi(
    val name: String,
    val remote: Boolean,
    /** チェックアウト中のローカルのブランチ。 */
    val head: Boolean,
    /** ローカルのブランチの上流との違い。リモートのブランチは null。 */
    val upstream: Upstream?,
    /** GitHub のブランチのページ。origin に無ければ null。 */
    val url: String?,
)

/** commit を指すブランチ・タグの札の色（`TONE`）。 */
enum class RefTone { Head, Local, Remote, Tag }

/** commit の行の札（`RefBadge`）。 */
data class RefUi(val label: String, val tone: RefTone, val title: String, val onRemote: Boolean = false)

/** commit の 1 行。 */
data class CommitUi(
    val hash: String,
    val short: String,
    val subject: String,
    val author: String,
    val time: String,
    /** 今チェックアウトしている commit。 */
    val head: Boolean,
    val merge: Boolean,
    val refs: List<RefUi>,
    /** GitHub の commit のページ。 */
    val url: String?,
)

/** ブランチのグラフのパネル（`GraphPanel`）。 */
sealed interface GraphUiState {
    data class Missing(val text: String) : GraphUiState

    data class Shown(
        /** 題の下: リポジトリの場所（読めるまではセッションのフォルダー）。 */
        val subtitle: String,
        val machineName: String,
        val online: Boolean,
        /** タブに出すリポジトリ（2 つ以上のときだけ）と、選んでいるもの。 */
        val tabs: List<String>?,
        val selected: String?,
        val loading: Boolean,
        val error: String?,
        /** 読めたか。 */
        val loaded: Boolean,
        val githubUrl: String?,
        /** 「feat/42-login-error」か「特定のブランチを指していません（detached HEAD）」。 */
        val head: String,
        val changes: String?,
        val loadedAt: String?,
        val branches: List<BranchUi>,
        val branchListOpen: Boolean,
        val commits: List<CommitUi>,
        val layout: GraphLayout,
        val truncated: Boolean,
    ) : GraphUiState
}

/** セッションのフォルダーの中のリポジトリ [repo]（null なら最初のもの）のグラフのパネルに出すもの。 */
fun graphUiState(state: AppState, machine: String, sessionId: String, repo: String?, branchListOpen: Boolean, now: Long, zone: TimeZone): GraphUiState {
    val (m, s) = panelSession(state, machine, sessionId) ?: return GraphUiState.Missing(panelMissingText(state, machine))
    // リポジトリを持つフォルダーでは、タブで選んだもの（初めは最初のもの）を出す。
    val (repos, selected) = panelRepo(s, repo)
    val g = state.graphs[GraphKey(machine, sessionId, selected?.path.orEmpty())]
    val graph = g?.graph
    return GraphUiState.Shown(
        subtitle = graph?.root ?: s.cwd,
        machineName = m.name,
        online = m.connected,
        tabs = repos?.takeIf { it.size >= 2 }?.map { it.path },
        selected = selected?.path,
        loading = g?.loading == true,
        error = g?.error,
        loaded = graph != null,
        githubUrl = graph?.github?.url,
        head = graph?.head ?: "特定のブランチを指していません（detached HEAD）",
        changes = graph?.changes?.let(::changesLabel),
        loadedAt = g?.at?.let { "${clockTime(it, zone)} に読み込み" },
        branches = graph?.let(::branchList).orEmpty(),
        branchListOpen = branchListOpen,
        commits = graph?.let { commitList(it, now, zone) }.orEmpty(),
        layout = layoutGraph(graph?.commits.orEmpty()),
        truncated = graph?.truncated == true,
    )
}

private fun changesLabel(c: GitGraph.Changes): String {
    val parts = listOfNotNull(
        "ステージ済み ${c.staged}".takeIf { c.staged > 0 },
        "未ステージ ${c.unstaged}".takeIf { c.unstaged > 0 },
        "未追跡 ${c.untracked}".takeIf { c.untracked > 0 },
    )
    return if (parts.isEmpty()) "未コミットの変更なし" else "未コミットの変更：${parts.joinToString("・")}"
}

/** ブランチの GitHub のページ。origin（GitHub のリポジトリの元のリモート）にあるときだけ。 */
private fun githubBranchUrl(graph: GitGraph, b: GitBranch): String? {
    val github = graph.github ?: return null
    // リモートで消した上流も名前は残る（git の %(upstream:short)）が、ページは無い。
    if (!b.remote && b.upstreamGone == true) return null
    val remoteName = (if (b.remote) b.name else b.upstream) ?: return null
    if (!remoteName.startsWith("origin/")) return null
    return githubTreeUrl(github, remoteName.removePrefix("origin/"))
}

/** ローカルのブランチ（チェックアウト中を先頭に）、そのあと、どのローカルのブランチも追っていないリモートのブランチ。 */
private fun branchList(graph: GitGraph): List<BranchUi> {
    val local = graph.branches.filter { !it.remote }
        .sortedWith(compareByDescending<GitBranch> { it.name == graph.head }.thenBy(NAME_ORDER) { it.name })
    val tracked = local.mapNotNull { it.upstream }.toSet()
    val remoteOnly = graph.branches.filter { it.remote && it.name !in tracked }.sortedWith(compareBy(NAME_ORDER) { it.name })
    return (local + remoteOnly).map { b ->
        BranchUi(
            name = b.name,
            remote = b.remote,
            head = !b.remote && b.name == graph.head,
            upstream = if (b.remote) null else upstreamOf(b),
            url = githubBranchUrl(graph, b),
        )
    }
}

private fun upstreamOf(b: GitBranch): Upstream {
    val ahead = b.ahead ?: 0
    val behind = b.behind ?: 0
    val upstream = b.upstream
    return when {
        b.upstreamGone == true -> Upstream.Note("上流は削除済み")
        upstream == null -> Upstream.Note("上流なし")
        ahead == 0 && behind == 0 -> Upstream.Note("同期済み")
        else -> Upstream.Counts(upstream, ahead, behind)
    }
}

private fun kindOrder(kind: GitRefKind): Int = when (kind) {
    GitRefKind.Local -> 0
    GitRefKind.Remote -> 1
    else -> 2
}

private fun commitList(graph: GitGraph, now: Long, zone: TimeZone): List<CommitUi> {
    val upstreams = graph.branches.filter { !it.remote && it.upstream != null }.associate { it.name to it.upstream!! }
    return graph.commits.map { c ->
        val head = c.hash == graph.headHash
        CommitUi(
            hash = c.hash,
            short = c.hash.take(7),
            subject = c.subject,
            author = c.author,
            time = relativeTime(c.at, now, zone),
            head = head,
            merge = c.parents.size > 1,
            refs = refsOf(c, head, graph.head, upstreams),
            url = graph.github?.let { githubCommitUrl(it, c.hash) },
        )
    }
}

/** commit の札（`Refs`）。同じ commit にあるローカルのブランチと、それが追うリモートのブランチは、雲の印を付けた 1 つの札にする。 */
private fun refsOf(c: GitCommit, head: Boolean, headBranch: String?, upstreams: Map<String, String>): List<RefUi> {
    val here = c.refs.map { "${it.kind}:${it.name}" }.toSet()
    val synced = c.refs.mapNotNull { r -> upstreams[r.name]?.takeIf { r.kind == GitRefKind.Local && "remote:$it" in here } }.toSet()
    val refs = c.refs
        .filter { !(it.kind == GitRefKind.Remote && it.name in synced) }
        .sortedWith(compareByDescending<gasho.core.protocol.GitRef> { it.name == headBranch && it.kind == GitRefKind.Local }.thenBy { kindOrder(it.kind) })
    val badges = refs.map { r ->
        val up = if (r.kind == GitRefKind.Local) upstreams[r.name] else null
        val onRemote = up != null && up in synced
        val title = when (r.kind) {
            GitRefKind.Local -> r.name + (if (r.name == headBranch) "（チェックアウト中）" else "") + (if (onRemote) "。$up と同じコミット" else "")
            GitRefKind.Remote -> "${r.name}（リモート）"
            else -> "タグ ${r.name}"
        }
        val tone = when {
            r.kind == GitRefKind.Local && r.name == headBranch -> RefTone.Head
            r.kind == GitRefKind.Local -> RefTone.Local
            r.kind == GitRefKind.Remote -> RefTone.Remote
            else -> RefTone.Tag
        }
        RefUi(r.name, tone, title, onRemote)
    }
    return if (head && headBranch == null) listOf(RefUi("HEAD", RefTone.Head, "HEAD（特定のブランチを指していません）")) + badges else badges
}
