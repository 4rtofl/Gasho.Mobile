package gasho.app.frame

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.russhwolf.settings.MapSettings
import gasho.app.AppGraph
import gasho.app.GashoApp
import gasho.app.testGraph
import gasho.core.client.MemoryRegistrationStore
import gasho.core.client.Registration
import gasho.core.protocol.ClientToHub
import gasho.core.protocol.CommandResult
import gasho.core.protocol.SessionCommand
import gasho.core.protocol.WorktreeChanges
import gasho.core.state.AppStore
import gasho.core.state.route.Route
import gasho.core.testing.BackInput
import gasho.core.testing.FakeHub
import gasho.core.testing.Phone
import gasho.core.testing.SampleWorld
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal const val FRAME_NOW = 1_796_353_200_000L
private const val NOW = FRAME_NOW

/** worktree のフォルダー（見本の gasho-app の issue-38 の worktree）。 */
private const val SORT_ORDER_PATH = "${SampleWorld.REPO}-issue-38"

/**
 * 登録してある状態からアプリを動かし、[hub] が見本の一覧（SampleWorld。ubuntu-gpu はオフライン）を送ったあとに [test] を流す。
 * 戻る操作は [back] から送る。端末の設定は [settings] に置く。[phone] なら、窓をスマホの大きさ（393 × 852dp）にする。
 */
@OptIn(ExperimentalTestApi::class)
internal fun runFrame(
    hub: FakeHub,
    back: BackInput,
    start: Route = Route.Home,
    settings: MapSettings = MapSettings(),
    phone: Boolean = false,
    test: ComposeUiTest.(AppGraph) -> Unit,
) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val store = AppStore(MemoryRegistrationStore(Registration(hub.server, hub.cookie)), hub, scope)
    val graph = testGraph(scope, hub, start = start, settings = settings, store = store)
    val body: ComposeUiTest.() -> Unit = {
        setContent {
            back.Attach()
            GashoApp(graph)
        }
        runOnUiThread { store.start() }
        waitUntil(timeoutMillis = 5_000) { runOnUiThread { hub.socket != null } }
        runOnUiThread { hub.say(SampleWorld.snapshot(NOW, offline = true)) }
        waitUntil(timeoutMillis = 5_000) { runOnUiThread { store.state.value.synced } }
        test(graph)
    }
    try {
        if (phone) runDesktopComposeUiTest(width = Phone.WIDTH_DP, height = Phone.HEIGHT_DP) { body() } else runComposeUiTest { body() }
    } finally {
        scope.cancel()
    }
}

/**
 * アプリの枠（上のバー・ドロワー・行のメニュー・名前の変更と削除）を、偽の hub（FakeHub）を相手に動かす。
 * 登録してある状態から始め、hub が見本の一覧（SampleWorld）を送ったあとに操作する。
 */
@OptIn(ExperimentalTestApi::class)
class AppFrameTest {
    private val hub = FakeHub()
    private val back = BackInput()

    private fun withFrame(start: Route = Route.Home, test: ComposeUiTest.(AppGraph) -> Unit) = runFrame(hub, back, start, test = test)

    private fun ComposeUiTest.shows(text: String): Boolean = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.drawerOpen(): Boolean = shows("fix/38-sort-order")

    @Test
    fun 行を押すと_その画面を開いて_ドロワーを閉じる() = withFrame { graph ->
        openDrawer()
        assertTrue(drawerOpen())
        onNode(hasText("notes")).performClick()
        waitForIdle()

        assertEquals(Route.Session(SampleWorld.MAC_STUDIO, SampleWorld.Ids.EMPTY), graph.navigator.current, "notes のセッションを開く")
        assertTrue(!drawerOpen())
    }

    @Test
    fun ドロワーの後ろを押すと閉じる() = withFrame {
        openDrawer()
        val width = onRoot().fetchSemanticsNode().size.width
        onRoot().performTouchInput { click(Offset(width - 4f, centerY)) }
        waitForIdle()
        assertTrue(!drawerOpen())
    }

