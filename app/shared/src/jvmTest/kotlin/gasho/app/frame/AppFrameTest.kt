// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.russhwolf.settings.MapSettings
import gasho.app.AppGraph
import gasho.app.GashoApp
import gasho.app.testGraph
import gasho.core.client.MemoryRegistrationStore
import gasho.core.client.Registration
import gasho.core.client.SESSION_TAB_PIN
import gasho.core.protocol.BetaFeature
import gasho.core.protocol.BetaInfo
import gasho.core.protocol.BetaStatus
import gasho.core.protocol.ClientToHub
import gasho.core.protocol.CommandResult
import gasho.core.protocol.FileContent
import gasho.core.protocol.FileStamp
import gasho.core.protocol.HubToClient
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.ReleaseChannel
import gasho.core.protocol.SessionCommand
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.WorktreeChanges
import gasho.core.state.AppStore
import gasho.core.state.route.Route
import gasho.core.state.route.SessionPanel
import gasho.core.state.worktree.RememberedWorktree
import gasho.core.state.worktree.worktreeKey
import gasho.core.testing.BackInput
import gasho.core.testing.FakeHub
import gasho.core.testing.SampleWorld
import gasho.core.testing.Screen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

internal const val FRAME_NOW = 1_796_353_200_000L
private const val NOW = FRAME_NOW

/** worktree のフォルダー（見本の gasho-app の issue-38 の worktree）。 */
private const val SORT_ORDER_PATH = "${SampleWorld.REPO}-issue-38"

/**
 * 登録してある状態からアプリを動かし、[hub] が見本の一覧（SampleWorld。ubuntu-gpu はオフライン）を送ったあとに [test] を流す。
 * 戻る操作は [back] から送る。端末の設定は [settings] に置く。窓はスマホの大きさ（393 × 852dp）、[wide] なら iPad の縦の大きさ（820 × 1180dp）にする。
 * [leave] は、履歴の一番前から戻ったときに Gasho を離れる処理（Android の Activity が渡すもの）。
 */
