// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.MachineInfo
import gasho.core.protocol.RcMode
import gasho.core.protocol.RegisteredRepo
import gasho.core.protocol.RepoWorktree
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionStatus
import gasho.core.state.route.Route
import gasho.core.state.route.WorktreeView
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * worktree とリポジトリの行のメニューのダイアログが使う計算。Web の `apps/web/test/worktree-remove.test.ts`・
 * `session-names.test.ts`・`repo-menu.test.tsx`（`unregisterRepoProblem`・`unregisterRepoPlan` の分）の写し。
 */
class MenuDialogsTest {
    private fun inFolder(sessionId: String, cwd: String) = SessionInfo(sessionId = sessionId, cwd = cwd, status = SessionStatus.Idle, rcMode = RcMode.None, prLinks = emptyList())

    private fun removable(connected: Boolean = true, canRemoveWorktree: Boolean? = true): MachineInfo = machine(
        "m1",
        name = "ubuntu",
        connected = connected,
        canRemoveWorktree = canRemoveWorktree,
        sessions = listOf(inFolder("a", "/r/app-x"), inFolder("b", "/r/app-x/web"), inFolder("c", "/r/app-xy"), inFolder("d", "/r/app")),
    )

    @Test
    fun worktree_を消せるのは_リポジトリの中で_main_でなく_つながっていて消せる_gasho_daemon_だけ() {
        assertNull(removeWorktreeProblem(removable(), "/r/app-x", "/r/app"))
        assertTrue(removeWorktreeProblem(removable(), "/r/app", "/r/app")!!.contains("main の worktree"))
        assertTrue(removeWorktreeProblem(removable(), "/notes", null)!!.contains("リポジトリの外"))
        assertTrue(removeWorktreeProblem(removable(connected = false), "/r/app-x", "/r/app")!!.contains("ubuntu はオフライン"))
        assertTrue(removeWorktreeProblem(removable(canRemoveWorktree = null), "/r/app-x", "/r/app")!!.contains("gasho-daemon は古い"))
    }

    @Test
    fun worktree_の中のセッションはフォルダーがその中にあるもので_名前の頭が同じだけのフォルダーは入らない() {
        assertEquals(listOf("a", "b"), sessionsInWorktree(removable(), "/r/app-x").map { it.sessionId })
    }

    @Test
    fun 画面が_worktree_を出しているのは_その画面とプラグインのタブの画面と_中のセッション() {
        assertTrue(showsWorktree(Route.Worktree("m1", "/r/app-x"), "m1", "/r/app-x", emptyList()))
        assertTrue(showsWorktree(Route.Worktree("m1", "/r/app-x", WorktreeView("p", "v")), "m1", "/r/app-x", emptyList()))
        assertEquals(false, showsWorktree(Route.Worktree("m2", "/r/app-x"), "m1", "/r/app-x", emptyList()))
        assertTrue(showsWorktree(Route.Session("m1", "a"), "m1", "/r/app-x", listOf("a")))
        assertEquals(false, showsWorktree(Route.Session("m1", "c"), "m1", "/r/app-x", listOf("a")))
        assertEquals(false, showsWorktree(Route.PluginPage("p", "x"), "m1", "/r/app-x", listOf("a")))
        assertEquals(false, showsWorktree(Route.Home, "m1", "/r/app-x", emptyList()))
    }

    @Test
    fun ダイアログは_gasho_daemon_が受ける名前を受け_gasho_daemon_が付けるフォークの名前を出す() {
        // 名前と、gasho-daemon が受けるか。
        val names = listOf(
            "調査" to true,
            "  ${"x".repeat(MAX_SESSION_NAME)} " to true,
            "" to false,
            "   " to false,
            "x".repeat(MAX_SESSION_NAME + 1) to false,
            "二行\n目" to false,
            "tab\tx" to false,
            "🙏 合掌" to true,
        )
        for ((name, taken) in names) assertEquals(taken, nameProblem(name) == null, name)
        // フォークしたセッションの名前と、gasho-daemon がフォークに付ける名前。
        val forks = listOf(
            "Bobert-gasho" to "Bobert-gasho のフォーク",
            "あ".repeat(80) to "${"あ".repeat(54)} のフォーク",
            "x".repeat(54) + "   y" to "${"x".repeat(54)} のフォーク",
        )
        for ((source, fork) in forks) {
            assertEquals(fork, forkName(source))
            assertNull(nameProblem(forkName(source)))
        }
    }

