// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.LayerHost
import gasho.core.protocol.AgentKind
import gasho.core.protocol.PermissionDecision
import gasho.core.protocol.PermissionRequestInfo
import gasho.core.protocol.ScreenLevel
import gasho.core.protocol.ScreenSession
import gasho.core.testing.SampleSenju
import kotlin.test.Test
import kotlin.test.assertEquals

private const val NOW = 1_765_000_000_000

/** 画面の道具の問いのカード（Beta 機能 senju、Gasho.Web の `ScreenCard`）。答えが、送る `permission.answer` になるか。 */
@OptIn(ExperimentalTestApi::class)
class ScreenCardTest {
    private fun shown(
        request: PermissionRequestInfo,
        screens: Boolean = true,
        holders: Map<String, String> = emptyMap(),
        check: ComposeUiTest.(replies: List<PermissionReply>) -> Unit,
    ) = runDesktopComposeUiTest {
        val replies = mutableListOf<PermissionReply>()
        setContent {
            GashoTheme {
                LayerHost {
                    PermissionRequests(listOf(request), AgentKind.Claude, connected = true, onAnswer = { id, reply ->
                        assertEquals(request.id, id)
                        replies += reply
                        null
                    }, screens = screens, holders = holders)
                }
            }
        }
        check(replies)
    }

    @Test
    fun 今回だけは_allow() = shown(SampleSenju.ask(NOW)) { replies ->
        onNodeWithText("画面の許可").assertExists()
        onNodeWithText("ubuntu-x11 の画面を見る").assertExists()
        onNodeWithText("今回だけ").performClick()
        waitForIdle()
        assertEquals(listOf(PermissionReply(PermissionDecision.Allow)), replies)
    }

    @Test
    fun このセッションのあいだは_always() = shown(SampleSenju.ask(NOW, level = ScreenLevel.Operate)) { replies ->
        onNodeWithText("ubuntu-x11 の画面を操作する").assertExists()
        onNodeWithText("操作するには、見るのも含みます。").assertExists()
        onNodeWithText("このセッションのあいだ").performClick()
        waitForIdle()
        assertEquals(listOf(PermissionReply(PermissionDecision.Always)), replies)
    }

    @Test
    fun 断るは文の欄を開き_書いた文を添えて_deny() = shown(SampleSenju.ask(NOW)) { replies ->
        onNodeWithText("断る").performClick()
        waitForIdle()
        onNode(hasSetTextAction()).performTextInput("  今は触らないでください  ")
        onNodeWithText("断る").performClick()
        waitForIdle()
        assertEquals(listOf(PermissionReply(PermissionDecision.Deny, message = "今は触らないでください")), replies)
    }

    @Test
    fun 書かずに断ることもできる() = shown(SampleSenju.ask(NOW)) { replies ->
        onNodeWithText("断る").performClick()
        waitForIdle()
        onNodeWithText("戻る").assertExists()
        onNodeWithText("断る").performClick()
        waitForIdle()
        assertEquals(listOf(PermissionReply(PermissionDecision.Deny)), replies)
    }

    @Test
    fun ほかのセッションが操作しているときは_今回だけを出さず_移すが_always() = shown(
        SampleSenju.ask(NOW, level = ScreenLevel.Operate, holder = ScreenSession("mac", "s2")),
        holders = mapOf("perm-screen" to "#42 ログイン画面のエラー表示（mac-studio）"),
    ) { replies ->
        onNodeWithText("今回だけ").assertDoesNotExist()
        onNodeWithText("今は「#42 ログイン画面のエラー表示（mac-studio）」が操作しています。このセッションに移すと、あちらは操作できなくなります。").assertExists()
        onNodeWithText("このセッションに移す").performClick()
        waitForIdle()
        assertEquals(listOf(PermissionReply(PermissionDecision.Always)), replies)
    }

    @Test
    fun senju_が_Off_なら_ふつうの権限の確認のカードで出す() = shown(SampleSenju.ask(NOW), screens = false) { replies ->
        onNodeWithText("画面の許可").assertDoesNotExist()
        onNodeWithText("権限の確認").assertExists()
        onNodeWithText("許可").performClick()
        waitForIdle()
        assertEquals(listOf(PermissionReply(PermissionDecision.Allow)), replies)
    }
}
