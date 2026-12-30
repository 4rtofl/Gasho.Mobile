// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import gasho.app.AppGraph
import gasho.core.client.SESSION_TAB_PIN
import gasho.core.protocol.AgentInfo
import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentOperation
import gasho.core.protocol.AgentStatus
import gasho.core.protocol.BetaFeature
import gasho.core.protocol.BetaInfo
import gasho.core.protocol.BetaStatus
import gasho.core.protocol.CommandResult
import gasho.core.protocol.EffortLevel
import gasho.core.protocol.SessionCommand
import gasho.core.protocol.ReleaseChannel
import gasho.core.protocol.ReplyCard
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptRole
import gasho.core.state.AppState
import gasho.core.state.SessionKey
import gasho.core.state.TranscriptState
import gasho.core.state.route.Route
import gasho.core.state.worktree.worktreeId
import gasho.core.testing.SampleWorld
import gasho.core.testing.SampleWorld.Ids
import gasho.core.testing.Screen
import kotlin.test.Test

private const val MAC = SampleWorld.MAC_STUDIO

/**
 * Web の見本の時刻にそろえる。world.ts の `NOW` は Playwright の worker が読み込んだときの時計で、発言の時刻は、同じ worker の
 * 前のテストが作った発言の数だけ進む。画面の「1 分前」は、撮ったときの時計（見本のファイルの時刻）で数える。
 * 20〜31 の見本は 1 つ目の worker（`NOW` は 2026-12-04 01:48:10 日本時間）、32・33 は 2 つ目の worker（01:53:00）で撮った。
 * [shot] の from（テストより前に作った発言の数）は、見本の発言の時刻から決めた。world.ts は 1 つのテストで 40 進む。
 */
private const val WEB_NOW = 1_796_316_490_000L
private const val WEB_NOW_2 = 1_796_316_780_000L
private const val SECOND = 1_000L

/**
 * 34 の見本を撮った worker の `NOW`。この worker は、前のテストで発言を 41 個作っていた（会話の時刻が 01:43）。「最終更新 45 分前」に
 * なるのは、撮った 01:49:33 との差が 30 秒より短いときなので、01:49:03〜01:49:33 のどれか（どれでも同じ画面になる）。
 */
private const val WEB_NOW_3 = WEB_NOW + 60 * SECOND

/**
 * 71 の見本（iPad）を撮った worker の `NOW`。会話の時刻（要約が 03:16、割り込みが 03:17、次の指示が 03:18）から、worker の最初の
 * テストとして 03:42:20〜03:42:39 に読み込んだと分かる。撮ったのは 03:42:35 で、「最終更新 たった今」になる。
 */
private const val WIDE_NOW = 1_796_409_745_000L

