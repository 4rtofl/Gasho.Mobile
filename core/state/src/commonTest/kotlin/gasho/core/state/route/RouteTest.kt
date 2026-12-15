// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.route

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Web の `apps/web/test/route.test.ts` を写したもの。 */
class RouteTest {
    private fun assertRoundTrip(routes: List<Route>) {
        for (r in routes) assertEquals(r, parseHash(hrefOf(r)), hrefOf(r))
    }

    private fun assertHome(vararg hashes: String) {
        for (h in hashes) assertEquals(Route.Home, parseHash(h), h)
    }

    @Test
    fun セッションのパネルと_スラッシュを含むリポジトリのパスも_URL_を通って戻る() {
        assertRoundTrip(
            listOf(
                Route.Home,
                Route.Devices(),
                Route.Devices(DevicesSection.Updates),
                Route.Settings(),
                Route.Settings("github-review"),
                Route.Session("m1", "s/1"),
                Route.Session("m1", "s1", SessionPanel.Graph()),
                Route.Session("m1", "s1", SessionPanel.Graph("org/web app")),
                Route.Worktree("m1", "/Users/me/Gasho issue/a"),
            ),
        )
        assertEquals("#/s/m/s/graph/org%2Fweb", hrefOf(Route.Session("m", "s", SessionPanel.Graph("org/web"))))
        assertHome("#/s/m/s/graph/a/b", "#/s/m/s/wiki", "#/settings/p/Bad_ID")
    }

    @Test
    fun プラグインのページとパネルと_worktree_の画面は_params_を並べてクエリに持ち_悪い_id_はホーム() {
        assertRoundTrip(
            listOf(
                Route.Plugins,
                Route.PluginPage("kanban", "board"),
                Route.PluginPage("kanban", "board", mapOf("view" to "すべて", "q" to "a&b=c")),
                Route.PluginPage("github-review", "review", panel = PagePanel("pr")),
                Route.PluginPage(
                    "github-review", "review", mapOf("q" to "is:open a/b?"),
                    PagePanel("pr", mapOf("repo" to "org/web app", "number" to "14", "x" to "a&b=c/d?")),
                ),
                Route.Session("m1", "s1", SessionPanel.Plugin("git", "list", mapOf("kind" to "pulls"))),
                Route.Session("m1", "s1", SessionPanel.Plugin("git", "item", mapOf("kind" to "issues", "number" to "42", "repo" to "org/web app"))),
                Route.Worktree("m1", "/Users/me/Gasho issue/a?b", WorktreeView("github-allmighty", "issue", mapOf("number" to "17"))),
                Route.Worktree("m1", "/src/app", WorktreeView("kanban", "board")),
            ),
        )
        assertEquals("#/p/kanban/board?a=1&b=2", hrefOf(Route.PluginPage("kanban", "board", mapOf("b" to "2", "a" to "1"))))
        assertEquals(
            "#/p/github-review/review/p/pr/number=5&repo=o%2Fr?q=is%3Aopen",
            hrefOf(Route.PluginPage("github-review", "review", mapOf("q" to "is:open"), PagePanel("pr", mapOf("repo" to "o/r", "number" to "5")))),
        )
        assertEquals("#/s/m/s/p/git/list?kind=issues", hrefOf(Route.Session("m", "s", SessionPanel.Plugin("git", "list", mapOf("kind" to "issues")))))
        assertEquals("#/w/m/%2Fsrc%2Fapp/p/gh/issue?number=17", hrefOf(Route.Worktree("m", "/src/app", WorktreeView("gh", "issue", mapOf("number" to "17")))))
        assertHome("#/p/GitHub/list/p/x", "#/p/x/list", "#/p/a_b/list", "#/s/m/s/p/Kanban/board", "#/s/m/s/p/x/board", "#/w/m/%2Fa/p/Gh/issue", "#/w/m/%2Fa/p/gh")
    }

