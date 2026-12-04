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

private const val NOW = SHOT_NOW
private const val MAC = SampleWorld.MAC_STUDIO

/**
 * 回 5 のセッションの画面を、Web の見本と同じ状態で描く（docs/screens.md の「5. セッション（1）」）。
 * 見本: 20-session-busy（と -top・-scroll-1〜4）、21-session-header、23-session-usage、29-session-empty、30-session-loading、
 * 30-session-error、31-session-offline、32-session-reconnecting。Web は開いたセッションの通知を読むので、そのセッションの通知は既読にする。
 * 入力欄（回 6）はまだ無いので、見本の下の入力欄とその上のカードは写らない。
 */
@OptIn(ExperimentalTestApi::class)
class SessionScreenshotTest {
    private fun session(id: String, machine: String = MAC) = Route.Session(machine, id)

    private fun opened(id: String, offline: Boolean = false, connected: Boolean = true): AppState =
        SampleWorld.appState(NOW, offline = offline, connected = connected, readSessions = setOf(id))

    @Test
    fun 作業中のセッション() = captureFrame("session_busy", opened(Ids.BUSY), start = session(Ids.BUSY))

    @Test
    fun 作業中のセッションの一番上() = captureFrame("session_busy_top", opened(Ids.BUSY), start = session(Ids.BUSY)) { transcript().performScrollToIndex(0) }

    @Test
    fun 作業中のセッションを下へ_1() = captureFrame("session_busy_scroll_1", opened(Ids.BUSY), start = session(Ids.BUSY)) { scrollFromTop(1) }

    @Test
    fun 作業中のセッションを下へ_2() = captureFrame("session_busy_scroll_2", opened(Ids.BUSY), start = session(Ids.BUSY)) { scrollFromTop(2) }

    @Test
    fun 作業中のセッションを下へ_3() = captureFrame("session_busy_scroll_3", opened(Ids.BUSY), start = session(Ids.BUSY)) { scrollFromTop(3) }

    @Test
    fun 作業中のセッションを下へ_4() = captureFrame("session_busy_scroll_4", opened(Ids.BUSY), start = session(Ids.BUSY)) { scrollFromTop(4) }

    @Test
    fun ヘッダーを開く() = captureFrame("session_header", opened(Ids.BUSY), start = session(Ids.BUSY)) {
        onNode(hasContentDescription("ヘッダーを表示")).performClick()
        waitForIdle()
    }

    /** Web の見本と同じく、下の欄の最初のボタン（接続とメモリ）を押す。 */
    @Test
    fun 下の欄の詳しい表示() = captureFrame("session_usage", opened(Ids.BUSY), start = session(Ids.BUSY)) {
        onAllNodes(hasContentDescription("詳細を開く", substring = true)).onFirst().performClick()
        waitForIdle()
    }

    @Test
    fun 空の会話() = captureFrame("session_empty", opened(Ids.EMPTY), start = session(Ids.EMPTY))

    /** 会話を頼んだが、まだ答えが来ない。 */
    @Test
    fun 会話を読み込み中() = captureFrame("session_loading", withTranscript(opened(Ids.IDLE), Ids.IDLE, TranscriptState(loading = true)), start = session(Ids.IDLE))

    @Test
    fun 会話を読めない() = captureFrame(
        "session_error",
        withTranscript(opened(Ids.WAITING), Ids.WAITING, TranscriptState(error = "会話を読めませんでした（ファイルがありません）。")),
        start = session(Ids.WAITING),
    )

    @Test
    fun オフラインの_working_server() =
        captureFrame("session_offline", opened(Ids.OFFLINE, offline = true), start = session(Ids.OFFLINE, SampleWorld.UBUNTU_GPU))

    @Test
    fun Gasho_サーバーとの接続が切れた() = captureFrame("session_reconnecting", opened(Ids.BUSY, connected = false), start = session(Ids.BUSY))

    /** Web の見本は無い。Gasho から始めていないセッションのページ。 */
    @Test
    fun Gasho_の外のセッション() = captureFrame("session_not_shown", opened(Ids.OUTSIDE), start = session(Ids.OUTSIDE))

    /** Web の見本は無い。この端末から始めたばかりで、working server がまだ一覧に載せていない。 */
    @Test
    fun 起動している途中() {
        val id = "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"
        val state = opened(Ids.BUSY).let { it.copy(starting = it.starting + (SessionKey(MAC, id) to NOW)) }
        captureFrame("session_starting", state, start = session(id))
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