@OptIn(ExperimentalTestApi::class)
internal fun runFrame(
    hub: FakeHub,
    back: BackInput,
    start: Route = Route.Home,
    settings: MapSettings = MapSettings(),
    wide: Boolean = false,
    leave: (() -> Unit)? = null,
    test: ComposeUiTest.(AppGraph) -> Unit,
) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val store = AppStore(MemoryRegistrationStore(Registration(hub.server, hub.cookie)), hub, scope)
    val graph = testGraph(scope, hub, start = start, settings = settings, store = store)
    val body: ComposeUiTest.() -> Unit = {
        setContent {
            back.Attach()
            GashoApp(graph, leave)
        }
        runOnUiThread { store.start() }
        waitUntil(timeoutMillis = 5_000) { runOnUiThread { hub.socket != null } }
        runOnUiThread { hub.say(SampleWorld.snapshot(NOW, offline = true)) }
        waitUntil(timeoutMillis = 5_000) { runOnUiThread { store.state.value.synced } }
        test(graph)
    }
    try {
        val screen = if (wide) Screen.Tablet else Screen.Phone
        runDesktopComposeUiTest(width = screen.widthDp, height = screen.heightDp) { body() }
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

    /**
     * 幅の広い形では、サイドバーを押したら worktree の並びを止め（押そうとした行が動かない。Gasho#109）、外を押したら最後に
     * 使った順に戻す。Web はマウスがサイドバーの上にあるあいだ止める。
     */
    @Test
    fun 幅の広い形で_サイドバーを押すと並びを止め_外を押すと戻す() = runFrame(hub, back, Route.Plugins, wide = true) {
        fun top(text: String) = onNode(hasText(text)).fetchSemanticsNode().boundsInRoot.top
        assertTrue(top("notes") < top("spike/api"))
        onNode(hasText("worktree")).performClick()
        val spikeUsed = macStudioChanged { m ->
            m.copy(sessions = m.sessions.map { s -> if (s.sessionId == SampleWorld.Ids.HIBERNATED) s.copy(lastActivityAt = NOW) else s })
        }
        runOnUiThread { hub.say(spikeUsed) }
        waitForIdle()
        assertTrue(top("notes") < top("spike/api"), "サイドバーを押したあとは、並びを止める")

        val width = onRoot().fetchSemanticsNode().size.width
        onRoot().performTouchInput { click(Offset(width - 4f, centerY)) }
        waitForIdle()
        assertTrue(top("spike/api") < top("notes"), "外を押したら、最後に使った順に戻す")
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

    /** セッションの画面から、スマホの大きさで動かす。 */
    private fun withSession(id: String, test: ComposeUiTest.(AppGraph) -> Unit) =
        runFrame(hub, back, Route.Session(SampleWorld.MAC_STUDIO, id), test = test)

    /** 開いているセッションのタブ（[name]）を長押しして、メニューを開く。 */
    private fun ComposeUiTest.openTabMenu(name: String) {
        onNode(isSelected() and hasText(name)).performTouchInput { longClick() }
        waitForIdle()
    }

    private fun ComposeUiTest.showsPart(text: String): Boolean = onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.sentCommand(match: (SessionCommand) -> Boolean): ClientToHub.Command? =
        runOnUiThread { hub.commands().lastOrNull { match(it.command) } }

    /**
     * 見本の一覧を、タブの固定（Beta 機能）を有効にし、Mac Studio が固定を受け、[pinned] のセッションを固定した形で送り直す。
     * [extra] は、Mac Studio に足すセッション。
     */
    private fun ComposeUiTest.sayPins(vararg pinned: String, extra: List<SessionInfo> = emptyList()) {
        val feature = BetaFeature(
            id = SESSION_TAB_PIN,
            name = "セッションのタブの固定",
            description = "",
            epic = "4rtofl/Gasho.Epic#800",
            status = BetaStatus.Trial,
            default = true,
            requires = mapOf("web" to "1.90.0", "daemon" to "1.90.0"),
            on = true,
            chosen = false,
            enabled = true,
            missing = emptyList(),
        )
        val snapshot = SampleWorld.snapshot(NOW, offline = true)
        val machines = snapshot.machines.map { m ->
            if (m.id != SampleWorld.MAC_STUDIO) m else m.copy(canPinSessions = true, sessions = (m.sessions + extra).map { it.copy(pinned = (it.sessionId in pinned).takeIf { p -> p }) })
        }
        runOnUiThread { hub.say(snapshot.copy(machines = machines, beta = BetaInfo(ReleaseChannel.Beta, listOf(feature), emptyList()))) }
        waitForIdle()
    }

    // 4rtofl/Gasho.Mobile#55
    @Test
    fun タブの長押しで固定を送り_固定したタブは名前と削除のボタンを出さない() = withSession(SampleWorld.Ids.IDLE) {
        sayPins()
        openTabMenu("#38 一覧の並べ順")
        onNodeWithText("タブを固定").performClick()
        waitForIdle()
        val sent = assertNotNull(sentCommand { it is SessionCommand.SessionPin })
        assertEquals(SessionCommand.SessionPin(SampleWorld.Ids.IDLE, pinned = true), sent.command)
        runOnUiThread { hub.answer(CommandResult(ok = true), sent) }

        // パソコンの画面で固定したのと同じ一覧が届く。
        sayPins(SampleWorld.Ids.IDLE)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(isSelected() and hasContentDescription("#38 一覧の並べ順")).fetchSemanticsNodes().isNotEmpty() }
        // 名前はヘッダーに出るが、タブには出ない。
        onNode(isSelected() and hasText("#38 一覧の並べ順")).assertDoesNotExist()
        onNodeWithContentDescription("#38 一覧の並べ順 を削除").assertDoesNotExist()
        onNode(isSelected() and hasContentDescription("#38 一覧の並べ順")).performTouchInput { longClick() }
        waitForIdle()
        onNodeWithText("固定を解除").performClick()
        waitForIdle()
        assertEquals(SessionCommand.SessionPin(SampleWorld.Ids.IDLE, pinned = false), assertNotNull(sentCommand { it is SessionCommand.SessionPin }).command)
    }

    /**
     * タブの行の [names] のタブを、左から並んだ順にする（名前を出しているタブだけ）。スマホの幅では行の外にはみ出たタブの
     * `boundsInRoot` が 0 になるので、切られない位置（`positionInRoot`）で比べる。
     */
    private fun ComposeUiTest.tabsInOrder(vararg names: String): List<String> = names.sortedBy { name ->
        onNode(hasText(name) and hasAnyAncestor(hasContentDescription("この worktree のセッション"))).fetchSemanticsNode().positionInRoot.x
    }

    // 4rtofl/Gasho.Mobile#91
    @Test
    fun 固定を解除したタブは固定していないタブの先頭に並び_固定を断られたら並びを戻す() = withSession(SampleWorld.Ids.IDLE) {
        // 同じ worktree に、先に始めたセッションを 2 つ足す。始めた順は「#38 先に始めた」「#38 次に始めた」「#38 一覧の並べ順」。
        val idle = SampleWorld.snapshot(NOW, offline = true).machines.first { it.id == SampleWorld.MAC_STUDIO }.sessions.first { it.sessionId == SampleWorld.Ids.IDLE }
        val started = assertNotNull(idle.startedAt)
        val extra = listOf(
            idle.copy(sessionId = "38000000-0000-4000-8000-000000000001", name = "#38 先に始めた", startedAt = started - 2 * 3_600_000L),
            idle.copy(sessionId = "38000000-0000-4000-8000-000000000002", name = "#38 次に始めた", startedAt = started - 3_600_000L),
        )
        sayPins(SampleWorld.Ids.IDLE, extra = extra)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(isSelected() and hasContentDescription("#38 一覧の並べ順")).fetchSemanticsNodes().isNotEmpty() }
        onNode(isSelected() and hasContentDescription("#38 一覧の並べ順")).performTouchInput { longClick() }
        waitForIdle()
        onNodeWithText("固定を解除").performClick()
        waitForIdle()
        val unpin = assertNotNull(sentCommand { it is SessionCommand.SessionPin })
        runOnUiThread { hub.answer(CommandResult(ok = true), unpin) }
        sayPins(extra = extra)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(isSelected() and hasText("#38 一覧の並べ順")).fetchSemanticsNodes().isNotEmpty() }
        val unpinned = listOf("#38 一覧の並べ順", "#38 先に始めた", "#38 次に始めた")
        assertEquals(unpinned, tabsInOrder("#38 次に始めた", "#38 先に始めた", "#38 一覧の並べ順"))

        // 固定を送ると、答えを待たずに先頭へ動き、断られたら元の並びに戻る。
        onNode(hasText("#38 次に始めた") and hasAnyAncestor(hasContentDescription("この worktree のセッション"))).performScrollTo().performTouchInput { longClick() }
        waitForIdle()
        onNodeWithText("タブを固定").performClick()
        waitForIdle()
        assertEquals(listOf("#38 次に始めた", "#38 一覧の並べ順", "#38 先に始めた"), tabsInOrder(*unpinned.toTypedArray()))
        val pin = waitSent(after = unpin) { it is SessionCommand.SessionPin }
        runOnUiThread { hub.answer(CommandResult(ok = false, error = "このセッションは一覧にありません。"), pin) }
        waitUntil(timeoutMillis = 5_000) { tabsInOrder(*unpinned.toTypedArray()) == unpinned }
        assertTrue(shows("「#38 次に始めた」：このセッションは一覧にありません。"))
    }

    // 4rtofl/Gasho.Epic#801
    @Test
    fun 固定を断られたタブだけを戻し_答えを待つあいだに解除したタブは固定していないタブの先頭に残す() = withSession(SampleWorld.Ids.IDLE) {
        // 始めた順は「#38 先に始めた」「#38 次に始めた」「#38 一覧の並べ順」で、「#38 一覧の並べ順」を固定してある。
        val idle = SampleWorld.snapshot(NOW, offline = true).machines.first { it.id == SampleWorld.MAC_STUDIO }.sessions.first { it.sessionId == SampleWorld.Ids.IDLE }
        val started = assertNotNull(idle.startedAt)
        val extra = listOf(
            idle.copy(sessionId = "38000000-0000-4000-8000-000000000001", name = "#38 先に始めた", startedAt = started - 2 * 3_600_000L),
            idle.copy(sessionId = "38000000-0000-4000-8000-000000000002", name = "#38 次に始めた", startedAt = started - 3_600_000L),
        )
        sayPins(SampleWorld.Ids.IDLE, extra = extra)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(isSelected() and hasContentDescription("#38 一覧の並べ順")).fetchSemanticsNodes().isNotEmpty() }

        // 「#38 次に始めた」の固定の答えを待つあいだに、「#38 一覧の並べ順」の固定を解除する。
        onNode(hasText("#38 次に始めた") and hasAnyAncestor(hasContentDescription("この worktree のセッション"))).performScrollTo().performTouchInput { longClick() }
        waitForIdle()
        onNodeWithText("タブを固定").performClick()
        waitForIdle()
        val refused = waitSent { it is SessionCommand.SessionPin }
        onNode(isSelected() and hasContentDescription("#38 一覧の並べ順")).performTouchInput { longClick() }
        waitForIdle()
        onNodeWithText("固定を解除").performClick()
        waitForIdle()
        val unpin = waitSent(after = refused) { it is SessionCommand.SessionPin }
        runOnUiThread { hub.answer(CommandResult(ok = true), unpin) }
        sayPins(extra = extra)
        waitUntil(timeoutMillis = 5_000) { onAllNodes(isSelected() and hasText("#38 一覧の並べ順")).fetchSemanticsNodes().isNotEmpty() }
        val names = arrayOf("#38 一覧の並べ順", "#38 先に始めた", "#38 次に始めた")
        assertEquals(listOf("#38 一覧の並べ順", "#38 次に始めた", "#38 先に始めた"), tabsInOrder(*names))

        runOnUiThread { hub.answer(CommandResult(ok = false, error = "このセッションは一覧にありません。"), refused) }
        waitUntil(timeoutMillis = 5_000) { shows("「#38 次に始めた」：このセッションは一覧にありません。") }
        waitForIdle()
        assertEquals(names.toList(), tabsInOrder(*names))
    }

    @Test
    fun セッションの名前は_前後の空白を除いて送り_知らせがあれば閉じずに出す() = withSession(SampleWorld.Ids.IDLE) {
        openTabMenu("#38 一覧の並べ順")
        onNodeWithText("名前を変更…").performClick()
        waitForIdle()
        onNodeWithText("変更する").assertIsNotEnabled()
        onNodeWithContentDescription("名前").performTextReplacement("  並べ順の修正  ")
        onNodeWithText("変更する").performClick()
        waitUntil(timeoutMillis = 5_000) { shows("変更しています…") }
        val sent = assertNotNull(sentCommand { it is SessionCommand.SessionRename })
        assertEquals(SessionCommand.SessionRename(SampleWorld.Ids.IDLE, "並べ順の修正"), sent.command)

        runOnUiThread { hub.answer(CommandResult(ok = true, warning = "Claude Code には、作業が終わってから伝えます。"), sent) }
        waitUntil(timeoutMillis = 5_000) { shows("名前を変えました。") }
        assertTrue(shows("Claude Code には、作業が終わってから伝えます。"))
        onNodeWithText("閉じる").performClick()
        waitForIdle()
        assertTrue(!shows("名前を変えました。"))
    }

    @Test
    fun フォークは_のフォークの名前で始め_始まったら新しいセッションを開いて閉じる() = withSession(SampleWorld.Ids.IDLE) { graph ->
        openTabMenu("#38 一覧の並べ順")
        onNodeWithText("フォーク…").performClick()
        waitForIdle()
        onNodeWithContentDescription("新しいセッションの名前").assert(hasText("#38 一覧の並べ順 のフォーク"))
        onNodeWithText("フォークする").performClick()
        waitUntil(timeoutMillis = 5_000) { shows("起動しています…") }
        val first = assertNotNull(sentCommand { it is SessionCommand.SessionFork })
        assertEquals(SessionCommand.SessionFork(SampleWorld.Ids.IDLE, "#38 一覧の並べ順 のフォーク"), first.command)
        runOnUiThread { hub.answer(CommandResult(ok = false), first) }
        waitUntil(timeoutMillis = 5_000) { shows("フォークできませんでした。") }

        onNodeWithText("フォークする").performClick()
        waitUntil(timeoutMillis = 5_000) { sentCommand { it is SessionCommand.SessionFork } != first }
        runOnUiThread { hub.answer(CommandResult(ok = true, sessionId = "forked"), sentCommand { it is SessionCommand.SessionFork }) }
        waitUntil(timeoutMillis = 5_000) { !shows("フォークする") }
        assertEquals(Route.Session(SampleWorld.MAC_STUDIO, "forked"), graph.navigator.current)
    }

    private fun ComposeUiTest.waitSent(after: ClientToHub.Command? = null, match: (SessionCommand) -> Boolean): ClientToHub.Command {
        waitUntil(timeoutMillis = 5_000) { sentCommand(match).let { it != null && it != after } }
        return assertNotNull(sentCommand(match))
    }

    /** ホームの「新しいセッション」で欄を開く（スマホの大きさ）。 */
    private fun withLaunch(test: ComposeUiTest.(AppGraph) -> Unit) = runFrame(hub, back) { graph ->
        onNodeWithText("新しいセッション").performClick()
        waitForIdle()
        test(graph)
    }

    @Test
    fun 新しいセッションは_名前の前後の空白を除いて送り_信頼を聞かれたら信頼を付けて送り直し_始まったら開く() = withLaunch { graph ->
        onNodeWithContentDescription("名前（任意。公式アプリにこの名前で出ます）").performTextInput("  調査  ")
        onNodeWithText("起動する").performScrollTo().performClick()
        val first = waitSent { it is SessionCommand.SessionLaunch }
        assertEquals(SessionCommand.SessionLaunch(cwd = SampleWorld.REPO, name = "調査"), first.command)

        runOnUiThread { hub.answer(CommandResult(ok = false, needsTrust = true, trustWarnings = emptyList()), first) }
        waitUntil(timeoutMillis = 5_000) { shows("信頼して起動する") }
        onNodeWithText("信頼して起動する").performScrollTo().performClick()
        val second = waitSent(after = first) { it is SessionCommand.SessionLaunch }
        assertEquals(SessionCommand.SessionLaunch(cwd = SampleWorld.REPO, name = "調査", trust = true), second.command)

        runOnUiThread { hub.answer(CommandResult(ok = true, sessionId = "started"), second) }
        waitUntil(timeoutMillis = 5_000) { graph.navigator.current == Route.Session(SampleWorld.MAC_STUDIO, "started") }
        assertTrue(!showsPart("新しいセッションを起動する"))
    }

    @Test
    fun 新しいフォルダーを作ると_そのフォルダーを選び_そこで起動する() = withLaunch {
        onNodeWithText("新しいフォルダー").performClick()
        onNodeWithContentDescription("選んだフォルダーの中に作るフォルダーの名前").performTextInput("ws")
        onNodeWithText("作る").performScrollTo().performClick()
        val made = waitSent { it is SessionCommand.FolderCreate }
        assertEquals(SessionCommand.FolderCreate(SampleWorld.REPO, "ws"), made.command)

        runOnUiThread { hub.answer(CommandResult(ok = true, path = "${SampleWorld.REPO}/ws"), made) }
        waitUntil(timeoutMillis = 5_000) { shows("フォルダーを作って、選びました") }
        onNodeWithText("起動する").performScrollTo().performClick()
        val launch = waitSent { it is SessionCommand.SessionLaunch }
        assertEquals("${SampleWorld.REPO}/ws", (launch.command as SessionCommand.SessionLaunch).cwd)
    }

    @Test
    fun セッションのある_worktree_の画面はセッションに置き換わり_覚えている_worktree_はサイドバーから外せる() = runFrame(hub, back) { graph ->
        runOnUiThread { graph.navigator.go(Route.Worktree(SampleWorld.MAC_STUDIO, SORT_ORDER_PATH)) }
        waitUntil(timeoutMillis = 5_000) { graph.navigator.current is Route.Session }
        assertEquals(listOf(Route.Home, Route.Session(SampleWorld.MAC_STUDIO, SampleWorld.Ids.IDLE)), graph.navigator.history.value)

        val old = RememberedWorktree(SampleWorld.MAC_STUDIO, "/Users/me/work/old-spike", label = "old-spike", subfolders = false)
        runOnUiThread {
            graph.worktreeList.remember(listOf(old))
            graph.navigator.go(Route.Worktree(old.machine, old.path))
        }
        onNodeWithText("サイドバーから外す").performClick()
        waitUntil(timeoutMillis = 5_000) { graph.navigator.current == Route.Home }
        assertEquals(3, graph.navigator.history.value.size)
        assertTrue(graph.worktreeList.saved.value.remembered.none { it.path == old.path })
    }

    /** ドロワーの絞り込みの横のボタンで clone のダイアログを開き、cli/cli を clone する（clone 先は最初の候補の /Users/me/notes）。 */
    private fun ComposeUiTest.startClone() {
        openDrawer()
        onNodeWithContentDescription("リポジトリを clone").performClick()
        waitForIdle()
        onNodeWithContentDescription("clone するリポジトリ").performTextInput("cli/cli")
        onNodeWithText("clone する").performClick()
    }

    /** Gasho.Web の App.tsx の `onCloned` の写し。 */
    @Test
    fun clone_して登録したら閉じ_ほかのリポジトリに絞り込んでいれば_新しいリポジトリも出す() = runFrame(hub, back) { graph ->
        val gashoApp = worktreeKey(SampleWorld.MAC_STUDIO, SampleWorld.REPO)
        runOnUiThread { graph.worktreeList.setRepoKeys(listOf(gashoApp)) }
        startClone()
        val cloned = waitSent { it is SessionCommand.RepoClone }
        assertEquals(SessionCommand.RepoClone(parent = "/Users/me/notes", repo = "cli/cli"), cloned.command)

        runOnUiThread { hub.answer(CommandResult(ok = true, path = "/Users/me/notes/cli"), cloned) }
        val registered = waitSent { it is SessionCommand.RepoRegister }
        assertEquals(SessionCommand.RepoRegister("/Users/me/notes/cli"), registered.command)

        runOnUiThread { hub.answer(CommandResult(ok = true, path = "/Users/me/notes/cli"), registered) }
        waitUntil(timeoutMillis = 5_000) { !shows("clone する") }
        assertEquals(listOf(gashoApp, worktreeKey(SampleWorld.MAC_STUDIO, "/Users/me/notes/cli")), graph.worktreeList.saved.value.repoKeys)
    }

    @Test
    fun clone_の途中で_Gasho_サーバーとの接続が切れたら_clone_できたか分からないと出す() = runFrame(hub, back) {
        startClone()
        waitSent { it is SessionCommand.RepoClone }
        runOnUiThread { hub.drop() }
        waitUntil(timeoutMillis = 5_000) { shows("clone できたか分かりません") }
        assertTrue(showsPart("clone の途中で Gasho サーバーとの接続が切れました。"))
    }

    @Test
    fun セッションを始められない_working_server_では_フォークを押せない() = withSession(SampleWorld.Ids.IDLE) { graph ->
        runOnUiThread { hub.say(macStudioChanged { it.copy(canLaunch = false) }) }
        waitUntil(timeoutMillis = 5_000) { runOnUiThread { graph.store.state.value.machines.first { it.id == SampleWorld.MAC_STUDIO }.canLaunch == false } }
        openTabMenu("#38 一覧の並べ順")
        onNodeWithText("名前を変更…").assertIsEnabled()
        onNodeWithText("フォーク…").assertIsNotEnabled()
    }

    /** Gasho.Web b324e26 の写し。 */
    @Test
    fun 過去の会話の一覧は_開いているあいだにつながり直したら読み直す() = withSession(SampleWorld.Ids.IDLE) { graph ->
        runOnUiThread { hub.drop() }
        waitUntil(timeoutMillis = 5_000) { runOnUiThread { !graph.store.state.value.connected } }
        onNodeWithContentDescription("過去の会話").performClick()
        waitUntil(timeoutMillis = 5_000) { shows("Gasho サーバーにつながっていません。") }

        waitUntil(timeoutMillis = 10_000) { runOnUiThread { hub.sockets.size == 2 && hub.socket != null } }
        runOnUiThread { hub.say(SampleWorld.snapshot(NOW, offline = true)) }
        waitUntil(timeoutMillis = 5_000) { shows("読み込んでいます…") }
        assertTrue(!shows("Gasho サーバーにつながっていません。"))
        runOnUiThread { hub.answer(CommandResult(ok = true, history = SampleWorld.history(NOW)), sentCommand { it is SessionCommand.SessionHistory }) }
        waitUntil(timeoutMillis = 5_000) { shows("ログインの API を決める") }
    }

    @Test
    fun 休止から戻れなかったら_もう一度再開を送り_失敗の理由は休止の状態が変わるまで出す() = withSession(SampleWorld.Ids.HIBERNATED) {
        fun failed(error: String) = macStudioChanged { m ->
            m.copy(sessions = m.sessions.map { if (it.sessionId == SampleWorld.Ids.HIBERNATED) it.copy(resumeError = error) else it })
        }
        runOnUiThread { hub.say(failed("ENOENT")) }
        waitUntil(timeoutMillis = 5_000) { showsPart("再開できませんでした：ENOENT") }
        onNodeWithText("もう一度再開").performClick()
        waitUntil(timeoutMillis = 5_000) { sentCommand { it == SessionCommand.SessionWake(SampleWorld.Ids.HIBERNATED) } != null }
        runOnUiThread { hub.answer(CommandResult(ok = false, error = "まだ戻れません。"), sentCommand { it is SessionCommand.SessionWake }) }
        waitUntil(timeoutMillis = 5_000) { shows("まだ戻れません。") }

        // 頼んだあとに、別の理由で戻れなかった: 頼んで来た失敗の代わりに、こちらを出す。
        runOnUiThread { hub.say(failed("EACCES")) }
        waitUntil(timeoutMillis = 5_000) { showsPart("再開できませんでした：EACCES") }
        assertTrue(!shows("まだ戻れません。"))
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

    /** 作業中のセッションのパネル [panel] を、スマホの大きさで開く。 */
    private fun withPanel(panel: SessionPanel, test: ComposeUiTest.(AppGraph) -> Unit) =
        runFrame(hub, back, Route.Session(SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY, panel), test = test)

    @Test
    fun 新しいファイルは空で作ってから開き_書いたものを作った版の上に保存する() = withPanel(SessionPanel.Files(null)) { graph ->
        onNodeWithText("新しいファイル").performClick()
        waitForIdle()
        onNodeWithContentDescription("新しいファイルの名前（このフォルダーに作ります）").performTextInput("memo.md")
        onNodeWithText("作る").performClick()
        val create = waitSent { it is SessionCommand.FileWrite }
        assertEquals(SessionCommand.FileWrite(SampleWorld.Ids.BUSY, "memo.md", "", create = true), create.command)
        runOnUiThread { hub.answer(CommandResult(ok = true, written = FileStamp(hash = "h1", size = 0, mtime = NOW)), create) }
        waitUntil(timeoutMillis = 5_000) { shows("保存") }
        assertEquals(Route.Session(SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY, SessionPanel.File("memo.md")), graph.navigator.current)

        onNodeWithContentDescription("ファイルの内容").performTextInput("# メモ\n")
        onNodeWithText("保存").performClick()
        val save = waitSent(after = create) { it is SessionCommand.FileWrite }
        assertEquals(SessionCommand.FileWrite(SampleWorld.Ids.BUSY, "memo.md", "# メモ\n", baseHash = "h1"), save.command)
    }

    @Test
    fun 保存は読んだ版の上に_ファイルの改行で送り_断られたら上書きは版を付けずに送る() = withPanel(SessionPanel.File("a.ts")) {
        val file = FileContent(path = "a.ts", size = 3, mtime = NOW, hash = "h1", text = "a\r\n", writable = true)
        runOnUiThread { hub.say(HubToClient.File(SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY, "a.ts", file)) }
        waitUntil(timeoutMillis = 5_000) { shows("編集") }
        onNodeWithText("編集").performClick()
        waitForIdle()
        onNodeWithContentDescription("ファイルの内容").performTextInput("b")
        onNodeWithText("保存").performClick()
        val first = waitSent { it is SessionCommand.FileWrite }
        assertEquals(SessionCommand.FileWrite(SampleWorld.Ids.BUSY, "a.ts", "a\r\nb", baseHash = "h1"), first.command)

        runOnUiThread { hub.answer(CommandResult(ok = false, conflict = true), first) }
        waitUntil(timeoutMillis = 5_000) { shows("上書きして保存") }
        onNodeWithText("上書きして保存").performClick()
        val second = waitSent(after = first) { it is SessionCommand.FileWrite }
        assertEquals(SessionCommand.FileWrite(SampleWorld.Ids.BUSY, "a.ts", "a\r\nb", baseHash = null), second.command)
    }

    /** 作業中のセッションのファイル a.ts（`a` の 1 行）を送り、編集を押して [typed] を足す。 */
    private fun ComposeUiTest.editA(typed: String) {
        val file = FileContent(path = "a.ts", size = 2, mtime = NOW, hash = "h1", text = "a\n", writable = true)
        runOnUiThread { hub.say(HubToClient.File(SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY, "a.ts", file)) }
        waitUntil(timeoutMillis = 5_000) { shows("編集") }
        onNodeWithText("編集").performClick()
        waitForIdle()
        onNodeWithContentDescription("ファイルの内容").performTextInput(typed)
        waitForIdle()
    }

    @Test
    fun 戻る操作で前の画面に戻っても_書きかけのファイルは残る() =
        runFrame(hub, back, Route.Session(SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY)) { graph ->
            val file = Route.Session(SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY, SessionPanel.File("a.ts"))
            runOnUiThread { graph.navigator.go(file) }
            editA("b")
            runOnUiThread { back.complete() }
            waitForIdle()
            assertEquals(Route.Session(SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY), graph.navigator.current)

            runOnUiThread { graph.navigator.go(file) }
            waitUntil(timeoutMillis = 5_000) { shows("未保存の変更があります") }
            onNodeWithText("保存").performClick()
            val save = waitSent { it is SessionCommand.FileWrite }
            assertEquals(SessionCommand.FileWrite(SampleWorld.Ids.BUSY, "a.ts", "a\nb", baseHash = "h1"), save.command)
        }

    /** Android は、履歴の一番前から戻ると Gasho を離れる。保存していないファイルがあれば、Web の `beforeunload` と同じく聞く。 */
    @Test
    fun 保存していないファイルがあれば_履歴の一番前から戻ってGashoを離れる前に聞く() {
        var left = 0
        runFrame(hub, back, Route.Session(SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY, SessionPanel.File("a.ts")), leave = { left++ }) {
            editA("b")
            runOnUiThread { back.complete() }
            waitUntil(timeoutMillis = 5_000) { shows("Gasho を離れますか？") }
            onNodeWithText("キャンセル").performClick()
            waitForIdle()
            assertEquals(0, left)
            assertTrue(shows("未保存の変更があります"))

            runOnUiThread { back.complete() }
            waitUntil(timeoutMillis = 5_000) { shows("Gasho を離れますか？") }
            onNodeWithText("離れる").performClick()
            waitForIdle()
            assertEquals(1, left)
        }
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

/** 見本の一覧（[runFrame] が最初に送るもの）の mac-studio を、[change] で変えたもの。 */
private fun macStudioChanged(change: (MachineInfo) -> MachineInfo): HubToClient.Snapshot {
    val snapshot = SampleWorld.snapshot(NOW, offline = true)
    return snapshot.copy(machines = snapshot.machines.map { if (it.id == SampleWorld.MAC_STUDIO) change(it) else it })
}

