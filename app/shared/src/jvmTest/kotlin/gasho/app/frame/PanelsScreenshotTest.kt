// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import gasho.app.AppGraph
import gasho.core.protocol.CommandResult
import gasho.core.protocol.FileContent
import gasho.core.protocol.SessionCommand
import gasho.core.protocol.SessionRepo
import gasho.core.state.AppState
import gasho.core.state.DirState
import gasho.core.state.FileKey
import gasho.core.state.FileState
import gasho.core.state.GraphKey
import gasho.core.state.GraphState
import gasho.core.state.files.Eol
import gasho.core.state.files.FileDraft
import gasho.core.state.route.Route
import gasho.core.state.route.SessionPanel
import gasho.core.testing.SampleWorld
import gasho.core.testing.Screen
import kotlin.test.Test

private const val NOW = SHOT_NOW
private const val MAC = SampleWorld.MAC_STUDIO
private const val BUSY = SampleWorld.Ids.BUSY
private val STATE = SampleWorld.appState(NOW, offline = true)

/** 作業中のセッションのファイル [path] を [file] にした状態。 */
private fun withFile(path: String, file: FileContent): AppState = STATE.copy(files = STATE.files + (FileKey(MAC, BUSY, path) to FileState(file = file, at = NOW)))

/**
 * 回 10 のパネル（ファイル、ブランチのグラフ）を、Web の見本と同じ大きさで描く（docs/screens.md の「10. ファイル、ブランチのグラフ」）。
 * 見本: 40-files・41-file-code・41-file-markdown・41-file-image・42-graph。ほかの形は Web の見本が無いので、同じパネルの見本と並べる。
 */
@OptIn(ExperimentalTestApi::class)
class PanelsScreenshotTest {
    private fun shot(
        name: String,
        panel: SessionPanel,
        state: AppState = STATE,
        prepare: (AppGraph) -> Unit = {},
        answer: ((SessionCommand) -> CommandResult?)? = null,
        screen: Screen = Screen.Phone,
        before: ComposeUiTest.() -> Unit = {},
    ) = captureFrame(name, state, start = Route.Session(MAC, BUSY, panel), prepare = prepare, answer = answer, screen = screen, before = before)

    /**
     * 幅の広い形（見本の 72-files-ipad・72-files-ipad-land）。縦では会話の上に重ね、横では会話の横に並べる。見本は mac-studio だけを
     * つないで撮ったので、サイドバーにオフラインの working server を出さない。
     */
    @Test
    fun フォルダー_iPad() = shot("files_ipad", SessionPanel.Files(null), state = SampleWorld.appState(NOW), screen = Screen.Tablet)

    @Test
    fun フォルダー_iPad_横() = shot("files_ipad_land", SessionPanel.Files(null), state = SampleWorld.appState(NOW), screen = Screen.TabletLand)

    @Test
    fun フォルダー() = shot("files", SessionPanel.Files(null))

    @Test
    fun 中のフォルダー() = shot("files_src", SessionPanel.Files("src"))

