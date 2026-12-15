// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.route

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigatorTest {
    private val session = Route.Session("m1", "s1")
    private val files = Route.Session("m1", "s1", SessionPanel.Files())

    @Test
    fun 開くと積み_戻ると前の画面になる() {
        val nav = Navigator()
        nav.go(session)
        assertEquals(listOf(Route.Home, session), nav.history.value)
        assertTrue(nav.back())
        assertEquals(Route.Home, nav.current)
        assertFalse(nav.back(), "ホームより前には戻れない（アプリを閉じる）")
    }

    @Test
    fun 入れ替えると履歴を増やさない() {
        val nav = Navigator()
        nav.go(session)
        nav.go(Route.Devices(), replace = true)
        assertEquals(listOf(Route.Home, Route.Devices()), nav.history.value)
    }

    @Test
    fun 入れ替えた画面が_1_つ前と同じなら_そこへ戻る() {
        val n = Navigator()
        n.go(Route.Worktree("m", "/w"))
        n.go(Route.Home, replace = true)
        assertEquals(listOf<Route>(Route.Home), n.history.value)
        assertEquals(false, n.canGoBack)
    }

    @Test
    fun 今と同じ画面は積まない() {
        val nav = Navigator()
        nav.go(session)
        nav.go(Route.Session("m1", "s1"))
        assertEquals(2, nav.history.value.size)
    }

    @Test
    fun backTo_は前の画面がそれなら戻り_でなければ入れ替える() {
        val opened = Navigator()
        opened.go(session)
        opened.go(files)
        opened.backTo(session)
        assertEquals(listOf(Route.Home, session), opened.history.value)

        // パネルを直接開いたとき（通知から開いたときなど）は、パネルをセッションに入れ替える。
        val direct = Navigator()
        direct.go(files)
        direct.backTo(session)
        assertEquals(listOf(Route.Home, session), direct.history.value)
    }
}
