// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import gasho.core.testing.SampleWorld
import kotlin.test.Test

/**
 * 回 13 のロゴの合掌を、Web の見本と同じく、ロゴを 3 回押してからの時刻で撮る（docs/screens.md の「13. ロゴの合掌」）。
 * 見本: 65-gassho-flight-start、65-gassho-flight-middle、65-gassho-ready、65-gassho-holding-middle、65-gassho-holding-edge。
 * 長押しのあいだは、手が毎回違う向きに震えるので、動きを減らす設定（震えない）で撮る。CI では 1 コマ描くのに 0.1 秒ほど
 * かかるので、同じ画面の続きを撮り、ロゴを押す間隔は、画面を描かずに指の時刻だけを進める。
 */
@OptIn(ExperimentalTestApi::class)
class GasshoScreenshotTest {
    @Test
    fun 飛ぶ動きの始めと途中と_真ん中に着いて画面を暗くしたあと() = gassho(
        "gassho_flight_start",
        motion = true,
        after = { mainClock.advanceTimeBy(APPEAR_MS) },
        then = listOf(
            "gassho_flight_middle" to { mainClock.advanceTimeBy(400) },
            "gassho_ready" to { mainClock.advanceTimeBy(800) },
        ),
    )

    @Test
    fun 長押しで手が離れていく途中と_画面の端に着いたあと() = gassho(
        "gassho_holding_middle",
        motion = false,
        after = {
            // 動きを減らす設定では、🙏 は 0.3 秒で現れる。
            mainClock.advanceTimeBy(APPEAR_MS + 300)
            onRoot().performTouchInput { down(center) }
            mainClock.advanceTimeBy(2500)
        },
        then = listOf("gassho_holding_edge" to { mainClock.advanceTimeBy(2600) }),
    )

    /** ドロワーを開き、時計を止めてロゴを 1.1 秒おきに 3 回押す。[after] で進めて撮り、[then] を続けて撮る。 */
    private fun gassho(name: String, motion: Boolean, after: ComposeUiTest.() -> Unit, then: List<Pair<String, ComposeUiTest.() -> Unit>>) =
        captureFrame(name, SampleWorld.appState(SHOT_NOW, offline = true), reduceMotion = !motion, then = then) {
            openDrawer()
            mainClock.autoAdvance = false
            onNodeWithText("Gasho").performTouchInput {
                click()
                advanceEventTime(1100)
                click()
                advanceEventTime(1100)
                click()
            }
            after()
        }

    private companion object {
        /** 3 回目に押してから、合掌の画面を組み立てて動き始めるまで（数コマ）。 */
        const val APPEAR_MS = 50L
    }
}