    /** 「新しいファイル」で開く名前の欄。名前に `/` を入れると、作る前に止める。 */
    @Test
    fun 新しいファイルの名前() = shot("files_new", SessionPanel.Files(null)) {
        onNodeWithText("新しいファイル").performClick()
        onNodeWithContentDescription("新しいファイルの名前（このフォルダーに作ります）").performTextInput("docs/memo.md")
        onNodeWithText("作る").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("名前に / は使えません", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun フォルダーを読み込む前() = shot(
        "files_loading",
        SessionPanel.Files("test"),
        STATE.copy(dirs = STATE.dirs + (FileKey(MAC, BUSY, "test") to DirState(loading = true))),
    )

    @Test
    fun コード() = shot("file_code", SessionPanel.File("src/login.tsx"))

    @Test
    fun 折り返さないコード() = shot("file_code_nowrap", SessionPanel.File("src/login.tsx"), prepare = { it.panels.wrap.set(false) })

    @Test
    fun Markdown() = shot("file_markdown", SessionPanel.File("README.md"))

    @Test
    fun Markdown_のテキスト() = shot("file_markdown_source", SessionPanel.File("README.md"), prepare = { it.panels.source.set(true) })

    @Test
    fun 画像() = shot("file_image", SessionPanel.File("logo.png"))

    @Test
    fun 大きすぎるファイル() = shot(
        "file_too_large",
        SessionPanel.File("dump.log"),
        withFile("dump.log", FileContent(path = "dump.log", size = 3_500_000, mtime = NOW, tooLarge = true, writable = true)),
    )

    @Test
    fun テキストでないファイル() = shot(
        "file_binary",
        SessionPanel.File("app.bin"),
        withFile("app.bin", FileContent(path = "app.bin", size = 2_048, mtime = NOW, writable = false)),
    )

    /** 編集を押すと、入力欄にして、保存とやめるを出す（まだ変えていないので保存は押せない）。 */
    @Test
    fun 編集() = shot("file_editing", SessionPanel.File("src/login.tsx")) {
        onNodeWithText("編集").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("保存")).fetchSemanticsNodes().isNotEmpty() }
    }

    /** 変えたまま保存していないファイル。Gasho サーバーが、読んだときから変わったと断った。 */
    @Test
    fun 保存できなかった() = shot(
        "file_conflict",
        SessionPanel.File("src/login.tsx"),
        prepare = { it.fileDrafts[FileKey(MAC, BUSY, "src/login.tsx")] = edited() },
        answer = { c -> if (c is SessionCommand.FileWrite) CommandResult(ok = false, conflict = true) else null },
    ) {
        onNodeWithText("保存").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText("上書きして保存")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun 未保存の変更() = shot("file_dirty", SessionPanel.File("src/login.tsx"), prepare = { it.fileDrafts[FileKey(MAC, BUSY, "src/login.tsx")] = edited() })

    @Test
    fun ブランチのグラフ() = shot("graph", SessionPanel.Graph(null))

    @Test
    fun ブランチの一覧を閉じたグラフ() = shot("graph_branches_closed", SessionPanel.Graph(null), prepare = { it.panels.branchList.set(false) })

    /** 2 つのリポジトリを持つフォルダーのセッション。タブで選んだリポジトリのグラフを出す。 */
    @Test
    fun リポジトリのタブ() = shot("graph_repos", SessionPanel.Graph("gasho-web"), twoRepos())

    @Test
    fun 見つからないセッション() = shot("panel_missing", SessionPanel.Graph(null), STATE, start = "gone")

    private fun shot(name: String, panel: SessionPanel, state: AppState, start: String) =
        captureFrame(name, state, start = Route.Session(MAC, start, panel))

    /** 作業中のセッションのフォルダーを、gasho-app と gasho-web の 2 つのリポジトリを持つものにする。 */
    private fun twoRepos(): AppState {
        val repos = listOf(SessionRepo("gasho-app", "feat/42-login-error"), SessionRepo("gasho-web", "main"))
        val machines = STATE.machines.map { m ->
            if (m.id != MAC) m else m.copy(sessions = m.sessions.map { if (it.sessionId == BUSY) it.copy(cwd = "/Users/me/work", repos = repos) else it })
        }
        val graph = SampleWorld.graph(NOW).copy(root = "/Users/me/work/gasho-web", head = "main")
        return STATE.copy(machines = machines, graphs = mapOf(GraphKey(MAC, BUSY, "gasho-web") to GraphState(graph = graph, at = NOW)))
    }

    /** ログインの画面のコードに、1 行足したもの。 */
    private fun edited(): FileDraft {
        val text = SampleWorld.file(NOW, "src/login.tsx").text!!
        return FileDraft(value = text + "// TODO: エラーの文を直す\n", original = text, baseHash = "h", eol = Eol.Lf, bom = false)
    }
}