/**
 * 回 5・6 のセッションの画面を、Web の見本と同じ状態で描く（docs/screens.md の「5. セッション（1）」「6. セッション（2）」）。
 * 見本: 20-session-busy（と -top・-scroll-1〜4）、21-session-header、23-session-usage、24-session-permission、25-session-question、
 * 26-session-plan、27-session-hibernated、28-session-queued、28-session-long、29-session-empty、30-session-loading、30-session-error、
 * 31-session-offline、32-session-reconnecting、33-composer-typed・-model・-effort・-slash、34-session-tabs・-menu・-rename・-remove、
 * 35-session-history（回 7）。Web は開いたセッションの通知を読むので、そのセッションの通知は既読にする。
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
        prepare: (AppGraph) -> Unit = {},
        answer: ((SessionCommand) -> CommandResult?)? = null,
        screen: Screen = Screen.Phone,
        before: ComposeUiTest.() -> Unit = {},
    ) {
        val world = SampleWorld.appState(now, offline = offline, connected = connected, readSessions = setOf(id), transcriptsFrom = from)
        val state = world.copy(usage = world.usage.mapValues { (_, u) -> u.copy(usage = u.usage?.copy(at = clock)) })
        captureFrame(name, change(state), start = Route.Session(machine, id), clock = clock, prepare = prepare, answer = answer, screen = screen, before = before)
    }

    /** 作業中のセッション。見本の 20-session-busy は、撮る前に同じ worker で発言を 81 個作っていた。 */
    private fun busy(name: String, at: Long, before: ComposeUiTest.() -> Unit = {}) =
        shot(name, Ids.BUSY, WEB_NOW + at, from = 81, before = before)

    /**
     * 幅の広い形（見本の 71-session-ipad・71-session-ipad-land）。名前と状態をヘッダーに出し、ヘッダーは初めから出す。見出しを隠すと
     * 71-session-no-header-ipad-land。
     */
    @Test
    fun 作業中のセッション_iPad() = shot("session_ipad", Ids.BUSY, WIDE_NOW + 5 * SECOND, now = WIDE_NOW, screen = Screen.Tablet)

    @Test
    fun 作業中のセッション_iPad_横() = shot("session_ipad_land", Ids.BUSY, WIDE_NOW + 5 * SECOND, now = WIDE_NOW, screen = Screen.TabletLand)

    /** サイドバーの「畳む」を押した iPad の縦（回 16）。サイドバーは絵だけになり、会話が広がる。Web に見本は無い。 */
    @Test
    fun 作業中のセッション_iPad_サイドバーを畳む() =
        shot("session_ipad_collapsed", Ids.BUSY, WIDE_NOW + 5 * SECOND, now = WIDE_NOW, screen = Screen.Tablet) {
            onNode(hasContentDescription("サイドバーを畳む")).performClick()
        }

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
    fun 権限の確認() = shot("session_permission", Ids.WAITING, WEB_NOW + 49 * SECOND, from = 241)

    @Test
    fun 質問() = shot("session_question", Ids.QUESTION, WEB_NOW + 51 * SECOND, from = 281)

    @Test
    fun 計画の承認() = shot("session_plan", Ids.PLAN, WEB_NOW + 52 * SECOND, from = 321)

    /** 休止しているだけなら、入力欄の上に何も出さない（入力すると戻る）。 */
    @Test
    fun 休止中() = shot("session_hibernated", Ids.HIBERNATED, WEB_NOW + 55 * SECOND, from = 361)

    /** Web の見本は無い。戻れなかった理由の長いパスを、行の端で折り返す（Gasho.Web 548c86f の e2e と同じ文）。 */
    @Test
    fun 休止から戻れなかった() = shot(
        "session_hibernation_failed",
        Ids.HIBERNATED,
        WEB_NOW + 55 * SECOND,
        from = 361,
        change = { withSession(it, Ids.HIBERNATED) { s -> s.copy(resumeError = "ENOENT: no such file or directory, open '$LONG_PATH/session.jsonl'") } },
    )

    /** セッションで 1 件が送信待ち（作業が終わったら送る）。 */
    @Test
    fun 送信待ち() = shot("session_queued", Ids.IDLE, WEB_NOW + 59 * SECOND, from = 401)

    @Test
    fun 長い名前と長い発言() = shot("session_long", Ids.LONG, WEB_NOW + 61 * SECOND, from = 401)

    /** Web の見本と同じく、入力欄に Markdown を書く（2 行目は改行してから書く）。 */
    private fun typed(name: String, at: Long, then: ComposeUiTest.() -> Unit = {}) =
        shot(name, Ids.IDLE, WEB_NOW_2 + at, from = 81, now = WEB_NOW_2) {
            val box = onNode(hasSetTextAction())
            box.performClick()
            box.performTextInput("ボタンの色を **濃く** してください。\n`primary` を使う")
            waitForIdle()
            then()
        }

    @Test
    fun 入力欄に書く() = typed("composer_typed", 13 * SECOND)

    @Test
    fun モデルを選ぶ() = typed("composer_model", 14 * SECOND) {
        onNode(hasContentDescription("モデル：", substring = true)).performClick()
        waitForIdle()
    }

    @Test
    fun Effort_を選ぶ() = typed("composer_effort", 14 * SECOND) {
        onNode(hasContentDescription("Effort：", substring = true)).performClick()
        waitForIdle()
    }

    /** 空の会話で「/」を書き、working server から読んだスキルを候補に出す。 */
    @Test
    fun スキルの候補() = shot(
        "composer_slash",
        Ids.EMPTY,
        WEB_NOW_2 + 17 * SECOND,
        now = WEB_NOW_2,
        prepare = { it.composer.skills.put(SessionKey(MAC, Ids.EMPTY), SampleWorld.skills(), WEB_NOW_2 + 15 * SECOND) },
    ) {
        val box = onNode(hasSetTextAction())
        box.performClick()
        box.performTextInput("/")
        waitForIdle()
    }

    /** 34 の見本と同じく、ヘッダーを開いてから、タブを操作する。 */
    private fun tabs(name: String, at: Long, answer: ((SessionCommand) -> CommandResult?)? = null, then: ComposeUiTest.() -> Unit = {}) =
        shot(name, Ids.IDLE, WEB_NOW_3 + at, from = 41, now = WEB_NOW_3, answer = answer) {
            onNode(hasContentDescription("ヘッダーを表示")).performClick()
            waitForIdle()
            then()
        }

    @Test
    fun セッションのタブ() = tabs("session_tabs", 23 * SECOND)

    /** Web の見本はタブの真ん中を右クリックする。アプリは長押し。 */
    @Test
    fun セッションのメニュー() = tabs("session_menu", 24 * SECOND) { openTabMenu() }

    @Test
    fun セッションの名前の変更() = tabs("session_rename", 25 * SECOND) { pickInTabMenu("名前を変更…") }

    @Test
    fun セッションの削除() = tabs("session_remove", 26 * SECOND) { pickInTabMenu("削除…") }

    /**
     * 開いているセッションのタブを固定した形（Beta 機能 session-tab-pin。4rtofl/Gasho.Mobile#55）。固定していないタブと並べるため、
     * 作業中のセッションを同じ worktree に移す。
     */
    @Test
    fun 固定したタブ() =
        shot("session_tabs_pinned", Ids.IDLE, WEB_NOW_3 + 23 * SECOND, from = 41, now = WEB_NOW_3, change = { pinned(beside(it, Ids.BUSY, Ids.IDLE), Ids.IDLE) }) {
            onNode(hasContentDescription("ヘッダーを表示")).performClick()
            waitForIdle()
        }

    /**
     * 作業中のセッションのタブの固定を解除した形（4rtofl/Gasho.Mobile#91）。#51 を固定したまま、#42 の固定を解除すると、#42 は始めた
     * 順では後ろでも、固定していないタブの先頭（固定した #51 のすぐ右）に並ぶ。描く画面は渡した状態から変わらないので、解除したときに
     * アプリが端末の設定に置く並びを先に置く。Web の見本は無い。
     */
    @Test
    fun 固定を解除したタブ() {
        val busy = SampleWorld.snapshot(WEB_NOW).machines.first { it.id == MAC }.sessions.first { it.sessionId == Ids.BUSY }
        shot(
            "session_tabs_unpinned",
            Ids.BUSY,
            WEB_NOW + 37 * SECOND,
            from = 81,
            change = { pinned(beside(beside(it, Ids.IDLE, Ids.BUSY), Ids.QUESTION, Ids.BUSY), Ids.QUESTION) },
            prepare = { it.sessionTabs.setOrder(worktreeId(MAC, busy), listOf(Ids.QUESTION, Ids.BUSY, Ids.IDLE)) },
        )
    }

    /** Web の見本は無い。 */
    @Test
    fun フォーク() = tabs("session_fork", 26 * SECOND) { pickInTabMenu("フォーク…") }

    /** Web の見本は無い。削除できなかった理由の長いパスを、ダイアログの端で折り返す（Gasho.Web c59fe76 の e2e と同じ文）。 */
    @Test
    fun セッションを削除できなかった() = tabs(
        "session_remove_error",
        26 * SECOND,
        answer = { c -> if (c is SessionCommand.SessionRemove) CommandResult(ok = false, error = "EACCES: permission denied, open '$LONG_PATH/session.jsonl'") else null },
    ) {
        pickInTabMenu("削除…")
        onNodeWithText("削除する").performClick()
        waitUntil(timeoutMillis = 5_000) { shows(LONG_PATH) }
    }

    /** 35 の見本の worker は、前のテストで発言を 121 個作っていた（見本では、会話はまだ出ていない）。 */
    private fun history(name: String, result: CommandResult, shown: String) =
        shot(
            name,
            Ids.IDLE,
            WEB_NOW_2 + 34 * SECOND,
            from = 121,
            now = WEB_NOW_2,
            answer = { c -> if (c is SessionCommand.SessionHistory) result else null },
        ) {
            onNode(hasContentDescription("過去の会話")).performClick()
            waitUntil(timeoutMillis = 5_000) { shows(shown) }
        }

    @Test
    fun 過去の会話() = history("session_history", CommandResult(ok = true, history = SampleWorld.history(WEB_NOW_2)), "ログインの API を決める")

    /** Web の見本は無い。読み込めなかった理由の長いパスを、一覧の枠の端で折り返す（Gasho.Web 60a3f3e の e2e と同じ文）。 */
    @Test
    fun 過去の会話を読み込めなかった() =
        history("session_history_error", CommandResult(ok = false, error = "EACCES: permission denied, scandir '$LONG_PATH'"), LONG_PATH)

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

    /**
     * Web の見本は無い。G2RUSL の札の場所に出す、描いた姿の文（4rtofl/Gasho.Epic#1460）。下に返答の図を並べて、枠がそろうことを見る。
     */
    @Test
    fun G2RUSL_の札の文と返答の図() = shot(
        "session_reply_card",
        Ids.EMPTY,
        WEB_NOW + 63 * SECOND,
        change = { withTranscript(it, Ids.EMPTY, TranscriptState(entries = listOf(CARD_REPLY), total = 1)) },
    )

    /** Web の見本は無い。Gasho から始めていないセッションのページ。 */
    @Test
    fun Gasho_の外のセッション() = shot("session_not_shown", Ids.OUTSIDE, WEB_NOW)

    /** Web の見本は無い。この端末から始めたばかりで、working server がまだ一覧に載せていない。 */
    @Test
    fun 起動している途中() {
        val id = "bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb"
        shot("session_starting", id, WEB_NOW, change = { it.copy(starting = it.starting + (SessionKey(MAC, id) to WEB_NOW)) })
    }

    // Antigravity のセッション（4rtofl/Gasho.Mobile#18）。Web の見本は無い。上の見本と同じ状態で、mac-studio に Antigravity を足し、
    // 開くセッションを Antigravity のものにする。

    /** 印と呼び名が Antigravity になり、質問は「Antigravity からの質問」。モデルの欄は出さない。 */
    @Test
    fun Antigravity_の質問() =
        shot("antigravity_question", Ids.QUESTION, WEB_NOW + 51 * SECOND, from = 281, change = { antigravity(it, Ids.QUESTION) })

    /** 権限の確認は「許可」と「拒否」だけ（「今後も許可」は無い）。 */
    @Test
    fun Antigravity_の権限の確認() =
        shot("antigravity_permission", Ids.WAITING, WEB_NOW + 49 * SECOND, from = 241, change = { antigravity(it, Ids.WAITING) })

    /** Antigravity のセッションでは、フォークを出さない。 */
    @Test
    fun Antigravity_のセッションのメニュー() = antigravityTabs("antigravity_menu", 24 * SECOND) { openTabMenu() }

    @Test
    fun Antigravity_のセッションの名前の変更() = antigravityTabs("antigravity_rename", 25 * SECOND) { pickInTabMenu("名前を変更…") }

    @Test
    fun Antigravity_のセッションの削除() = antigravityTabs("antigravity_remove", 26 * SECOND) { pickInTabMenu("削除…") }

    /** 「＋」の長押しで、Antigravity を選べる。ログインしていなければ押せず、理由と直し方を出す。 */
    @Test
    fun Antigravity_にログインしていない所で_エージェントを選んで起動() =
        antigravityTabs("antigravity_launch_menu", 27 * SECOND, status = AgentStatus.LoginRequired) {
            onNode(hasContentDescription("この worktree で新しいセッションを起動")).performTouchInput { longClick() }
            waitForIdle()
        }

    /** Beta 機能 unified-accounts が有効なら、タブとヘッダーの Antigravity の印が公式の多色のものになる（4rtofl/Gasho.Epic#777）。 */
    @Test
    fun Antigravity_の公式の多色の印() =
        antigravityTabs("antigravity_mark_color", 28 * SECOND, change = { it.copy(beta = unifiedAccounts) }) {}

    private fun antigravityTabs(
        name: String,
        at: Long,
        status: AgentStatus = AgentStatus.Available,
        change: (AppState) -> AppState = { it },
        then: ComposeUiTest.() -> Unit,
    ) =
        shot(name, Ids.IDLE, WEB_NOW_3 + at, from = 41, now = WEB_NOW_3, change = { change(antigravity(it, Ids.IDLE, status)) }) {
            onNode(hasContentDescription("ヘッダーを表示")).performClick()
            waitForIdle()
            then()
        }
}

