// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import gasho.core.protocol.CommandResult
import gasho.core.protocol.GashoNotification
import gasho.core.protocol.Hibernation
import gasho.core.protocol.MachineHookEvent
import gasho.core.protocol.MachineMemory
import gasho.core.protocol.NotificationKind
import gasho.core.protocol.SessionCommand
import gasho.core.protocol.SessionStatus
import gasho.core.state.AppState
import gasho.core.state.Auth
import gasho.core.testing.SampleWorld
import gasho.core.testing.Screen
import kotlin.test.Test

private const val NOW = SHOT_NOW
private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE
private const val DAY = 24 * HOUR

/**
 * 回 3 のホームを、Web の見本と同じ大きさで描く（docs/screens.md の「3. ホーム（1）」）。
 * 見本: 10-home-empty、11-home、11-home-scroll-1〜4、13-home-notifications。最初の snapshot の前・セッションが無い・
 * セッションと通知が多い（休止から再開中、メモリの「注意」、更新できる gasho-daemon、送った指示の線のグラフ）は、
 * Web の見本が無いので、アプリの画像だけを残す。
 */
@OptIn(ExperimentalTestApi::class)
class HomeScreenshotTest {
    /** 幅の広い形（見本の 70-home-ipad・70-home-ipad-land）。サイドバーが左に出る。 */
    @Test
    fun ホーム_iPad() = captureFrame("home_ipad", SampleWorld.appState(NOW, offline = true), screen = Screen.Tablet)

    @Test
    fun ホーム_iPad_横() = captureFrame("home_ipad_land", SampleWorld.appState(NOW, offline = true), screen = Screen.TabletLand)

    @Test
    fun ホーム() = captureFrame("home", SampleWorld.appState(NOW, offline = true))

    @Test
    fun ホームを下へ_1() = captureFrame("home_scroll_1", SampleWorld.appState(NOW, offline = true)) { scrollHome(1) }

    @Test
    fun ホームを下へ_2() = captureFrame("home_scroll_2", SampleWorld.appState(NOW, offline = true)) { scrollHome(2) }

    @Test
    fun ホームを下へ_3() = captureFrame("home_scroll_3", SampleWorld.appState(NOW, offline = true)) { scrollHome(3) }

    @Test
    fun ホームを下へ_4() = captureFrame("home_scroll_4", SampleWorld.appState(NOW, offline = true)) { scrollHome(4) }

    @Test
    fun working_server_が無い() = captureFrame("home_empty", SampleWorld.empty(NOW))

    /** Web の見本と同じく、mac-studio だけの状態で、通知の「すべて表示」を画面の縦の真ん中へ動かしてから押す。 */
    @Test
    fun 通知をすべて表示() = captureFrame("home_notifications", SampleWorld.appState(NOW)) { centerAndClick("すべて表示") }

    @Test
    fun 最初の_snapshot_の前() = captureFrame("home_before_snapshot", AppState(auth = Auth.Registered, connected = true))

    @Test
    fun セッションが無い() = captureFrame("home_no_sessions", noSessions(SampleWorld.appState(NOW, offline = true)))

    @Test
    fun セッションと通知が多い() = captureFrame("home_more", more(SampleWorld.appState(NOW, offline = true, updates = true)))

    @Test
    fun セッションと通知が多いときの下() =
        captureFrame("home_more_scroll", more(SampleWorld.appState(NOW, offline = true, updates = true))) { scrollHome(1) }

    @Test
    fun セッションをすべて表示() =
        captureFrame("home_more_sessions", more(SampleWorld.appState(NOW, offline = true, updates = true))) { centerAndClick("すべて表示（12）") }

    /**
     * 回 8 の新しいセッションの欄（docs/screens.md の「8. worktree の画面、新しいセッション」）。見本: 51-launch。
     * 道具・clone のあと・信頼の問い・始められなかった・始まったが伝えることがある、は Web の見本が無いので、アプリの画像だけを残す。
     */
    private fun launch(name: String, answer: ((SessionCommand) -> CommandResult?)? = null, then: ComposeUiTest.() -> Unit = {}) =
        captureFrame(name, SampleWorld.appState(NOW), answer = answer) {
            onNodeWithText("新しいセッション").performClick()
            waitForIdle()
            then()
        }

    @Test
    fun 新しいセッションの欄() = launch("launch")

    @Test
    fun 新しいフォルダーを作る() = launch("launch_folder") {
        onNodeWithText("新しいフォルダー").performClick()
        onNodeWithContentDescription("選んだフォルダーの中に作るフォルダーの名前").performTextInput("my-workspace")
        waitForIdle()
    }

    @Test
    fun clone_したあと() = launch(
        "launch_cloned",
        answer = { c -> if (c is SessionCommand.RepoClone) CommandResult(ok = true, path = "${SampleWorld.REPO}/cli") else null },
    ) {
        onNodeWithText("GitHub から clone").performClick()
        onNodeWithContentDescription("リポジトリ（owner/name か、GitHub の URL）").performTextInput("cli/cli")
        onNodeWithText("clone する").performClick()
        waitUntil(timeoutMillis = 5_000) { shows("cli/cli を clone しました") }
        scrollHomeTo(hasText("新しいセッションを起動する"))
    }

    /** Claude Code の注意は、Gasho.Web の e2e（launch.spec.ts）と同じ文。 */
    @Test
    fun 信頼するかの問い() = launch(
        "launch_trust",
        answer = { c ->
            if (c is SessionCommand.SessionLaunch) CommandResult(ok = false, needsTrust = true, trustWarnings = listOf("このフォルダーの .mcp.json に MCP サーバーがあります。")) else null
        },
    ) {
        onNodeWithText("起動する").performClick()
        waitUntil(timeoutMillis = 5_000) { shows("信頼して起動する") }
        scrollHomeTo(hasText("このフォルダーは、まだ Claude Code に信頼されていません"), margin = 200f)
    }