    @Test
    fun 戻る操作は_メニュー_ドロワー_前の画面の順に閉じる() = withFrame(start = Route.Home) { graph ->
        runOnUiThread { graph.navigator.go(Route.Plugins) }
        openRowMenu()
        assertTrue(shows("名前を変更…"))

        runOnUiThread { back.complete() }
        waitForIdle()
        assertTrue(!shows("名前を変更…"), "メニューを閉じる")
        assertTrue(drawerOpen(), "ドロワーは開いたまま")
        assertEquals(Route.Plugins, graph.navigator.current)

        runOnUiThread { back.complete() }
        waitForIdle()
        assertTrue(!drawerOpen(), "ドロワーを閉じる")
        assertEquals(Route.Plugins, graph.navigator.current)

        runOnUiThread { back.complete() }
        waitForIdle()
        assertEquals(Route.Home, graph.navigator.current, "前の画面に戻る")
    }

    @Test
    fun 名前を変えると_Gasho_サーバーに送り_答えを待ってから閉じる() = withFrame {
        openRowMenu()
        onNodeWithText("名前を変更…").performClick()
        waitForIdle()
        onNodeWithText("変更する").assertIsNotEnabled()
        onNodeWithContentDescription("名前").performTextInput("並べ順")
        onNodeWithText("変更する").assertIsEnabled().performClick()
        waitUntil(timeoutMillis = 5_000) { shows("変更しています…") }

        val sent = runOnUiThread { hub.sent.filterIsInstance<ClientToHub.WorktreeName>().single() }
        assertEquals(SampleWorld.MAC_STUDIO, sent.machine)
        assertEquals(SORT_ORDER_PATH, sent.path)
        assertEquals("並べ順", sent.name)

        runOnUiThread { hub.answer(CommandResult(ok = false, error = "名前が長すぎます。")) }
        waitUntil(timeoutMillis = 5_000) { shows("名前が長すぎます。") }
        onNodeWithText("変更する").performClick()
        waitUntil(timeoutMillis = 5_000) { shows("変更しています…") }
        runOnUiThread { hub.answer(CommandResult(ok = true)) }
        waitUntil(timeoutMillis = 5_000) { !shows("名前を変更") }
    }

    @Test
    fun 削除は_消える変更があれば止まり_もう一度押すと捨てて消す() = withFrame { graph ->
        runOnUiThread { graph.navigator.go(Route.Worktree(SampleWorld.MAC_STUDIO, SORT_ORDER_PATH)) }
        openRowMenu()
        onNodeWithText("削除…").performClick()
        waitForIdle()
        assertTrue(shows("worktree を削除しますか？"))
        onNodeWithText("削除する").performClick()
        waitUntil(timeoutMillis = 5_000) { shows("削除しています…") }

        val first = runOnUiThread { hub.commands().last() }
        assertEquals(SessionCommand.WorktreeRemove(path = SORT_ORDER_PATH, branch = "fix/38-sort-order"), first.command)
        runOnUiThread { hub.answer(CommandResult(ok = false, error = "changes", changes = WorktreeChanges(uncommitted = 2, unpushed = 1))) }
        waitUntil(timeoutMillis = 5_000) { shows("未コミットの変更 2 件、push していない commit 1 件があるため、削除していません。削除すると、これらは失われます。") }

        onNodeWithText("変更を捨てて削除").performClick()
        waitUntil(timeoutMillis = 5_000) { runOnUiThread { hub.commands().size } == 2 }
        val second = runOnUiThread { hub.commands().last() }
        assertEquals(SessionCommand.WorktreeRemove(path = SORT_ORDER_PATH, branch = "fix/38-sort-order", force = true), second.command)
        runOnUiThread { hub.answer(CommandResult(ok = true, warning = "ブランチは消せませんでした。")) }
        waitUntil(timeoutMillis = 5_000) { !shows("worktree を削除しますか？") }

        // 消した worktree を出していたので、ホームに入れ替え、注意を画面の上に出す（Web と同じく、ドロワーは開いたまま）。
        assertEquals(listOf<Route>(Route.Home), graph.navigator.history.value)
        assertTrue(drawerOpen())
        assertTrue(graph.worktreeList.saved.value.remembered.none { it.path == SORT_ORDER_PATH }, "消した worktree を忘れる")
        runOnUiThread { back.complete() }
        waitForIdle()
        assertTrue(shows("ブランチは消せませんでした。"))
        onNodeWithContentDescription("閉じる").performClick()
        waitForIdle()
        assertTrue(!shows("ブランチは消せませんでした。"))
    }