/** Beta のチャネルで、unified-accounts が有効。 */
private val unifiedAccounts = BetaInfo(
    channel = ReleaseChannel.Beta,
    features = listOf(
        BetaFeature(
            id = "unified-accounts",
            name = "アカウントをまとめて扱う",
            description = "",
            epic = "4rtofl/Gasho.Epic#777",
            status = BetaStatus.Trial,
            default = false,
            requires = mapOf("web" to "1.0.0"),
            on = true,
            chosen = true,
            enabled = true,
            missing = emptyList(),
        ),
    ),
    concluded = emptyList(),
)

/**
 * mac-studio に Antigravity（gasho-daemon 1.23.2 以降の、モデルの一覧を学ぶ前の operations）を足し、[id] のセッションを Antigravity の
 * ものにする。権限の確認には「今後も許可」を付けない（gasho-daemon は付けない）。
 */
private fun antigravity(state: AppState, id: String, status: AgentStatus = AgentStatus.Available): AppState {
    val agy = AgentInfo(
        status = status,
        version = "1.5.26",
        canLaunch = true,
        operations = listOf(AgentOperation.Effort, AgentOperation.Files, AgentOperation.Skills),
    )
    val withAgent = state.copy(
        machines = state.machines.map { m -> if (m.id != MAC) m else m.copy(agents = m.agents.orEmpty() + (AgentKind.Antigravity.value to agy)) },
    )
    return withSession(withAgent, id) { s ->
        s.copy(
            agent = AgentKind.Antigravity,
            model = "gemini-4-neon",
            effort = EffortLevel.High,
            permissionRequests = s.permissionRequests?.map { it.copy(always = null) },
        )
    }
}

