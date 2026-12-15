// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.sidebar

import gasho.core.state.prefs.SavedWorktreeList
import gasho.core.state.route.Route
import gasho.core.state.worktree.NestingPrefs
import gasho.core.state.worktree.StatusDotLook
import gasho.core.state.worktree.worktreeKey
import gasho.core.testing.SampleWorld
import gasho.core.testing.SampleWorld.Ids
import gasho.core.testing.SampleWorld.MAC_STUDIO
import gasho.core.testing.SampleWorld.REPO
import gasho.core.testing.startedFrom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** ドロワーに出す値（[sidebarUiState]）を、Web の見本（12-drawer・64-drawer-update-badge）と同じ状態で確かめる。 */
class SidebarUiStateTest {
    private val now = 1_796_353_200_000L
    private val none = SavedWorktreeList()

    private fun ui(
        state: gasho.core.state.AppState = SampleWorld.appState(now, offline = true),
        saved: SavedWorktreeList = none,
        route: Route = Route.Home,
        held: List<String>? = null,
    ) = sidebarUiState(state, saved, route, held)

    private fun SidebarUiState.titles() = worktrees.rows.map { it.title }

    private fun SidebarUiState.row(title: String) = worktrees.rows.single { it.title == title && it.description?.contains("ubuntu") != true }

    @Test
    fun ページの札は_読んでいない通知の数と_更新() {
        val plain = ui()
        assertEquals(listOf("3", null, null, null), plain.pages.map { it.badge })
        assertEquals(SidebarPage.Home.id, plain.activeId)

        val updates = ui(SampleWorld.appState(now, updates = true), route = Route.Devices())
        assertEquals("更新", updates.pages.single { it.page == SidebarPage.Devices }.badge)
        assertEquals(SidebarPage.Devices.id, updates.activeId)
    }

    @Test
    fun 行は最後に使った順で_説明と札と点を_Web_の見本と同じに出す() {
        val drawer = ui()
        assertEquals(
            listOf(
                "main", "feat/42-login-error", "main", "feat/51-notify", "feat/60-settings", "fix/38-sort-order",
                "feat/77-a-very-long-branch-name-that-does-not-fit-on-a-phone", "notes", "spike/api", "feat/80-no-session-yet",
            ),
            drawer.titles(),
        )
        val offline = drawer.worktrees.rows.first()
        assertEquals("ml · ubuntu-gpu", offline.description)
        assertEquals("オフライン", offline.badge)
        assertEquals("gasho-app · mac-studio", drawer.worktrees.rows[1].description)
        assertEquals(StatusDotLook.Bell, drawer.worktrees.rows[2].dot)
        assertEquals("確認", drawer.worktrees.rows[2].badge)
        assertEquals("mac-studio", drawer.row("notes").description)

        // working server が 1 台なら、説明に名前を添えない。
        assertEquals("gasho-app", ui(SampleWorld.appState(now)).worktrees.rows.first().description)
    }

    @Test
    fun 行を押すと_最後に使ったセッションか_worktree_の画面を開く() {
        val drawer = ui()
        assertEquals(Route.Session(MAC_STUDIO, Ids.EMPTY), drawer.row("notes").open)
        assertEquals(Route.Worktree(MAC_STUDIO, "$REPO-issue-80"), drawer.row("feat/80-no-session-yet").open)
    }

    @Test
    fun セッションを開いているときは_その_worktree_の行が開いている項目() {
        val drawer = ui(route = Route.Session(MAC_STUDIO, Ids.BUSY))
        assertEquals(worktreeKey(MAC_STUDIO, "$REPO-issue-42"), drawer.activeId)
        assertEquals(drawer.activeId, drawer.row("feat/42-login-error").id)
    }

    @Test
    fun リポジトリのフォルダーの_worktree_は削除できない() {
        val drawer = ui()
        assertNotNull(drawer.row("main").menu.removeProblem)
        assertNull(drawer.row("fix/38-sort-order").menu.removeProblem)
    }

    @Test
    fun 開いているあいだの並びを止め_つまみで並べた順を優先する() {
        val ids = ui().worktrees.rows.map { it.id }
        val held = ids.reversed()
        assertEquals(held, ui(held = held).worktrees.rows.map { it.id })

        val dragged = listOf(ids[3], ids[0])
        val saved = none.copy(order = dragged)
        val rows = ui(saved = saved, held = held).worktrees.rows.map { it.id }
        assertTrue(rows.indexOf(ids[3]) < rows.indexOf(ids[0]), "並べた 2 つは、並べた順")
        assertTrue(ui(saved = saved).worktrees.canRestoreOrder)
        assertTrue(!ui().worktrees.canRestoreOrder)
    }

    @Test
    fun リポジトリで絞り込むと_そのリポジトリの行だけを出し_見出しに名前を添える() {
        val gashoApp = ui().worktrees.filter.choices.single { it.name == "gasho-app" }
        assertEquals("mac-studio", gashoApp.machine)
        val narrowed = ui(saved = none.copy(repoKeys = listOf(gashoApp.key)))
        assertTrue(narrowed.worktrees.rows.none { it.description == "ml · ubuntu-gpu" })
        assertEquals("worktree · gasho-app", narrowed.worktrees.title)
        assertTrue(narrowed.worktrees.filter.narrowing)
        assertEquals("リポジトリで絞り込む（gasho-app）", narrowed.worktrees.filter.label)
    }

    @Test
    fun つまみで並べたあとは_絞り込んで隠れた行の場所を変えない() {
        val all = shownOrder(SampleWorld.appState(now, offline = true), none, null)
        val gashoApp = ui().worktrees.filter.choices.single { it.name == "gasho-app" }
        val saved = none.copy(repoKeys = listOf(gashoApp.key))
        val shown = ui(saved = saved).worktrees.rows.map { it.id }
        val moved = listOf(shown[1], shown[0]) + shown.drop(2)
        val order = orderAfterDrag(SampleWorld.appState(now, offline = true), saved, null, moved)
        assertEquals(all.first(), order.first(), "隠れた ubuntu-gpu の ml は先頭のまま")
        assertEquals(moved, order.filter { it in shown })
    }

    @Test
    fun 始めた_worktree_の下に入れ子にし_畳むと隠す() {
        val state = SampleWorld.appState(now).startedFrom("$REPO-spike", "$REPO-issue-51", "$REPO-issue-42")
        val nested = ui(state, saved = none.copy(nesting = NestingPrefs(on = true)))
        val spike = nested.row("spike/api")
        assertEquals(listOf("feat/42-login-error", "feat/51-notify"), spike.nest?.rows?.map { it.title })
        assertTrue(nested.titles().none { it == "feat/51-notify" }, "子は一番上の段に出さない")
        assertNull(spike.badge)

        // 畳むと子を隠し、隠れた子が確認を待っていれば、親に「確認」の札を出す。
        val folded = ui(state, saved = none.copy(nesting = NestingPrefs(on = true, folded = listOf(spike.id))))
        val foldedSpike = folded.row("spike/api")
        assertEquals(emptyList(), foldedSpike.nest?.rows)
        assertEquals(true, foldedSpike.nest?.folded)
        assertEquals("確認", foldedSpike.badge)

        // 畳んでいても、開いている worktree への道は残す。
        val open = ui(state, saved = none.copy(nesting = NestingPrefs(on = true, folded = listOf(spike.id))), route = Route.Session(MAC_STUDIO, Ids.BUSY))
        assertEquals(listOf("feat/42-login-error"), open.row("spike/api").nest?.rows?.map { it.title })
    }
}
