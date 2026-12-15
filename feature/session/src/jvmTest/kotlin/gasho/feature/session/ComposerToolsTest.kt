// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.LayerHost
import gasho.core.protocol.AgentInfo
import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentOperation
import gasho.core.protocol.AgentStatus
import gasho.core.protocol.EffortLevel
import gasho.core.protocol.InputFeature
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.ModelOption
import gasho.core.protocol.RcMode
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionModel
import gasho.core.protocol.SessionStatus
import gasho.core.state.composer.ComposerDraft
import gasho.core.state.composer.Picks
import gasho.core.state.composer.SendOutcome
import gasho.core.state.composer.Switches
import kotlinx.coroutines.CompletableDeferred
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val NOW = 1_765_000_000_000

private val CLAUDE = AgentInfo(status = AgentStatus.Available, operations = AgentOperation.known)

private fun mac(features: List<InputFeature> = InputFeature.known, operations: List<AgentOperation> = AgentOperation.known) = MachineInfo(
    id = "mac",
    name = "mac",
    connected = true,
    lastSeen = NOW,
    sessions = emptyList(),
    features = features,
    agents = mapOf(AgentKind.Claude.value to CLAUDE.copy(operations = operations)),
    models = listOf(
        ModelOption(SessionModel.Default, "Opus 5.5"),
        ModelOption(SessionModel.Opus, "Opus 5.5"),
        ModelOption(SessionModel.Sonnet, "Sonnet 5.5"),
        ModelOption(SessionModel.Haiku, "Haiku 5.5"),
    ),
)

private fun session(model: String = "Opus 5.5 (default)", ultracode: Boolean? = null, fast: Boolean? = null) = SessionInfo(
    sessionId = "s1",
    cwd = "/Users/me/work/s1",
    status = SessionStatus.Idle,
    rcMode = RcMode.Server,
    prLinks = emptyList(),
    managed = true,
    model = model,
    effort = EffortLevel.High,
    ultracode = ultracode,
    fast = fast,
)

private fun ui(m: MachineInfo = mac(), s: SessionInfo = session(), picks: Picks = Picks(), tools: Boolean = true) =
    composerUi(m, s, null, ComposerInputs(ComposerDraft(id = 0, picks = picks)), NOW, TimeZone.UTC, tools = tools)

/**
 * 入力欄の Effort の右のツールのボタン（Ultracode と Fast、Beta 機能 prompt-tools、4rtofl/Gasho.Epic#780）。Gasho.Web の
 * `ToolsPicker` と同じ文言・同じアイコンの意味。
 */
@OptIn(ExperimentalTestApi::class)
class ComposerToolsTest {
    /** 入力欄を描き、スイッチで選んだものを下書きに残す。送ったときの [Switches] を [sent] に返す。 */
    private fun shown(
        m: MachineInfo = mac(),
        s: SessionInfo = session(),
        picks: Picks = Picks(),
        tools: Boolean = true,
        sent: (Switches) -> Unit = {},
        check: ComposeUiTest.(draft: () -> ComposerDraft) -> Unit,
    ) = runDesktopComposeUiTest {
        var draft by mutableStateOf(ComposerDraft(id = 0, picks = picks))
        val actions = ComposerActions(
            onTyped = { _, _ -> },
            onDraft = { _, change -> draft = change(draft) },
            onSend = { _, _, _, switches, _ ->
                sent(switches)
                CompletableDeferred(SendOutcome())
            },
            onStop = { ComposerActions.None.onStop(it) },
            onAnswer = { _, _, _ -> null },
            onStopTask = { k, id -> ComposerActions.None.onStopTask(k, id) },
            onPutBack = { _, _ -> null },
            onLoadSkills = {},
            onToggleBackground = {},
            onWake = { ComposerActions.None.onWake(it) },
        )
        setContent {
            GashoTheme {
                LayerHost {
                    ComposerView(composerUi(m, s, null, ComposerInputs(draft), NOW, TimeZone.UTC, tools = tools), actions)
                }
            }
        }
        check { draft }
    }

    private fun ComposeUiTest.tools(label: String = "ツール") = onNode(hasContentDescription(label, substring = true))