/** タブの固定（Beta 機能）を有効にし、mac-studio が固定を受け、[ids] のセッションを固定した形にする。 */
private fun pinned(state: AppState, vararg ids: String): AppState {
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
    val machines = state.machines.map { m ->
        if (m.id != MAC) m else m.copy(canPinSessions = true, sessions = m.sessions.map { if (it.sessionId in ids) it.copy(pinned = true) else it })
    }
    return state.copy(machines = machines, beta = BetaInfo(ReleaseChannel.Beta, listOf(feature), emptyList()))
}

/** [id] のセッションを、[of] のセッションと同じ worktree に移す。 */
private fun beside(state: AppState, id: String, of: String): AppState {
    val target = state.machines.first { it.id == MAC }.sessions.first { it.sessionId == of }
    return withSession(state, id) { it.copy(cwd = target.cwd, worktree = target.worktree) }
}

private fun withTranscript(state: AppState, id: String, transcript: TranscriptState): AppState =
    state.copy(transcripts = state.transcripts + (SessionKey(MAC, id) to transcript))

private fun withSession(state: AppState, id: String, change: (SessionInfo) -> SessionInfo): AppState =
    state.copy(machines = state.machines.map { m -> if (m.id != MAC) m else m.copy(sessions = m.sessions.map { if (it.sessionId == id) change(it) else it }) })

