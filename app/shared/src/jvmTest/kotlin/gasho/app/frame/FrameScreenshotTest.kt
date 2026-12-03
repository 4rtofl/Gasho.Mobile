package gasho.app.frame

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import gasho.app.testGraph
import gasho.core.state.AppState
import gasho.core.state.route.DevicesSection
import gasho.core.state.route.Route
import gasho.core.testing.SampleWorld
import gasho.core.testing.capturePhoneScreen
import gasho.core.testing.startedFrom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test

/** Web の見本を撮った時刻（world.ts の `NOW`）。 */
private const val NOW = 1_796_353_200_000L

/**
 * 回 2 の状態を、Web の見本と同じ大きさで描く（docs/screens.md の「2. アプリの枠、ドロワー、行のメニュー」）。
 * 見本: 12-drawer、12-drawer-bottom、12-drawer-empty、32-home-reconnecting、52-repo-filter、55-worktree-menu、
 * 64-drawer-update-badge。名前の変更・削除のダイアログと入れ子は、Web の見本が無いので、アプリの画像だけを残す。
 */
@OptIn(ExperimentalTestApi::class)
class FrameScreenshotTest {
    @Test
    fun ドロワー() = frame("drawer", SampleWorld.appState(NOW, offline = true)) { openDrawer() }

    @Test
    fun ドロワーの一番下() = frame("drawer_bottom", SampleWorld.appState(NOW, offline = true)) {
        openDrawer()
        onNode(hasScrollAction() and hasAnyRow()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 100_000f) }
    }

    @Test
    fun ドロワー_working_server_が無い() = frame("drawer_empty", SampleWorld.empty(NOW)) { openDrawer() }

    @Test
    fun ホームで接続が切れた() = frame("home_reconnecting", SampleWorld.appState(NOW, connected = false))

    @Test
    fun 更新があるときの札() =
        frame("drawer_update_badge", SampleWorld.appState(NOW, updates = true), start = Route.Devices(DevicesSection.Updates)) { openDrawer() }

    @Test
    fun リポジトリの絞り込み() = frame("repo_filter", SampleWorld.appState(NOW)) {
        openDrawer()
        onNodeWithContentDescription("リポジトリで絞り込む", substring = true).performClick()
    }

    @Test
    fun worktree_の行のメニュー() = frame("worktree_menu", SampleWorld.appState(NOW)) { openRowMenu() }

    @Test
    fun 名前の変更() = frame("worktree_rename", SampleWorld.appState(NOW)) {
        openRowMenu()
        onNodeWithText("名前を変更…").performClick()
    }

    @Test
    fun worktree_の削除() = frame("worktree_remove", SampleWorld.appState(NOW)) {
        openRowMenu()
        onNodeWithText("削除…").performClick()
    }

    @Test
    fun 入れ子() = frame("drawer_nested", nested(SampleWorld.appState(NOW))) { openDrawer() }

    @Test
    fun 入れ子を畳む() = frame("drawer_nested_folded", nested(SampleWorld.appState(NOW))) {
        openDrawer()
        onNodeWithContentDescription("の下を畳む", substring = true).performClick()
    }

    private fun frame(name: String, state: AppState, start: Route = Route.Home, before: ComposeUiTest.() -> Unit = {}) {
        val graph = testGraph(CoroutineScope(Dispatchers.Unconfined), start = start)
        capturePhoneScreen(name, before) { AppFrame(graph, state) }
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openDrawer() {
    onNodeWithContentDescription("サイドバーを開く").performClick()
    waitForIdle()
}

/** Web の見本と同じく、「一覧の並べ順」の worktree（fix/38-sort-order）の行の真ん中を長押しする。 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openRowMenu() {
    openDrawer()
    onNode(hasText("fix/38-sort-order")).performTouchInput { longClick() }
    waitForIdle()
}

private fun hasAnyRow() = androidx.compose.ui.test.hasAnyDescendant(hasText("fix/38-sort-order"))

/** issue-42 と issue-51 の worktree を、リポジトリのフォルダー（main）のセッションが始めたことにする。 */
private fun nested(state: AppState): AppState =
    state.startedFrom(SampleWorld.REPO, "${SampleWorld.REPO}-issue-42", "${SampleWorld.REPO}-issue-51")