    private fun ComposeUiTest.has(text: String) = onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun ツールのボタンを押すと_Ultracode_と_Fast_のスイッチが並び_押してもメニューは閉じない() = shown { draft ->
        tools("ツール").performClick()
        waitForIdle()
        onNodeWithText("Ultracode").assertExists()
        onNodeWithText("Fast").assertExists()
        onNodeWithText("どの作業も複数のエージェントで進める（このセッションだけ）").assertExists()
        onNodeWithText("出力を速くする（このセッションだけ。使用量のクレジットを使う）").assertExists()

        onNodeWithText("Fast").performClick()
        waitForIdle()
        assertEquals(true, draft().picks.fast)
        // 開いたまま、切り替え待ちの言葉になる。
        onNodeWithText("Ultracode").assertExists()
        onNodeWithText("送るときに切り替えます").assertExists()
        onNode(hasContentDescription("ツール：Fast オン（送るときに切り替えます）")).assertExists()
    }

    @Test
    fun Effort_のメニューには_Ultracode_が無い() = shown {
        onNode(hasContentDescription("Effort：", substring = true)).performClick()
        waitForIdle()
        onNodeWithText("Medium").assertExists()
        onAllNodesWithText("Ultracode").assertCountEquals(0)
    }

    @Test
    fun Fast_をオンにして送ると_fast_が付く() {
        var switches: Switches? = null
        shown(sent = { switches = it }) {
            tools().performClick()
            waitForIdle()
            onNodeWithText("Fast").performClick()
            waitForIdle()
            tools().performClick()
            onNode(hasSetTextAction()).performTextInput("急いで")
            waitForIdle()
            onNode(hasContentDescription("送信")).performClick()
            waitForIdle()
        }
        assertEquals(Switches(fast = true), switches)
    }

    @Test
    fun セッションの_Fast_がオンなら_いまオンの札とボタンのアイコンを出す() = shown(s = session(fast = true, ultracode = true)) {
        tools("ツール：Ultracode・Fast オン").assertExists()
        tools().performClick()
        waitForIdle()
        onAllNodesWithText("いまオン").assertCountEquals(2)
        assertFalse(has("送るときに切り替えます"))
    }

    @Test
    fun オフにして待つだけのときは_ツール_送るときに切り替えます() {
        assertEquals("ツール（送るときに切り替えます）", toolsLabel(ToggleChoice(false, true) {}, null))
        assertEquals("ツール", toolsLabel(ToggleChoice(false, false) {}, ToggleChoice(false, false) {}))
        assertEquals("ツール：Ultracode オン", toolsLabel(ToggleChoice(true, true) {}, ToggleChoice(false, false) {}))
    }

    @Test
    fun Sonnet_と_Haiku_のときは_Fast_のスイッチを出さず_送らない() {
        // 選んでいるモデル。
        val sonnet = ui(picks = Picks(model = SessionModel.Sonnet, fast = true))
        assertFalse(sonnet.fastShown)
        assertNull(sonnet.switches.fast)
        // 今のモデル。
        assertFalse(ui(s = session(model = "Haiku 5.5")).fastShown)
        // 既定が指すモデル。
        assertFalse(ui(s = session(model = "Sonnet 5.5 (default)")).fastShown)
        assertTrue(ui(s = session(model = "Opus 5.5 (default)")).fastShown)

        shown(s = session(model = "Sonnet 5.5")) {
            tools().performClick()
            waitForIdle()
            onNodeWithText("Ultracode").assertExists()
            onAllNodesWithText("Fast").assertCountEquals(0)
        }
    }

    @Test
    fun features_に_fast_が無ければ_Fast_を出さず_送らない() {
        val old = mac(features = listOf(InputFeature.Model, InputFeature.Effort, InputFeature.Ultracode, InputFeature.Files))
        val u = ui(m = old, picks = Picks(fast = true))
        assertFalse(u.fastShown)
        assertNull(u.switches.fast)
        assertTrue(u.ultracodeShown)
        // エージェントが fast をできないときも。
        assertFalse(ui(m = mac(operations = AgentOperation.known - AgentOperation.Fast)).fastShown)

        shown(m = old) {
            tools().performClick()
            waitForIdle()
            onNodeWithText("Ultracode").assertExists()
            onAllNodesWithText("Fast").assertCountEquals(0)
        }
    }

    @Test
    fun prompt_tools_が_Off_なら今の入力欄のまま() {
        val off = ui(tools = false, picks = Picks(fast = true))
        assertFalse(off.fastShown)
        assertNull(off.switches.fast)

        shown(tools = false) {
            onAllNodesWithText("ツール").assertCountEquals(0)
            assertTrue(onAllNodes(hasContentDescription("ツール", substring = true)).fetchSemanticsNodes().isEmpty())
            onNode(hasContentDescription("Effort：", substring = true)).performClick()
            waitForIdle()
            onNodeWithText("Ultracode").assertExists()
            onAllNodesWithText("Fast").assertCountEquals(0)
        }
    }
}
