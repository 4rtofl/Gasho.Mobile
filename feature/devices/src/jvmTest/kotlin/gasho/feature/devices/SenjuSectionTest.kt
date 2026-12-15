// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.devices

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import gasho.core.client.SentResult
import gasho.core.designsystem.GashoTheme
import gasho.core.protocol.CommandResult
import gasho.core.protocol.SenjuPolicy
import gasho.core.state.AppState
import gasho.core.testing.SampleSenju
import gasho.core.testing.SampleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val NOW = 1_765_000_000_000

/** 端末の画面の「Senju」の節（Beta 機能 senju、Gasho.Web の `SenjuCard`）。端末の設定が `senju.policy.set` になるか。 */
@OptIn(ExperimentalTestApi::class)
class SenjuSectionTest {
    private fun shown(result: SentResult = SentResult(CommandResult(ok = true)), check: ComposeUiTest.(sent: List<Pair<String, SenjuPolicy>>) -> Unit) =
        runDesktopComposeUiTest {
            val ui = devicesUiState(SampleSenju.world(SampleWorld.appState(NOW), NOW))
            val sent = mutableListOf<Pair<String, SenjuPolicy>>()
            setContent {
                GashoTheme {
                    SenjuSection(ui.senju!!.take(1), connected = true) { device, policy ->
                        sent += device to policy
                        result
                    }
                }
            }
            check(sent)
        }

    @Test
    fun 様子と操作しているセッションと_4_つの設定を出す() = shown {
        onNodeWithText("接続中・Windows・gasho-senju 0.1.0").assertExists()
        onNodeWithText("操作しているセッション：#42 ログイン画面のエラー表示（mac-studio）").assertExists()
        for (label in listOf("使わせない", "毎回聞く", "見るのは聞かない", "聞かずに操作させる")) onNodeWithText(label).assertExists()
        onNodeWithText("既定").assertExists()
    }

    @Test
    fun 設定を選ぶと_senju_policy_set_を送る() = shown { sent ->
        onNodeWithText("聞かずに操作させる").performClick()
        waitForIdle()
        assertEquals(listOf(SampleSenju.DELL to SenjuPolicy.Operate), sent)
        // 今の設定を選び直しても送らない。
        onNodeWithText("毎回聞く").performClick()
        waitForIdle()
        assertEquals(1, sent.size)
    }

    @Test
    fun 断られたら理由を出す() = shown(SentResult(CommandResult(ok = false, error = "Senju が見つかりません"))) {
        onNodeWithText("使わせない").performClick()
        waitForIdle()
        onNodeWithText("Senju が見つかりません").assertExists()
    }

    @Test
    fun senju_が_Off_なら節を出さない() {
        assertNull(devicesUiState(SampleSenju.world(SampleWorld.appState(NOW), NOW, on = false)).senju)
        assertNull(devicesUiState(AppState()).senju)
        assertEquals(4, devicesUiState(SampleSenju.world(SampleWorld.appState(NOW), NOW)).senju!!.size)
    }
}
