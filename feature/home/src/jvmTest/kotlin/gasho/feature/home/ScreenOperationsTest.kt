// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import gasho.core.designsystem.GashoTheme
import gasho.core.protocol.MachineHookEvent
import gasho.core.state.route.Route
import gasho.core.testing.SampleWorld
import gasho.core.testing.SampleWorld.Ids
import gasho.core.testing.SampleWorld.MAC_STUDIO
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

private const val NOW = 1_796_353_200_000L
private const val MINUTE = 60_000L

/** 「最近の操作」の、続けて呼んだ画面の操作をまとめた行（4rtofl/Gasho.Mobile#61）。押すと開け閉めし、中の 1 回ずつはセッションを開く。 */
@OptIn(ExperimentalTestApi::class)
class ScreenOperationsTest {
    private fun shown(check: ComposeUiTest.(opened: List<Route>) -> Unit) = runDesktopComposeUiTest {
        fun op(minutesAgo: Long, command: String, summary: String) =
            MachineHookEvent(sessionId = Ids.BUSY, event = "Gasho:screen.$command", at = NOW - minutesAgo * MINUTE, summary = summary, machine = MAC_STUDIO)
        val lines = operationLines(
            listOf(op(3, "screenshot", "DELL-PC: 撮る → 済み"), op(2, "click", "DELL-PC: 押す (1, 2) → 済み")),
            listOf(SampleWorld.macStudio(NOW)),
            NOW,
            TimeZone.of("Asia/Tokyo"),
            screen = true,
        )
        val opened = mutableListOf<Route>()
        setContent { GashoTheme { Operations(lines) { opened += it } } }
        check(opened)
    }

    private fun state(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    @Test
    fun 押すと開け閉めし_読み上げで開いているかを言う() = shown { opened ->
        val group = onNodeWithText("画面の操作 2 回・DELL-PC")
        group.assert(state("閉じている"))
        onNodeWithText("DELL-PC: 撮る → 済み").assertDoesNotExist()

        group.performClick()
        waitForIdle()
        group.assert(state("開いている"))
        onNodeWithText("DELL-PC: 押す (1, 2) → 済み").assertExists()
        onNodeWithText("DELL-PC: 撮る → 済み").assertExists()
        assertEquals(emptyList<Route>(), opened, "まとめた行は、押してもセッションを開かない")

        group.performClick()
        waitForIdle()
        group.assert(state("閉じている"))
        onNodeWithText("DELL-PC: 撮る → 済み").assertDoesNotExist()
    }

    @Test
    fun 開いた中の_1_回を押すと_そのセッションを開く() = shown { opened ->
        onNodeWithText("画面の操作 2 回・DELL-PC").performClick()
        waitForIdle()
        onNodeWithText("DELL-PC: 撮る → 済み").performClick()
        waitForIdle()
        assertEquals(listOf<Route>(Route.Session(MAC_STUDIO, Ids.BUSY)), opened)
    }
}
