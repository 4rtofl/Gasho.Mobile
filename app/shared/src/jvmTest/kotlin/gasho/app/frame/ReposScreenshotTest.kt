// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import gasho.core.protocol.CommandResult
import gasho.core.protocol.FolderRepo
import gasho.core.protocol.SessionCommand
import gasho.core.state.AppState
import gasho.core.testing.SampleWorld
import kotlin.test.Test

private const val NOW = SHOT_NOW

/** 一覧に無いフォルダーを登録する欄の名前。 */
private const val CUSTOM_FIELD = "一覧に無いフォルダーを登録する（worktree のフォルダーや、worktree を並べた親フォルダーなら、そのリポジトリを登録します）"

/**
 * 回 9 のリポジトリの登録と clone のダイアログを、Web の見本と同じ大きさで描く（docs/screens.md の「9. リポジトリの登録、clone」）。
 * 見本: 53-repos-dialog、54-clone-dialog。登録する候補・登録できなかった・登録した・clone の途中・clone できなかった・
 * 登録できなかったは、Web の見本が無いので、アプリの画像だけを残す。長いパスは Gasho.Web の e2e と同じ文で、枠の中で折り返す
 * （Gasho.Web c59fe76）。
 */
@OptIn(ExperimentalTestApi::class)
class ReposScreenshotTest {
    @Test
    fun リポジトリの登録() = repos("repos_dialog")

    /** Claude Code が信頼しているフォルダーに、まだ登録していないリポジトリがある。オフラインの working server もある。 */
    @Test
    fun 登録する候補() = repos("repos_dialog_choices", withChoices(SampleWorld.appState(NOW, offline = true)))

    /** 絞り込む欄で ↑ を押すと、光る行が最初の行から最後の行へ動く（Web の `combobox-list.tsx`。回 14）。 */
    @Test
    fun 登録する候補を_上の矢印で選ぶ() = repos("repos_dialog_choices_key", withChoices(SampleWorld.appState(NOW, offline = true))) {
        val search = onNodeWithContentDescription("mac-studio に登録するリポジトリ")
        search.performClick()
        search.performKeyInput { pressKey(Key.DirectionUp) }
        waitForIdle()
    }

    @Test
    fun 登録できなかった() = repos(
        "repos_register_error",
        answer = { c -> if (c is SessionCommand.RepoRegister) CommandResult(ok = false, error = "EACCES: permission denied, scandir '$LONG_PATH'") else null },
    ) {
        onNodeWithContentDescription(CUSTOM_FIELD).performTextInput(LONG_PATH)
        onNodeWithText("登録する").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("EACCES", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun 登録した() = repos(
        "repos_registered",
        answer = { c -> if (c is SessionCommand.RepoRegister) CommandResult(ok = true, path = LONG_PATH) else null },
    ) {
        onNodeWithContentDescription(CUSTOM_FIELD).performTextInput(LONG_PATH)
        onNodeWithText("登録する").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("登録しました", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun リポジトリを_clone() = clone("clone_dialog")

    /** clone の答えを待っているあいだ（答えない）。 */
    @Test
    fun clone_の途中() = clone("clone_running", answer = { null }) {
        startClone()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("clone しています…")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun clone_できなかった() = clone(
        "clone_error",
        answer = { c ->
            if (c is SessionCommand.RepoClone) CommandResult(ok = false, error = "fatal: could not create work tree dir '$LONG_PATH/cli': Permission denied") else null
        },
    ) {
        startClone()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("fatal", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    /** clone できたが、登録できなかった（clone したフォルダーは長いパス）。 */
    @Test
    fun clone_できたが登録できなかった() = clone(
        "clone_unfinished",
        answer = { c ->
            when (c) {
                is SessionCommand.RepoClone -> CommandResult(ok = true, path = "$LONG_PATH/cli")
                is SessionCommand.RepoRegister -> CommandResult(ok = false, error = "git のリポジトリが見つかりませんでした。")
                else -> null
            }
        },
    ) {
        startClone()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("clone できましたが、登録できませんでした")).fetchSemanticsNodes().isNotEmpty() }
    }

    /** ドロワーの絞り込みのメニューから、登録のダイアログを開く（Web の見本と同じ）。 */
    private fun repos(
        name: String,
        state: AppState = SampleWorld.appState(NOW),
        answer: ((SessionCommand) -> CommandResult?)? = null,
        then: ComposeUiTest.() -> Unit = {},
    ) = captureFrame(name, state, answer = answer) {
        openDrawer()
        onNodeWithContentDescription("リポジトリで絞り込む", substring = true).performClick()
        onNodeWithText("リポジトリを登録・解除…").performClick()
        waitForIdle()
        then()
    }

    /** ドロワーの絞り込みの横のボタンから、clone のダイアログを開く（Web の見本と同じ）。 */
    private fun clone(name: String, answer: ((SessionCommand) -> CommandResult?)? = null, then: ComposeUiTest.() -> Unit = {}) =
        captureFrame(name, SampleWorld.appState(NOW), answer = answer) {
            openDrawer()
            onNodeWithContentDescription("リポジトリを clone").performClick()
            waitForIdle()
            then()
        }

    private fun ComposeUiTest.startClone() {
        onNodeWithContentDescription("clone するリポジトリ").performTextInput("cli/cli")
        onNodeWithText("clone する").performClick()
    }
}

/** mac-studio の Claude Code が信頼しているフォルダーに、まだ登録していないリポジトリを足す。 */
private fun withChoices(state: AppState): AppState = state.copy(
    machines = state.machines.map { m ->
        if (m.id != SampleWorld.MAC_STUDIO) {
            m
        } else {
            m.copy(
                folderRepos = m.folderRepos.orEmpty() +
                    listOf(FolderRepo("/Users/me/work/api-server", worktreeCount = 3), FolderRepo("/Users/me/notes", worktreeCount = 1)),
            )
        }
    },
)
