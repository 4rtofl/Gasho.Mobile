// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionParent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Web の `apps/web/test/worktree-nesting.test.ts` の写し。プラグインの分け方の中の入れ子（`nestCategories`）の分は除いた。 */
class WorktreeNestingTest {
    /** Web のこのテストの `session()`: フォルダーそのものが worktree で、ブランチはフォルダーの名前。 */
    private fun s(sessionId: String, path: String, startedAt: Long? = null, lastActivityAt: Long? = null, from: Pair<String, String>? = null): SessionInfo =
        session(
            sessionId,
            cwd = path,
            worktree = worktree(path, "/r/app", path.substringAfterLast('/')),
            startedAt = startedAt,
            lastActivityAt = lastActivityAt,
            launchedBy = from?.let { SessionParent(it.first, it.second) },
        )

    private fun key(m: String, path: String) = worktreeKey(m, path)

    @Test
    fun worktree_の親は_同じ_working_server_でそのセッションを始めた_worktree_をフォルダーで探す() {
        val list = worktreesByLastUse(
            listOf(
                machine(
                    "mac",
                    listOf(
                        s("main", "/r/app", startedAt = 1),
                        // 親の worktree の中のフォルダーから始めた: それを中に持ついちばん深い worktree。
                        s("a", "/r/app-a", startedAt = 2, from = "main" to "/r/app/web"),
                        // 孫。
                        s("b", "/r/app-b", startedAt = 3, from = "a" to "/r/app-a"),
                        // どこかから始めた最初のセッションで決まる。あとのセッションでは変わらない。
                        s("c1", "/r/app-c", startedAt = 4),
                        s("c2", "/r/app-c", startedAt = 5, from = "a" to "/r/app-a"),
                        s("c3", "/r/app-c", startedAt = 6, from = "main" to "/r/app"),
                        // 親のフォルダーを、一覧のどの worktree も持っていない。
                        s("d", "/r/app-d", startedAt = 7, from = "x" to "/elsewhere"),
                    ),
                ),
                // ほかの working server の同じフォルダーは親にならない。
                machine("ubuntu", listOf(s("e", "/r/app-e", startedAt = 8, from = "main" to "/r/app"))),
            ),
        )
        val folders = launchFolders(list)
        assertEquals("/r/app-a", folders[key("mac", "/r/app-c")])
        val parents = worktreeParents(list, folders)
        assertEquals(
            listOf(
                key("mac", "/r/app-a") to key("mac", "/r/app"),
                key("mac", "/r/app-b") to key("mac", "/r/app-a"),
                key("mac", "/r/app-c") to key("mac", "/r/app-a"),
            ),
            parents.toList().sortedBy { it.first },
        )
    }

    @Test
    fun worktree_は自分の親にならず_輪は切る() {
        val list = worktreesByLastUse(
            listOf(
                machine(
                    "mac",
                    listOf(
                        s("self", "/r/self", from = "x" to "/r/self/sub"),
                        s("p", "/r/p", from = "q" to "/r/q"),
                        s("q", "/r/q", from = "p" to "/r/p"),
                        s("r", "/r/r", from = "q" to "/r/q"),
                    ),
                ),
            ),
        )
        val parents = worktreeParents(list, launchFolders(list))
        assertFalse(key("mac", "/r/self") in parents)
        // p と q はたがいを親にする: 輪はどちらか 1 つで切り、r は q の下のまま。
        assertEquals(1, listOf(key("mac", "/r/p") in parents, key("mac", "/r/q") in parents).count { it })
        assertEquals(key("mac", "/r/q"), parents[key("mac", "/r/r")])
        // r が一覧で先に来ても同じ。
        val first = worktreesByLastUse(
            listOf(machine("mac", listOf(s("r", "/r/r", lastActivityAt = 9, from = "q" to "/r/q"), s("p", "/r/p", from = "q" to "/r/q"), s("q", "/r/q", from = "p" to "/r/p")))),
        )
        assertEquals("/r/r", first[0].path)
        assertEquals(key("mac", "/r/q"), worktreeParents(first, launchFolders(first))[key("mac", "/r/r")])
    }

    @Test
    fun セッションが無くなった_worktree_の親は_端末が覚えたフォルダーで決まる() {
        val list = worktreesByLastUse(listOf(machine("mac", listOf(s("main", "/r/app")))), listOf(remembered("mac", "/r/app-a", "app-a", subfolders = true)))
        val parents = worktreeParents(list, mapOf(key("mac", "/r/app-a") to "/r/app"))
        assertEquals(key("mac", "/r/app"), parents[key("mac", "/r/app-a")])
    }

    @Test
    fun 子は一覧の順で親の下に入り_親が一覧に無いものは一番上に残る() {
        val parents = mapOf("c" to "a", "d" to "c", "b" to "gone", "e" to "a")
        val tree = nestWorktrees(listOf("e", "b", "a", "c", "d"), parents)
        assertEquals(listOf("b", "a"), tree.roots)
        assertEquals(listOf("e", "c"), tree.children["a"])
        assertEquals(listOf("e", "c", "d"), descendants("a", tree.children))
    }

    @Test
    fun 畳んだ親も_開いている_worktree_へ行く途中の子は出す() {
        val children = mapOf("a" to listOf("b", "c"), "c" to listOf("d"))
        assertEquals(emptyList<String>(), shownWhileFolded("a", children, null))
        assertEquals(listOf("b"), shownWhileFolded("a", children, "b"))
        assertEquals(listOf("c"), shownWhileFolded("a", children, "d"))
    }
}
