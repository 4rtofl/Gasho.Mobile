package gasho.app.frame

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import gasho.core.state.AppState
import gasho.core.state.SessionKey
import gasho.core.state.TranscriptState
import gasho.core.state.route.Route
import gasho.core.testing.SampleWorld
import gasho.core.testing.SampleWorld.Ids
import kotlin.test.Test

private const val MAC = SampleWorld.MAC_STUDIO

/**
 * Web の見本の時刻にそろえる。world.ts の `NOW` は Playwright の worker が読み込んだときの時計で、発言の時刻は、同じ worker の
 * 前のテストが作った発言の数だけ進む。画面の「1 分前」は、撮ったときの時計（見本のファイルの時刻）で数える。
 * 20〜31 の見本は 1 つ目の worker（`NOW` は 2026-12-04 01:48:10 日本時間）、32 は 2 つ目の worker（01:53:00）で撮った。
 */
private const val WEB_NOW = 1_796_316_490_000L
private const val WEB_NOW_2 = 1_796_316_780_000L
private const val SECOND = 1_000L

/**
 * 回 5 のセッションの画面を、Web の見本と同じ状態で描く（docs/screens.md の「5. セッション（1）」）。
 * 見本: 20-session-busy（と -top・-scroll-1〜4）、21-session-header、23-session-usage、29-session-empty、30-session-loading、
 * 30-session-error、31-session-offline、32-session-reconnecting。Web は開いたセッションの通知を読むので、そのセッションの通知は既読にする。
 */
@OptIn(ExperimentalTestApi::class)
class SessionScreenshotTest {
    /**
     * [id] のセッションを開いた画面を、時計を [clock] で止めて撮る。[from]: 見本のテストより前に、同じ worker で作った発言の数。
     * Web の偽の gasho-daemon は、画面が使用量を頼むとすぐ答える（読んだ時刻は答えたとき）ので、使用量の読んだ時刻も [clock] にする。
     */
    private fun shot(
        name: String,
        id: String,
        clock: Long,
        from: Int = 0,
        now: Long = WEB_NOW,
        machine: String = MAC,
        offline: Boolean = false,
        connected: Boolean = true,
        change: (AppState) -> AppState = { it },
        before: ComposeUiTest.() -> Unit = {},
    ) {
        val world = SampleWorld.appState(now, offline = offline, connected = connected, readSessions = setOf(id), transcriptsFrom = from)
        val state = world.copy(usage = world.usage.mapValues { (_, u) -> u.copy(usage = u.usage?.copy(at = clock)) })
        captureFrame(name, change(state), start = Route.Session(machine, id), clock = clock, before = before)
    }

    /** 作業中のセッション。見本の 20-session-busy は、撮る前に同じ worker で発言を 81 個作っていた。 */
    private fun busy(name: String, at: Long, before: ComposeUiTest.() -> Unit = {}) =
        shot(name, Ids.BUSY, WEB_NOW + at, from = 81, before = before)

    @Test
    fun 作業中のセッション() = busy("session_busy", 37 * SECOND)

    @Test
    fun 作業中のセッションの一番上() = busy("session_busy_top", 38 * SECOND) { transcript().performScrollToIndex(0) }

    @Test
    fun 作業中のセッションを下へ_1() = busy("session_busy_scroll_1", 38 * SECOND) { scrollFromTop(1) }

    @Test
    fun 作業中のセッションを下へ_2() = busy("session_busy_scroll_2", 39 * SECOND) { scrollFromTop(2) }

    @Test
    fun 作業中のセッションを下へ_3() = busy("session_busy_scroll_3", 39 * SECOND) { scrollFromTop(3) }

    @Test
    fun 作業中のセッションを下へ_4() = busy("session_busy_scroll_4", 40 * SECOND) { scrollFromTop(4) }

    @Test
    fun ヘッダーを開く() = shot("session_header", Ids.BUSY, WEB_NOW + 42 * SECOND, from = 121) {
        onNode(hasContentDescription("ヘッダーを表示")).performClick()
        waitForIdle()
    }

    /** Web の見本と同じく、下の欄の最初のボタン（接続とメモリ）を押す。 */
    @Test
    fun 下の欄の詳しい表示() = shot("session_usage", Ids.BUSY, WEB_NOW + 46 * SECOND, from = 201) {
        onAllNodes(hasContentDescription("詳細を開く", substring = true)).onFirst().performClick()
        waitForIdle()
    }

    @Test
    fun 空の会話() = shot("session_empty", Ids.EMPTY, WEB_NOW + 63 * SECOND)

    /** 会話を頼んだが、まだ答えが来ない。 */
    @Test
    fun 会話を読み込み中() = shot("session_loading", Ids.IDLE, WEB_NOW + 66 * SECOND, change = { withTranscript(it, Ids.IDLE, TranscriptState(loading = true)) })

    @Test
    fun 会話を読めない() = shot(
        "session_error",
        Ids.WAITING,
        WEB_NOW + 68 * SECOND,
        change = { withTranscript(it, Ids.WAITING, TranscriptState(error = "会話を読めませんでした（ファイルがありません）。")) },
    )

    @Test
    fun オフラインの_working_server() = shot("session_offline", Ids.OFFLINE, WEB_NOW + 72 * SECOND, machine = SampleWorld.UBUNTU_GPU, offline = true)

    @Test
    fun Gasho_サーバーとの接続が切れた() = shot("session_reconnecting", Ids.BUSY, WEB_NOW_2 + 8 * SECOND, now = WEB_NOW_2, connected = false)

    /** Web の見本は無い。Gasho から始めていないセッションのページ。 */
    @Test
    fun Gasho_の外のセッション() = shot("session_not_shown", Ids.OUTSIDE, WEB_NOW)

    /** Web の見本は無い。この端末から始めたばかりで、working server がまだ一覧に載せていない。 */
    @Test
    fun 起動している途中() {
        val id = "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"
        shot("session_starting", id, WEB_NOW, change = { it.copy(starting = it.starting + (SessionKey(MAC, id) to WEB_NOW)) })
    }
}

private fun withTranscript(state: AppState, id: String, transcript: TranscriptState): AppState =
    state.copy(transcripts = state.transcripts + (SessionKey(MAC, id) to transcript))

/** 会話の一覧。 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.transcript(): SemanticsNodeInteraction = onNode(hasScrollToIndexAction())

/** Web の見本と同じく、会話を一番上から、見えている高さの 0.8 × [times] だけ下へ動かす（20-session-busy-scroll-N）。 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.scrollFromTop(times: Int) {
    val list = transcript()
    list.performScrollToIndex(0)
    val height = list.fetchSemanticsNode().size.height
    list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, height * 0.8f * times) }
}
