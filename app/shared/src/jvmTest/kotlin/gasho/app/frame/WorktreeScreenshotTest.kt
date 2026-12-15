// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import gasho.app.AppGraph
import gasho.core.protocol.CommandResult
import gasho.core.protocol.SessionCommand
import gasho.core.state.route.Route
import gasho.core.state.worktree.RememberedWorktree
import gasho.core.testing.SampleWorld
import gasho.core.testing.Screen
import kotlin.test.Test

private const val NOW = SHOT_NOW
private const val MAC = SampleWorld.MAC_STUDIO

/** 登録したリポジトリの worktree で、セッションの無いもの（見本の gasho-app の issue-80）。 */
private const val NO_SESSION_YET = "${SampleWorld.REPO}-issue-80"

/** この端末が覚えている、セッションが無くなった worktree（登録したリポジトリの外）。 */
private val OLD_SPIKE = RememberedWorktree(MAC, "/Users/me/work/old-spike", label = "old-spike", subfolders = false, branch = "spike/old")

/**
 * 回 8 の worktree の画面を、Web の見本と同じ大きさで描く（docs/screens.md の「8. worktree の画面、新しいセッション」）。
 * 見本: 50-worktree。覚えている worktree・サイドバーに無い・読み込み中・始められなかった・信頼の問いのダイアログは、Web の見本が
 * 無いので、アプリの画像だけを残す。
 */
@OptIn(ExperimentalTestApi::class)
class WorktreeScreenshotTest {
    private fun shot(
        name: String,
        path: String = NO_SESSION_YET,
        prepare: (AppGraph) -> Unit = {},
        answer: ((SessionCommand) -> CommandResult?)? = null,
        screen: Screen = Screen.Phone,
        offline: Boolean = true,
        before: ComposeUiTest.() -> Unit = {},
    ) = captureFrame(name, SampleWorld.appState(NOW, offline = offline), start = Route.Worktree(MAC, path), prepare = prepare, answer = answer, screen = screen, before = before)

    /** 幅の広い形（見本の 73-worktree-ipad-land）。見本は mac-studio だけをつないで撮った。 */
    @Test
    fun セッションの無い_worktree_iPad_横() = shot("worktree_ipad_land", screen = Screen.TabletLand, offline = false)

    @Test
    fun セッションの無い_worktree() = shot("worktree")

    @Test
    fun 覚えている_worktree() = shot("worktree_remembered", OLD_SPIKE.path, prepare = { it.worktreeList.remember(listOf(OLD_SPIKE)) })

    @Test
    fun サイドバーに無い_worktree() = shot("worktree_not_found", "/Users/me/work/gone")

    @Test
    fun 最初の_snapshot_の前() = captureFrame(
        "worktree_loading",
        SampleWorld.appState(NOW, offline = true).copy(machines = emptyList(), synced = false),
        start = Route.Worktree(MAC, NO_SESSION_YET),
    )

    /** 始められなかった理由の長いパスを、タブの行の下で折り返す（Gasho.Web ba4a2a7 の e2e と同じ文）。 */
    @Test
    fun 起動できなかった() = shot(
        "worktree_launch_error",
        answer = { c -> if (c is SessionCommand.SessionLaunch) CommandResult(ok = false, error = "ENOENT: no such file or directory, chdir '$LONG_PATH'") else null },
    ) {
        onNodeWithContentDescription("この worktree で新しいセッションを起動").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(LONG_PATH, substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    /** タブの行の「＋」で Claude Code が信頼を聞くと、そのフォルダーで新しいセッションの欄を開く。注意は Gasho.Web の e2e と同じ文。 */
    @Test
    fun 信頼するかの問い() = shot(
        "worktree_trust",
        answer = { c ->
            if (c is SessionCommand.SessionLaunch) CommandResult(ok = false, needsTrust = true, trustWarnings = listOf("このフォルダーの .mcp.json に MCP サーバーがあります。")) else null
        },
    ) {
        onNodeWithContentDescription("この worktree で新しいセッションを起動").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("信頼して起動する")).fetchSemanticsNodes().isNotEmpty() }
        // ダイアログの一番下まで動かす。
        onNode(hasScrollAction() and hasAnyDescendant(hasText("信頼して起動する"))).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100_000f) }
        waitForIdle()
    }
}
