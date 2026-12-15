// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import gasho.app.AppGraph
import gasho.core.protocol.ClientToHub
import gasho.core.state.route.Route
import gasho.core.testing.BackInput
import gasho.core.testing.FakeHub
import gasho.core.testing.SampleWorld
import gasho.feature.home.NotificationCard
import gasho.feature.home.homeUiState
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

/** ホームの操作（セッションを開く、通知を既読にする）を、偽の hub（FakeHub）を相手に動かす。 */
@OptIn(ExperimentalTestApi::class)
class HomeTest {
    private val hub = FakeHub()
    private val back = BackInput()

    /** ホームの通知の一番上（重ねたときに前に出るもの）。 */
    private fun ComposeUiTest.topNotification(graph: AppGraph): NotificationCard =
        runOnUiThread { homeUiState(graph.store.state.value, FRAME_NOW, TimeZone.UTC).notifications.first() }

    private fun ComposeUiTest.readSent(): List<ClientToHub.NotificationRead> = runOnUiThread { hub.sent.filterIsInstance<ClientToHub.NotificationRead>() }

    @Test
    fun セッションのカードを押すと_そのセッションを開く() = runFrame(hub, back) { graph ->
        onNode(hasText("#42 ログイン画面のエラー表示")).performScrollTo().performClick()
        waitForIdle()
        assertEquals(Route.Session(SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY), graph.navigator.current)
    }

    @Test
    fun 通知の_バツ_を押すと_既読にする() = runFrame(hub, back) { graph ->
        val top = topNotification(graph)
        onNode(hasText("すべて表示")).performScrollTo().performClick()
        waitForIdle()
        // 重ねる順のため、×の並びは画面の上からの順と違う。一番上の通知と同じ行の×を押す。
        onNode(hasContentDescription("既読にする") and hasAnySibling(hasText(top.title))).performScrollTo().performClick()
        waitForIdle()
        assertEquals(listOf(ClientToHub.NotificationRead(listOf(top.id))), readSent())
        assertEquals(Route.Home, graph.navigator.current, "既読にするだけで、画面は替えない")
    }

    @Test
    fun 通知を押すと_既読にしてセッションを開く() = runFrame(hub, back) { graph ->
        val top = topNotification(graph)
        onNode(hasText(top.title)).performScrollTo().performClick()
        waitForIdle()
        // 開いたセッションの画面も、Gasho サーバーが既読を返すまでは、同じ通知を既読にする（Web の useReadWhileOpen と同じ）。
        assertEquals(setOf(ClientToHub.NotificationRead(listOf(top.id))), readSent().toSet())
        assertEquals(top.open, graph.navigator.current)
    }

    @Test
    fun 通知を右へ_60dp_より多く払うと既読にし_少しだけなら既読にしない() = runFrame(hub, back) { graph ->
        val top = topNotification(graph)
        val card = onNode(hasText(top.title)).performScrollTo()
        card.performTouchInput { swipe(center, center + Offset(40.dp.toPx(), 0f), durationMillis = 300) }
        waitForIdle()
        assertEquals(emptyList(), readSent(), "60dp まで払わずに離したら、元へ戻す")

        card.performTouchInput { swipe(center, center + Offset(90.dp.toPx(), 0f), durationMillis = 300) }
        waitForIdle()
        assertEquals(listOf(ClientToHub.NotificationRead(listOf(top.id))), readSent())
        assertEquals(Route.Home, graph.navigator.current)
    }
}
