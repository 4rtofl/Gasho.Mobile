// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.russhwolf.settings.MapSettings
import gasho.app.AppGraph
import gasho.core.protocol.ClientToHub
import gasho.core.protocol.HubToClient
import gasho.core.protocol.MachineHookEvent
import gasho.core.protocol.TokenDay
import gasho.core.state.prefs.TILE_ORDER_KEY
import gasho.core.state.route.Route
import gasho.core.state.tokenDayOf
import gasho.core.testing.BackInput
import gasho.core.testing.FakeHub
import gasho.core.testing.SampleWorld
import gasho.core.testing.SampleWorld.Ids
import gasho.core.testing.SampleWorld.MAC_STUDIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.datetime.LocalDate

/**
 * 回 4 のホームのタイル（ヒートマップ・最近の操作・並べ替え）を、偽の hub（FakeHub）を相手にスマホの大きさで動かす。
 * タイルの並びは端末の設定（[settings] の `gasho.homeTiles`）に置く。
 */
@OptIn(ExperimentalTestApi::class)
class HomeTilesTest {
    private val hub = FakeHub()
    private val back = BackInput()
    private val settings = MapSettings()

    private fun withHome(test: ComposeUiTest.(AppGraph) -> Unit) = runFrame(hub, back, settings = settings, test = test)

    private fun handle(name: String): SemanticsMatcher = hasContentDescription("「$name」を移動")

    /** 端末に置いたタイルの並び（JSON の配列）。置いていなければ null。 */
    private fun saved(): List<String>? = settings.getStringOrNull(TILE_ORDER_KEY)?.let { Regex("\"([^\"]+)\"").findAll(it).map { m -> m.groupValues[1] }.toList() }

    @Test
    fun つまみを押して動かすと並びを変えて端末に置き_並びを元に戻すで戻す() = withHome {
        scrollHomeTo(handle("通知"), margin = 120f)
        val target = onNode(handle("通知")).fetchSemanticsNode().boundsInRoot
        val grip = onNode(handle("トークン")).fetchSemanticsNode().boundsInRoot
        // 「トークン」のつまみを、通知のタイル（格子の幅いっぱい）の上半分まで動かして離す。
        onNode(handle("トークン")).performTouchInput {
            down(center)
            val dy = target.center.y - grip.center.y
            repeat(10) { moveBy(Offset(0f, dy / 10), delayMillis = 30) }
            up()
        }
        waitForIdle()
        val order = assertNotNullOrder()
        assertTrue(order.indexOf("tokens") < order.indexOf("notifications"), "並び: $order")
        onNode(hasContentDescription("「トークン」を 6 番目に移動しました", substring = true)).assertExists()

        onNode(hasText("並びを元に戻す")).performScrollTo().performClick()
        waitForIdle()
        assertNull(saved(), "元の並びに戻したら、置いた並びを消す")
        assertTrue(onAllNodes(hasText("並びを元に戻す")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun 読み上げの操作で先頭と後ろに移し_元の並びと同じなら置かない() = withHome {
        onNode(handle("トークン")).performScrollTo().performCustomAccessibilityActionWithLabel("先頭に移す")
        waitForIdle()
        assertEquals("tokens", saved()?.first())
        onNode(hasContentDescription("「トークン」を 1 番目に移動しました（全 12 件）")).assertExists()

        // 先頭から 1 つずつ後ろへ、元の場所（7 番目）まで戻すと、置いた並びを消す。
        repeat(6) {
            onNode(handle("トークン")).performScrollTo().performCustomAccessibilityActionWithLabel("後ろに移す")
            waitForIdle()
        }
        assertNull(saved())
    }

    @Test
    fun 置いてあった並びで描き_知らないタイルは捨てる() {
        settings.putString(TILE_ORDER_KEY, """["operations","nope","busy"]""")
        withHome {
            val ops = onNode(handle("最近の操作")).fetchSemanticsNode().boundsInRoot
            val busy = onNode(handle("作業中")).fetchSemanticsNode().boundsInRoot
            assertTrue(ops.top < busy.top, "最近の操作が先頭: $ops / $busy")
            onNode(hasText("並びを元に戻す")).assertExists()
        }
    }

    @Test
    fun 最近の操作を押すと_そのセッションを開く() = withHome { graph ->
        runOnUiThread {
            hub.say(
                HubToClient.Event(
                    MachineHookEvent(sessionId = Ids.WAITING, event = "Gasho:session.input", at = FRAME_NOW, summary = "テストを流してください", machine = MAC_STUDIO),
                ),
            )
        }
        waitForText("テストを流してください")
        onNode(hasText("テストを流してください", substring = true)).performScrollTo().performClick()
        waitForIdle()
        assertEquals(Route.Session(MAC_STUDIO, Ids.WAITING), graph.navigator.current)
    }

    @Test
    fun つながると日ごとのトークンを頼み_届いたらヒートマップに出し_マスを押すとその日の量を読み上げる() = withHome {
        waitUntil(timeoutMillis = 5_000) { runOnUiThread { hub.sent.any { it is ClientToHub.TokenDaysGet } } }
        onNode(hasText("トークンのヒートマップ")).performScrollTo()
        onNode(hasText("読み込んでいます…"), useUnmergedTree = true).assertExists()

        runOnUiThread { hub.say(HubToClient.TokenDays(emptyMap(), reported = false)) }
        waitForText("gasho-daemon を更新すると")

        val today = tokenDayOf(Clock.System.now().toEpochMilliseconds())
        runOnUiThread { hub.say(HubToClient.TokenDaysUpdate(MAC_STUDIO, listOf(TokenDay(today, 75_808)))) }
        waitForText("7.6万 トークン")

        // 今日のマス（いちばん右の週の、今日の曜日）を押す。
        val weekday = LocalDate.parse(today).dayOfWeek.ordinal.let { (it + 1) % 7 }
        onNode(hasContentDescription("日ごとのトークンのヒートマップ", substring = true)).performScrollTo().performTouchInput {
            val w = width / density
            val inner = maxOf(40f, w - 20f)
            val cols = minOf(53, ((inner + 3f) / 14f).toInt()).coerceIn(4, 53)
            val cell = minOf((inner - (cols - 1) * 3f) / cols, 16f)
            click(Offset((20f + (cols - 1) * (cell + 3f) + cell / 2) * density, (18f + weekday * (cell + 3f) + cell / 2) * density))
        }
        waitForIdle()
        onNode(hasContentDescription("：7.6万 トークン", substring = true)).assertExists()
    }

    /** hub から届いたものを画面に出すまで待つ（届いたものは画面の外の処理で読むので、[ComposeUiTest.waitForIdle] では待てない）。 */
    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasText(text, substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }

    private fun assertNotNullOrder(): List<String> = saved() ?: error("並びを端末に置いていない")
}
