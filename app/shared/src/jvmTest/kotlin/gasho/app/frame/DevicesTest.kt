// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import gasho.app.AppGraph
import gasho.core.state.Auth
import gasho.core.state.route.Route
import gasho.core.testing.BackInput
import gasho.core.testing.FakeHub
import gasho.core.testing.SampleWorld
import kotlinx.serialization.SerializationException
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 端末の画面の、一覧を読めないとき・名前の変更・この端末の取り消しを、偽の hub（FakeHub）を相手に動かす。 */
@OptIn(ExperimentalTestApi::class)
class DevicesTest {
    private var hub = listed()
    private val back = BackInput()

    /** 見本の端末（この端末・mac-studio・ubuntu-gpu）を `/api/devices` で答える偽の hub。 */
    private fun listed(): FakeHub = FakeHub().apply { devices = SampleWorld.devices(FRAME_NOW, offline = true) }

    private fun withDevices(test: ComposeUiTest.(AppGraph) -> Unit) = runFrame(hub, back, start = Route.Devices(), test = test)

    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }

    private fun ComposeUiTest.calls(): List<String> = runOnUiThread { hub.calls.toList() }

    /** Gasho.Web 317c3ad: 答えの本文が途中で切れたとき、Web は `{}` として読み、端末の画面全体が消えていた。 */
    @Test
    fun 一覧の答えが途中で切れたり形が違ったりしても_ほかの欄を残して失敗の文を出す() {
        for (error in listOf(IOException("connection reset"), SerializationException("Unexpected JSON token at offset 0"))) {
            hub = listed().apply { devicesError = error }
            withDevices {
                waitForText("Gasho サーバーにつながりません。")
                onNodeWithText("登録コード").assertExists()
                onNodeWithText("Gasho サーバーと gasho-daemon の更新").assertExists()
                assertEquals(0, onAllNodesWithText("読み込み中…").fetchSemanticsNodes().size, "読めなかったときは、読み込み中と出さない")
            }
        }
    }

    @Test
    fun 名前を変更すると_前後の空白を除いて送り_一覧を読み直す_同じ名前なら送らない() = withDevices {
        waitForText("名前を変更")
        onAllNodesWithText("名前を変更")[1].performScrollTo().performClick()
        onNode(hasSetTextAction()).performTextReplacement("  studio  ")
        onNodeWithText("OK").performClick()
        waitForText("studio")
        val sent = calls().indexOf("PATCH /api/devices/${SampleWorld.MAC_STUDIO}")
        assertTrue(sent >= 0 && "GET /api/devices" in calls().drop(sent + 1), "名前を送ってから一覧を読み直す: ${calls()}")
        assertEquals("studio", runOnUiThread { hub.devices.first { it.id == SampleWorld.MAC_STUDIO }.name })

        onAllNodesWithText("名前を変更")[1].performScrollTo().performClick()
        onNodeWithText("OK").performClick()
        waitForIdle()
        assertEquals(1, calls().count { it.startsWith("PATCH ") })
    }

    @Test
    fun この端末の登録を取り消すと_登録の画面に戻る() = withDevices { graph ->
        waitForText("取り消す")
        onAllNodesWithText("取り消す")[0].performScrollTo().performClick()
        onNodeWithText("この端末の登録を取り消しますか？取り消すと、もう一度登録するまで使えません。").assertExists()
        onNodeWithText("OK").performClick()
        waitForText("この端末を登録する")
        assertTrue("POST /api/logout" in calls())
        assertEquals(Auth.Unregistered, runOnUiThread { graph.store.state.value.auth })
    }
}
