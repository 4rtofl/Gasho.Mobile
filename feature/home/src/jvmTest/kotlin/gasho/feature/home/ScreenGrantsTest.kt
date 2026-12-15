// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.LayerHost
import gasho.core.protocol.ScreenLevel
import gasho.core.testing.SampleSenju
import gasho.core.testing.SampleWorld
import gasho.core.testing.SampleWorld.Ids
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

private const val NOW = 1_765_000_000_000

/** ホームのセッションのカードの「画面」の帯（Beta 機能 senju、Gasho.Web の `ScreenGrants`）。許す・やめさせるが、送る操作になるか。 */
@OptIn(ExperimentalTestApi::class)
class ScreenGrantsTest {
    private data class Sent(val what: String, val machine: String, val sessionId: String, val device: String, val level: ScreenLevel? = null)

    /** [Ids.WAITING] のセッションのカードに、#42 と同じ許可を載せて描く（DELL-PC は #42 が操作している）。 */
    private fun shown(sessionId: String = Ids.WAITING, error: String? = null, check: ComposeUiTest.(sent: List<Sent>) -> Unit) = runDesktopComposeUiTest {
        val ui = homeUiState(SampleSenju.world(SampleWorld.appState(NOW), NOW), NOW, TimeZone.UTC)
        val strip = ui.sessions.first { it.screen != null }.screen!!.copy(sessionId = sessionId)
        val sent = mutableListOf<Sent>()
        val actions = ScreenGrantActions(
            onGrant = { m, s, d, l -> sent += Sent("grant", m, s, d, l); error },
            onRevoke = { m, s, d -> sent += Sent("revoke", m, s, d); error },
        )
        setContent { GashoTheme { LayerHost { ScreenGrantsStrip(strip, ui.senju, actions) } } }
        check(sent)
    }

    @Test
    fun やめさせるは_その端末の_screen_revoke() = shown { sent ->
        onNodeWithText("DELL-PC・操作する").assertExists()
        onNodeWithText("Mac mini・見る").assertExists()
        onNode(hasContentDescription("Mac mini をやめさせる")).performClick()
        waitForIdle()
        assertEquals(listOf(Sent("revoke", SampleWorld.MAC_STUDIO, Ids.WAITING, SampleSenju.MAC_MINI)), sent)
    }

    @Test
    fun やめさせられなければ理由を出す() = shown(error = "gasho-daemon が答えませんでした。") {
        onNode(hasContentDescription("DELL-PC をやめさせる")).performClick()
        waitForIdle()
        onNodeWithText("gasho-daemon が答えませんでした。").assertExists()
    }

    @Test
    fun 画面を許すは_選んだ端末と段の_screen_grant() = shown { sent ->
        onNodeWithText("画面を許す").performClick()
        waitForIdle()
        onNodeWithText("このセッションのあいだ、選んだ端末の画面を使わせます。セッションのカードから、いつでもやめさせられます。").assertExists()
        onNodeWithText("端末の設定が「使わせない」です").assertExists()
        onNodeWithText("Mac mini").performClick()
        onNodeWithText("許す").performClick()
        waitForIdle()
        assertEquals(listOf(Sent("grant", SampleWorld.MAC_STUDIO, Ids.WAITING, SampleSenju.MAC_MINI, ScreenLevel.View)), sent)
        onNodeWithText("このセッションのあいだ、選んだ端末の画面を使わせます。セッションのカードから、いつでもやめさせられます。").assertDoesNotExist()
    }

    @Test
    fun ほかのセッションが操作している端末で操作するを選ぶと_移すになる() = shown { sent ->
        onNodeWithText("画面を許す").performClick()
        waitForIdle()
        // 最初の端末（DELL-PC）を選んである。
        onNodeWithText("操作する").performClick()
        waitForIdle()
        onNodeWithText("今は「#42 ログイン画面のエラー表示（mac-studio）」が操作しています。許すと、このセッションに移ります。").assertExists()
        onNodeWithText("#42 ログイン画面のエラー表示（mac-studio） から移す").performClick()
        waitForIdle()
        assertEquals(listOf(Sent("grant", SampleWorld.MAC_STUDIO, Ids.WAITING, SampleSenju.DELL, ScreenLevel.Operate)), sent)
    }

    @Test
    fun 自分が操作している端末なら_移すとは言わない() = shown(sessionId = Ids.BUSY) {
        onNodeWithText("画面を許す").performClick()
        waitForIdle()
        onNodeWithText("操作する").performClick()
        waitForIdle()
        onNodeWithText("許す").assertExists()
    }
}
