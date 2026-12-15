// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import kotlin.test.Test
import kotlin.test.assertEquals

// Web の `apps/web/test/folders.test.ts` の写し（Gasho.Web de26cba）。gasho-daemon が受け取るフォルダーの名前とリポジトリを、
// 新しいセッションの欄と clone のダイアログも受け取り、clone のフォルダーに同じ名前を付ける。
private const val OWNER_NAME = "リポジトリは「owner/name」か、GitHub のリポジトリの URL で指定してください。"

class FoldersTest {
    @Test
    fun gasho_daemon_が受け取るフォルダーの名前とリポジトリを受け取り_clone_のフォルダーに同じ名前を付ける() {
        val names = listOf(
            "ws" to null,
            "" to "フォルダーの名前を入れてください。",
            " ws" to "フォルダーの名前の前後に空白は使えません。",
            "." to "この名前は使えません。",
            ".." to "この名前は使えません。",
            "a/b" to "フォルダーの名前に / は使えません。",
            "-x" to "「-」で始まる名前は使えません。",
            "a\nb" to "フォルダーの名前に改行や制御文字は使えません。",
            "日本語" to null,
            ".config" to null,
            "x".repeat(255) to null,
            "x".repeat(256) to "フォルダーの名前が長すぎます。",
            "あ".repeat(85) to null,
            "あ".repeat(86) to "フォルダーの名前が長すぎます。",
        )
        for ((name, problem) in names) assertEquals(problem, folderNameProblem(name), name)
        // リポジトリと、その問題と、clone が入るフォルダー。
        val repos = listOf(
            Triple("cli/cli", null, "cli"),
            Triple("cli", null, "cli"),
            Triple("github.com/cli/cli", null, "cli"),
            Triple("https://github.com/cli/cli.git", null, "cli"),
            Triple("https://github.com/cli/cli/", null, "cli"),
            Triple("git@github.com:cli/go-gh.git", null, "go-gh"),
            Triple("ssh://git@github.com/cli/go-gh.git", null, "go-gh"),
            Triple("", "clone するリポジトリを入れてください。", null),
            Triple("-c", OWNER_NAME, null),
            Triple("owner/repo extra", OWNER_NAME, "repo extra"),
            Triple("http://github.com/cli/cli", OWNER_NAME, "cli"),
            Triple("owner/..", OWNER_NAME, null),
            Triple("a/b/c/d", OWNER_NAME, "d"),
            Triple("owner/.git", null, null),
        )
        for ((repo, problem, folder) in repos) {
            assertEquals(problem, repoProblem(repo), repo)
            assertEquals(folder, repoFolderName(repo), repo)
        }
    }

    @Test
    fun 候補は_信頼しているフォルダーと_それを入れているフォルダー_ホームは除く_と_ここで作ったもの() {
        val trusted = listOf("/home/rg/repos/Gasho", "/home/rg/repos/zen", "/home/rg/notes")
        assertEquals(
            listOf("/home/rg/notes", "/home/rg/repos", "/home/rg/repos/Gasho", "/home/rg/repos/zen", "/home/rg/repos/zen/ws"),
            folderChoices(trusted, listOf("/home/rg/repos/zen/ws", "/home/rg/repos/Gasho")),
        )
        // Claude Code の問いに答えられない gasho-daemon では、信頼しているフォルダーだけ（ここで作ったものも無い）。
        assertEquals(listOf("/home/rg/notes", "/home/rg/repos/Gasho", "/home/rg/repos/zen"), folderChoices(trusted, emptyList(), withHolders = false))
        assertEquals(listOf("/srv/x", "/x"), folderChoices(listOf("/srv/x", "/x")))
        assertEquals("/home/rg/repos/ws", childPath("/home/rg/repos/", "ws"))
        assertEquals("/ws", childPath("/", "ws"))
    }

    @Test
    fun clone_にはリポジトリと絶対パスのフォルダーと_フォルダーになれる名前が要る() {
        assertEquals(null, cloneProblem("/srv", "cli/cli", ""))
        assertEquals(null, cloneProblem("/srv", "cli/cli", "gh"))
        assertEquals(repoProblem(""), cloneProblem("/srv", "", ""))
        assertEquals(repoProblem("not a repo"), cloneProblem("/srv", "not a repo", ""))
        assertEquals("clone 先のフォルダーを入れてください。", cloneProblem("", "cli/cli", ""))
        assertEquals("clone 先のフォルダーを絶対パスで入れてください。", cloneProblem("srv/code", "cli/cli", ""))
        assertEquals(folderNameProblem("a/b"), cloneProblem("/srv", "cli/cli", "a/b"))
        // 「.git」だけでは、リポジトリから取れる名前が無い。
        assertEquals("フォルダーの名前を入れてください。", cloneProblem("/srv", "owner/.git", ""))
        assertEquals(null, cloneProblem("/srv", "owner/.git", "named"))
    }

    @Test
    fun clone_が入る所は_付けた名前か_リポジトリの名前() {
        assertEquals("/srv/code/go-gh", clonePath("/srv/code", "cli/go-gh", ""))
        assertEquals("/srv/code/go-gh", clonePath("/srv/code/", "https://github.com/cli/go-gh.git", ""))
        assertEquals("/srv/code/gh", clonePath("/srv/code", "cli/go-gh", "gh"))
        assertEquals("/go-gh", clonePath("/", "cli/go-gh", ""))
        assertEquals("/srv/code/…", clonePath("/srv/code", "", ""))
        assertEquals(null, clonePath("srv/code", "cli/go-gh", ""))
        assertEquals(null, clonePath("", "cli/go-gh", ""))
    }
}
