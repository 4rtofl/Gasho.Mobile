// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.graph

import gasho.core.protocol.GitBranch
import gasho.core.protocol.GitCommit
import gasho.core.protocol.GitGraph
import gasho.core.protocol.GitHubRepo
import gasho.core.protocol.GitRef
import gasho.core.protocol.GitRefKind
import gasho.core.state.GraphKey
import gasho.core.state.GraphState
import gasho.core.testing.SampleWorld
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val NOW = 1_795_000_000_000L
private val GITHUB = GitHubRepo(owner = "4rtofl", name = "Gasho", url = "https://github.com/4rtofl/Gasho")

// Web の `test/commit-graph.test.tsx` と `test/graph.test.tsx` の写し（Gasho.Web de26cba）。
class GraphUiStateTest {
    private fun commit(hash: String, parents: List<String>, subject: String, refs: List<GitRef> = emptyList()) =
        GitCommit(hash = hash, parents = parents, subject = subject, author = "dev", at = NOW - 60_000, refs = refs)

    /** 見本の作業中のセッションのグラフを [graph] にして、パネルに出すものを作る。 */
    private fun shown(graph: GitGraph): GraphUiState.Shown {
        val key = GraphKey(SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY)
        val state = SampleWorld.appState(NOW).copy(graphs = mapOf(key to GraphState(graph = graph, at = NOW)))
        val ui = graphUiState(state, SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY, repo = null, branchListOpen = true, now = NOW, zone = TimeZone.UTC)
        return ui as GraphUiState.Shown
    }

    private fun GraphUiState.Shown.titles(subject: String) = commits.single { it.subject == subject }.refs.map { it.title }

    @Test
    fun 同じ_commit_のブランチと_それが追うリモートのブランチは一つの札にし_チェックアウト中を先にする() {
        val ui = shown(
            GitGraph(
                root = "/repo",
                head = "feat/1",
                headHash = "c3",
                truncated = false,
                github = GITHUB,
                branches = listOf(
                    GitBranch(name = "feat/1", remote = false, hash = "c3", upstream = "origin/feat/1"),
                    GitBranch(name = "main", remote = false, hash = "c2", upstream = "origin/main"),
                    GitBranch(name = "origin/feat/1", remote = true, hash = "c3"),
                    GitBranch(name = "origin/main", remote = true, hash = "c1"),
                ),
                commits = listOf(
                    commit(
                        "c3",
                        listOf("c2"),
                        "テストを足す",
                        listOf(GitRef("v1.0", GitRefKind.Tag), GitRef("origin/feat/1", GitRefKind.Remote), GitRef("feat/1", GitRefKind.Local)),
                    ),
                    commit("c2", listOf("c1"), "直す", listOf(GitRef("main", GitRefKind.Local))),
                    commit("c1", emptyList(), "始める", listOf(GitRef("origin/main", GitRefKind.Remote))),
                ),
            ),
        )
        assertEquals(listOf("feat/1（チェックアウト中）。origin/feat/1 と同じコミット", "タグ v1.0"), ui.titles("テストを足す"))
        assertEquals(true, ui.commits[0].refs[0].onRemote)
        // main は origin/main より進んでいる: それぞれの commit に、それぞれの札。
        assertEquals(listOf("main"), ui.titles("直す"))
        assertEquals(listOf("origin/main（リモート）"), ui.titles("始める"))
        // commit は GitHub で開く。
        assertEquals("https://github.com/4rtofl/Gasho/commit/c2", ui.commits[1].url)
    }

    @Test
    fun ブランチを指していない_HEAD_は_その_commit_に印を付け_GitHub_に無いリポジトリの_commit_は開かない() {
        val ui = shown(GitGraph(root = "/repo", headHash = "c1", truncated = false, branches = emptyList(), commits = listOf(commit("c2", listOf("c1"), "あと"), commit("c1", emptyList(), "まえ"))))
        assertEquals(listOf("HEAD（特定のブランチを指していません）"), ui.titles("まえ"))
        assertEquals(emptyList(), ui.titles("あと"))
        assertNull(ui.commits[0].url)
    }

    @Test
    fun 上流を消したブランチは_GitHub_のページが無いので開かない() {
        val ui = shown(
            GitGraph(
                root = "/repo",
                head = "main",
                headHash = "a1",
                truncated = false,
                github = GITHUB,
                branches = listOf(
                    GitBranch(name = "main", remote = false, hash = "a1", upstream = "origin/main"),
                    GitBranch(name = "feat/old", remote = false, hash = "b2", upstream = "origin/feat/old", upstreamGone = true),
                ),
                commits = emptyList(),
            ),
        )
        val old = ui.branches.single { it.name == "feat/old" }
        assertEquals(Upstream.Note("上流は削除済み"), old.upstream)
        assertNull(old.url)
        assertNotNull(ui.branches.single { it.name == "main" }.url)
    }
}