    @Test
    fun 外を押しても削除のダイアログは閉じず_キャンセルで閉じる() = withFrame {
        openRowMenu()
        onNodeWithText("削除…").performClick()
        waitForIdle()
        onRoot().performTouchInput { click(Offset(4f, 4f)) }
        waitForIdle()
        assertTrue(shows("worktree を削除しますか？"))
        onNodeWithText("キャンセル").performClick()
        waitForIdle()
        assertTrue(!shows("worktree を削除しますか？"))
    }

    @Test
    fun 読み上げの操作で行を下に移すと_並びを覚える() = withFrame { graph ->
        openDrawer()
        onNode(hasText("feat/42-login-error")).performCustomAccessibilityActionWithLabel("下に移す")
        waitForIdle()
        val order = graph.worktreeList.saved.value.order.orEmpty()
        assertTrue(
            order.indexOfFirst { it.endsWith("-issue-42") } > order.indexOfFirst { it.endsWith(SampleWorld.REPO) },
            "feat/42 を、すぐ下の main（gasho-app）の下にする: $order",
        )
    }

    @Test
    fun つまみを下へ動かすと_越えた行の下に並べ替えて覚える() = withFrame { graph ->
        openDrawer()
        val row = onNode(hasText("feat/42-login-error")).fetchSemanticsNode().boundsInRoot
        val below = onNode(hasText("feat/51-notify")).fetchSemanticsNode().boundsInRoot
        // つまみは行の右（幅 28dp）。テストの画面は 1dp = 1px。
        val grip = Offset(row.right + 14f, row.center.y)
        onRoot().performTouchInput {
            down(grip)
            val steps = 20
            repeat(steps) { moveBy(Offset(0f, (below.center.y - row.center.y + 4f) / steps)) }
            up()
        }
        waitForIdle()
        val order = graph.worktreeList.saved.value.order.orEmpty()
        val at = { suffix: String -> order.indexOfFirst { it.endsWith(suffix) } }
        assertTrue(at("-issue-42") > at("-issue-51"), "feat/42 を feat/51 の下にする: $order")
        assertTrue(at(SampleWorld.REPO) < at("-issue-51"), "越えた main（gasho-app）は上に動く: $order")
    }

    @Test
    fun リポジトリで絞り込むと_そのリポジトリの行だけを出す() = withFrame { graph ->
        openDrawer()
        assertTrue(shows("ml · ubuntu-gpu"))
        onNodeWithContentDescription("リポジトリで絞り込む", substring = true).performClick()
        waitForIdle()
        // 絞り込みのメニューの「gasho-app」のチェック（行の説明にも同じ字があるので、チェックの付く項目から探す）。
        onNode(hasText("gasho-app", substring = true) and isToggleable()).performClick()
        waitForIdle()
        assertTrue(graph.worktreeList.saved.value.repoKeys.isNotEmpty())
        // チェックを変えてもメニューは閉じない。戻る操作で閉じてから、一覧を見る。
        assertTrue(shows("worktree を入れ子にする"))
        runOnUiThread { back.complete() }
        waitForIdle()
        assertTrue(shows("fix/38-sort-order"))
        assertTrue(!shows("ml · ubuntu-gpu"), "ubuntu-gpu の ml の行を出さない")
    }

    @Test
    fun 行のメニューで_外を押すと閉じる() = withFrame {
        openRowMenu()
        onRoot().performTouchInput { click(Offset(4f, 4f)) }
        waitForIdle()
        assertNull(onAllNodes(hasText("名前を変更…")).fetchSemanticsNodes().firstOrNull())
        assertTrue(drawerOpen())
    }
}