    @Test
    fun GitHub_プラグインの前の_issue_と_pull_request_へのリンクは_git_プラグインのパネルを開く() {
        fun panel(id: String, params: Map<String, String>) = Route.Session("m", "s", SessionPanel.Plugin("git", id, params))
        assertEquals(panel("list", mapOf("kind" to "issues")), parseHash("#/s/m/s/issues"))
        assertEquals(panel("list", mapOf("kind" to "pulls", "repo" to "api")), parseHash("#/s/m/s/pulls/api"))
        assertEquals(panel("item", mapOf("kind" to "issues", "number" to "42")), parseHash("#/s/m/s/issue/42"))
        assertEquals(panel("item", mapOf("kind" to "pulls", "number" to "7", "repo" to "org/web app")), parseHash("#/s/m/s/pull/7/org%2Fweb%20app"))
        // 番号は正の整数だけ。
        assertHome("#/s/m/s/issue/0", "#/s/m/s/pull/1e3")
        for (old in listOf("#/s/m/s/issues", "#/s/m/s/pulls/api", "#/s/m/s/issue/42", "#/s/m/s/pull/7/api")) assertTrue(isOldGitHubLink(old), old)
        for (now in listOf("#/s/m/s", "#/s/m/s/graph", "#/s/m/s/p/git/list?kind=pulls", "#/s/m/s/files/issues", "#/")) assertFalse(isOldGitHubLink(now), now)
    }

    @Test
    fun ファイルのパネルはパスをスラッシュごと_URL_に持ち_フォルダーの外へ出るパスは読まない() {
        assertRoundTrip(
            listOf(
                Route.Session("m1", "s1", SessionPanel.Files()),
                Route.Session("m1", "s1", SessionPanel.Files("apps/web")),
                Route.Session("m1", "s1", SessionPanel.File("apps/web/src/App.tsx")),
                Route.Session("m1", "s1", SessionPanel.File("メモ/今日 の#予定?.md")),
                Route.Session("m1", "s1", SessionPanel.File(".claude/settings.json")),
            ),
        )
        assertEquals("#/s/m/s/files", hrefOf(Route.Session("m", "s", SessionPanel.Files())))
        assertEquals("#/s/m/s/files", hrefOf(Route.Session("m", "s", SessionPanel.Files(""))))
        assertEquals("#/s/m/s/file/src/a%20b.ts", hrefOf(Route.Session("m", "s", SessionPanel.File("src/a b.ts"))))
        assertHome("#/s/m/s/file", "#/s/m/s/file/", "#/s/m/s/files/../x", "#/s/m/s/file/a//b", "#/s/m/s/file/a/./b", "#/s/m/s/file/%E0%A4%A", "#/s/m/s/file/a%2F..%2Fb")
        // 符号化した `/` は、パスの書き方の 1 つ。
        assertEquals(Route.Session("m", "s", SessionPanel.File("src/app.ts")), parseHash("#/s/m/s/file/src%2Fapp.ts"))
    }

    @Test
    fun パネルの開閉とスクロールする欄は同じページで_別のセッションやプラグインのページは別のページ() {
        val session = Route.Session("m", "s")
        assertEquals(pageOf(session), pageOf(session.copy(panel = SessionPanel.Files("src"))))
        assertNotEquals(pageOf(session), pageOf(session.copy(sessionId = "t")))
        val page = Route.PluginPage("kanban", "board", mapOf("repo" to "a"))
        assertEquals(pageOf(page), pageOf(page.copy(panel = PagePanel("card", mapOf("n" to "1")))))
        assertNotEquals(pageOf(page), pageOf(page.copy(params = mapOf("repo" to "b"))))
        assertEquals(pageOf(Route.Devices()), pageOf(Route.Devices(DevicesSection.Updates)))
        assertNotEquals(pageOf(Route.Settings()), pageOf(Route.Plugins))
    }
}