    @Test
    fun 名前の前後の空白は_JavaScript_の_trim_と同じ文字を消す() {
        // U+FEFF は消し、U+001F は消さない（制御文字として断る）。
        assertNull(nameProblem("﻿${"x".repeat(MAX_SESSION_NAME)}"))
        assertEquals("名前に改行や制御文字は使えません。", nameProblem(" \u001F"))
    }

    private val gasho = RegisteredRepo(
        path = "/w/gasho",
        worktrees = listOf(RepoWorktree("/w/gasho", "main"), RepoWorktree("/w/issue-1", "feat/1"), RepoWorktree("/w/issue-2", "feat/2")),
    )

    private fun inRepo(id: String, path: String, branch: String) = session(id, cwd = path, worktree = worktree(path, "/w/gasho", branch))

    /** mac に登録したリポジトリ。worktree issue-1 にセッションが 2 つあり、ほかには無い。 */
    private fun mac(connected: Boolean = true, repos: List<RegisteredRepo>? = listOf(gasho)) = machine(
        "mac",
        listOf(inRepo("s1", "/w/issue-1", "feat/1"), inRepo("s2", "/w/issue-1", "feat/1"), session("s3", cwd = "/w/lib", worktree = worktree("/w/lib", "/w/lib", "main"))),
        name = "Mac",
        connected = connected,
        repos = repos,
    )

    @Test
    fun リポジトリを外せるのは_つながっていて登録を知っていて_それを登録している_working_server() {
        assertNull(unregisterRepoProblem(mac(), "/w/gasho"))
        assertEquals("Mac はオフラインです。", unregisterRepoProblem(mac(connected = false), "/w/gasho"))
        assertTrue(unregisterRepoProblem(mac(repos = null), "/w/gasho")!!.startsWith("Mac の gasho-daemon は古いため"))
        assertEquals("Mac に登録していないリポジトリです。", unregisterRepoProblem(mac(), "/w/lib"))
    }

    @Test
    fun 外すとセッションのある_worktree_は一覧に残り_無いものは消えるが_端末が覚えたものは残る() {
        assertEquals(UnregisterPlan(staying = 1, sessions = 2, leaving = 2), unregisterRepoPlan(listOf(mac()), emptyList(), "mac", "/w/gasho"))
        // セッションが無くなったあとに端末が覚えた worktree は、一覧に戻る。
        val kept = remembered("mac", "/w/issue-2", "feat/2", subfolders = true, repoFolder = "/w/gasho", branch = "feat/2")
        assertEquals(UnregisterPlan(staying = 1, sessions = 2, leaving = 1), unregisterRepoPlan(listOf(mac()), listOf(kept), "mac", "/w/gasho"))
        // 端末が覚えていて、git がもう出していないもの（ターミナルで消した）は、外すとまた出る。セッションの無い 2 つは消える。
        val gone = kept.copy(path = "/w/issue-9", label = "feat/9", branch = "feat/9")
        assertEquals(UnregisterPlan(staying = 1, sessions = 2, leaving = 2), unregisterRepoPlan(listOf(mac()), listOf(gone), "mac", "/w/gasho"))
        // ほかの working server の同じフォルダーのリポジトリは、これとは別。
        assertEquals(
            UnregisterPlan(staying = 0, sessions = 0, leaving = 3),
            unregisterRepoPlan(listOf(mac(), machine("pc", repos = listOf(gasho))), emptyList(), "pc", "/w/gasho"),
        )
    }
}