    /** 始められなかった理由の長いパスを、欄の端で折り返す（Gasho.Web c59fe76・ba4a2a7 の e2e と同じ文）。 */
    @Test
    fun 起動できなかった() = launch(
        "launch_error",
        answer = { c -> if (c is SessionCommand.SessionLaunch) CommandResult(ok = false, error = "ENOENT: no such file or directory, chdir '$LONG_PATH'") else null },
    ) {
        onNodeWithText("起動する").performClick()
        waitUntil(timeoutMillis = 5_000) { shows(LONG_PATH, substring = true) }
        scrollHomeTo(hasText("フォルダー"))
    }

    /** 伝えることは、Gasho.Web の e2e（launch.spec.ts）と同じ文。 */
    @Test
    fun 始まったが伝えることがある() = launch(
        "launch_started",
        answer = { c -> if (c is SessionCommand.SessionLaunch) CommandResult(ok = true, sessionId = "started", warning = "Remote Control を有効にできませんでした。") else null },
    ) {
        onNodeWithText("起動する").performClick()
        waitUntil(timeoutMillis = 5_000) { shows("起動しました。") }
    }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.shows(text: String, substring: Boolean = false): Boolean =
    onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()

/** ホームの縦の一覧（見出しの「ホーム」を持つ、動かせる所）。 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.homeScroll(): SemanticsNodeInteraction = onNode(hasScrollAction() and hasAnyDescendant(hasText("ホーム")))

/**
 * [text] の文字のボタンを、ホームの見えている所の縦の真ん中へ動かしてから押す（Playwright の `scrollIntoViewIfNeeded` と `click`）。
 * 見えている所の外の要素は `boundsInRoot` が 0 になるので、切られない位置（`positionInRoot`）で測る。
 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.centerAndClick(text: String) {
    val button = onNode(hasText(text))
    val home = homeScroll()
    val node = button.fetchSemanticsNode()
    val target = node.positionInRoot.y + node.size.height / 2f
    home.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, target - home.fetchSemanticsNode().boundsInRoot.center.y) }
    button.performClick()
}

/** [matcher] の部品の上端が、ホームの見えている所の上端から [margin] dp の所に来るまで、ホームを動かす。 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.scrollHomeTo(matcher: SemanticsMatcher, margin: Float = 12f) {
    val home = homeScroll()
    val node = onNode(matcher).fetchSemanticsNode()
    val top = home.fetchSemanticsNode().boundsInRoot.top
    // 画面は Screen.Phone の密度で描くので、テストの窓の密度でなく、部品の密度で dp を px にする。
    val px = margin * node.layoutInfo.density.density
    home.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, node.positionInRoot.y - top - px) }
}

/** Web の見本と同じく、ホームを、見えている高さの 0.85 × [times] だけ下へ動かす（11-home-scroll-N）。 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.scrollHome(times: Int) {
    val home = homeScroll()
    val height = home.fetchSemanticsNode().size.height
    home.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, height * 0.85f * times) }
}

/** working server はあるが、Gasho から始めたセッションが無い。 */
private fun noSessions(state: AppState): AppState = state.copy(
    machines = state.machines.map { m -> m.copy(sessions = m.sessions.filter { it.managed != true }) },
    notifications = emptyList(),
)

/**
 * セッションが 9 件より多く（12 件）、読んでいない通知が 3 件より多い（5 件）。休止していたセッションは再開中にし、
 * mac-studio のメモリは 86%（注意）にし、過去 48 時間に Gasho から送った指示を置く。
 */
private fun more(state: AppState): AppState {
    val mac = state.machines.first { it.id == SampleWorld.MAC_STUDIO }
    val idle = mac.sessions.first { it.sessionId == SampleWorld.Ids.EMPTY }
    val extra = (1..3).map { i ->
        idle.copy(
            sessionId = "extra-$i",
            name = "追加のセッション $i",
            status = if (i == 1) SessionStatus.Busy else SessionStatus.Idle,
            lastActivityAt = NOW - (i + 1) * DAY,
        )
    }
    val sessions = mac.sessions.map { if (it.hibernation == Hibernation.Hibernated) it.copy(hibernation = Hibernation.Resuming) else it } + extra
    val notes = (1..2).map { i ->
        GashoNotification(
            id = "extra-note-$i",
            machine = SampleWorld.MAC_STUDIO,
            sessionId = "extra-$i",
            at = NOW - i * 2 * HOUR,
            kind = if (i == 1) NotificationKind.Done else NotificationKind.Idle,
            title = "追加のセッション $i の応答が終わりました",
            body = "テストを足して、すべて通りました。",
            read = false,
        )
    }
    // 2 時間ごとに 0〜5 件。前の 24 時間には 20 件。
    val sent = (0 until 24).flatMap { h -> List((h * 7) % 6) { k -> NOW - h * HOUR - k * 5 * MINUTE - 10 * MINUTE } } +
        List(20) { k -> NOW - 30 * HOUR - k * 30 * MINUTE }
    return state.copy(
        machines = state.machines.map { if (it.id == mac.id) mac.copy(sessions = sessions) else it },
        memory = mapOf(SampleWorld.MAC_STUDIO to MachineMemory(total = 64L shl 30, used = 55L shl 30)),
        notifications = state.notifications + notes,
        operations = sent.sorted().map { at -> MachineHookEvent(sessionId = SampleWorld.Ids.BUSY, event = "Gasho:session.input", at = at, machine = SampleWorld.MAC_STUDIO) },
    )
}