/** 開いているセッションのタブを長押しして、メニューを開く。 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.openTabMenu() {
    onNode(isSelected() and hasText("一覧の並べ順", substring = true)).performTouchInput { longClick() }
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.pickInTabMenu(item: String) {
    openTabMenu()
    onNodeWithText(item).performClick()
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.shows(text: String): Boolean = onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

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

/** 札の文は、gasho-daemon の crate `g2rusl` の見本（`fixtures/good/choose`）の形。 */
private val CARD_REPLY = TranscriptEntry(
    uuid = "card-reply",
    role = TranscriptRole.Assistant,
    blocks = listOf(
        TranscriptBlock.Text(
            "案は 2 つあります。急ぐなら A です。\n\n[g2:6tqf2d]\n\nいまのセッションの内訳です。\n\n```gasho-ui\n" +
                """{"v":1,"component":"donut-chart","title":"エージェント別のセッション","source":"gasho-daemon session list","format":{"unit":"件"},"data":[{"label":"Claude Code","value":142},{"label":"Codex","value":71}]}""" +
                "\n```",
            cards = listOf(
                ReplyCard(
                    ticket = "6tqf2d",
                    source = "<Card title=\"どの案で進めますか\"></Card>",
                    words = "どの案で進めますか\n案（返事に書いてください）\n  ・A 今の形のまま出す：今日中。見出しの「＋」は次の Issue に回す\n  ・B 見出しをそろえてから出す：1〜2 日",
                ),
            ),
        ),
    ),
)
