// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.GitHubRepo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/**
 * Web の `apps/web/test/storage.test.ts` の、覚えた worktree（`remembered-worktrees.ts`）の分の写し。Web は localStorage を
 * 偽物にして読み書きを見るが、ここでは読む・計算する・書く関数を順に呼ぶ。保存先が使えないときの分は、保存が画面の側なので除いた。
 * 覚えた親（`gasho.worktreeParents`）は Web にテストが無いので足した。
 */
class RememberedWorktreesTest {
    private fun wt(n: String, machine: String = "mac", branch: String? = null) = remembered(machine, "/src/$n", n, subfolders = false, branch = branch)

    @Test
    fun worktree_は新しいものを先に覚え_覚えているものはその場で書き換え_2_つにせず_100_を超えた古いものは落とす() {
        var list = rememberWorktrees(emptyList(), listOf(wt("a"), wt("b")))
        assertEquals(listOf("a", "b"), list.map { it.label })
        list = rememberWorktrees(list, listOf(wt("c"), wt("b", branch = "feat/x"), wt("c")))
        assertEquals(listOf(wt("c"), wt("a"), wt("b", branch = "feat/x")), list)
        // 新しいものが無ければ、何も書かない（同じ一覧を返す）。
        assertSame(list, rememberWorktrees(list, listOf(wt("a"), wt("b", branch = "feat/x"))))
        // ほかの working server の同じパスは、別の worktree。
        list = rememberWorktrees(list, listOf(wt("a", machine = "ubuntu")))
        list = forgetWorktree(list, "mac", "/src/a")
        assertEquals(listOf("ubuntu:a", "mac:c", "mac:b"), list.map { "${it.machine}:${it.label}" })

        list = rememberWorktrees(list, List(105) { wt("n$it") })
        assertEquals(100, list.size)
        assertEquals("n0", list.first().label)
        assertEquals("n99", list.last().label)
        // 書いて読み直しても同じ。
        assertEquals(list, readRememberedWorktrees(writeRememberedWorktrees(list)))
    }

    @Test
    fun 形の違う覚えた_worktree_は除き_読めない保存は空から始める() {
        val good = """{"machine":"mac","path":"/src/good","label":"good","subfolders":false,"repo":"r","branch":"main","github":{"owner":"o","name":"n","url":"https://github.com/o/n"}}"""
        val base = """"path":"/src/w","label":"w","subfolders":false"""
        val bad = listOf(
            """{"machine":1,$base}""",
            """{"machine":"mac","path":null,"label":"p","subfolders":false}""",
            """{"machine":"mac","path":"/src/l","subfolders":false}""",
            """{"machine":"mac","path":"/src/x","label":"x","subfolders":"no"}""",
            """{"machine":"mac",$base,"repo":1}""",
            """{"machine":"mac",$base,"branch":1}""",
            """{"machine":"mac",$base,"repoFolder":false}""",
            """{"machine":"mac",$base,"github":{"owner":"o"}}""",
            // JSON の null は、無いのと違う（Web の `r.repo === undefined || typeof r.repo === "string"`）。
            """{"machine":"mac",$base,"repo":null}""",
            "null",
            "\"mac:/src/w\"",
        )
        val read = readRememberedWorktrees("[${(bad + good).joinToString(",")}]")
        assertEquals(
            listOf(remembered("mac", "/src/good", "good", subfolders = false, repo = "r", branch = "main", github = GitHubRepo("o", "n", "https://github.com/o/n"))),
            read,
        )
        for (text in listOf(null, "{", """{"worktrees":[$good]}""", "null")) assertEquals(emptyList<RememberedWorktree>(), readRememberedWorktrees(text), text)
    }

    @Test
    fun 書くときは_Web_の_rememberedOf_と同じ順にフィールドを書き_無いものは書かない() {
        assertEquals(
            """[{"machine":"mac","path":"/a","label":"a","subfolders":true,"repo":"r","branch":"b","repoFolder":"/r","github":{"owner":"o","name":"n","url":"u"}},""" +
                """{"machine":"mac","path":"/n","label":"n","subfolders":false}]""",
            writeRememberedWorktrees(
                listOf(
                    remembered("mac", "/a", "a", subfolders = true, repo = "r", branch = "b", repoFolder = "/r", github = GitHubRepo("o", "n", "u")),
                    remembered("mac", "/n", "n", subfolders = false),
                ),
            ),
        )
    }

    @Test
    fun 始めたフォルダーは新しいものと変わったものを後ろに覚え_300_を超えた古いものは落とす() {
        var parents = rememberParents(emptyMap(), mapOf("a" to "/r/app", "b" to "/r/app"))
        assertEquals(listOf("a" to "/r/app", "b" to "/r/app"), parents.toList())
        // 変わらなければ、何も書かない（同じものを返す）。
        assertSame(parents, rememberParents(parents, mapOf("a" to "/r/app")))
        parents = rememberParents(parents, mapOf("a" to "/r/app-x", "c" to "/r/app"))
        assertEquals(listOf("b" to "/r/app", "a" to "/r/app-x", "c" to "/r/app"), parents.toList())
        parents = rememberParents(parents, (0 until 300).associate { "n$it" to "/r" })
        assertEquals(300, parents.size)
        assertEquals("n0", parents.keys.first())
        assertEquals(parents.toList(), readRememberedParents(writeRememberedParents(parents)).toList())
    }

    @Test
    fun 形の違う始めたフォルダーは除き_読めない保存は空から始める() {
        assertEquals("""[["a","/r"],["b","/s"]]""", writeRememberedParents(mapOf("a" to "/r", "b" to "/s")))
        assertEquals(
            listOf("a" to "/r", "b" to "/t"),
            readRememberedParents("""[["a","/r"],["b","/s"],["c"],["d","/x","y"],["e",1],"f",null,["b","/t"]]""").toList(),
        )
        for (text in listOf(null, "{", "{}", "null")) assertEquals(emptyMap<String, String>(), readRememberedParents(text), text)
    }
}
