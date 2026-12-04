package gasho.app.frame

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import gasho.core.testing.SampleWorld
import kotlin.test.Test

/**
 * 回 13 のロゴの合掌を、Web の見本と同じく、ロゴを 3 回押してからの時刻で撮る（docs/screens.md の「13. ロゴの合掌」）。
 * 見本: 65-gassho-flight-start、65-gassho-flight-middle、65-gassho-ready、65-gassho-holding-middle、65-gassho-holding-edge。
 * 長押しのあいだは、手が毎回違う向きに震えるので、動きを減らす設定（震えない）で撮る。
 */
@OptIn(ExperimentalTestApi::class)
class GasshoScreenshotTest {
    @Test
    fun 飛び始め() = gassho("gassho_flight_start", motion = true) { mainClock.advanceTimeBy(APPEAR_MS) }

    @Test
    fun 飛ぶ途中() = gassho("gassho_flight_middle", motion = true) { mainClock.advanceTimeBy(APPEAR_MS + 400) }

    @Test
    fun 真ん中に着いて画面を暗くした() = gassho("gassho_ready", motion = true) { mainClock.advanceTimeBy(APPEAR_MS + 1200) }

    @Test
    fun 長押しで手が離れていく途中() = gassho("gassho_holding_middle", motion = false) { hold(2500) }

    @Test
    fun 長押しで手が画面の端に着いた() = gassho("gassho_holding_edge", motion = false) { hold(5100) }

    /** 画面の真ん中を押したまま、[ms] だけ進める。 */
    private fun ComposeUiTest.hold(ms: Long) {
        mainClock.advanceTimeBy(APPEAR_MS + 1200)
        onRoot().performTouchInput { down(center) }
        mainClock.advanceTimeBy(ms)
    }

    /** ドロワーを開いてロゴを 1.5 秒おきに 3 回押し、時計を止めてから [after] で進めて撮る。 */
    private fun gassho(name: String, motion: Boolean, after: ComposeUiTest.() -> Unit) =
        captureFrame(name, SampleWorld.appState(SHOT_NOW, offline = true), reduceMotion = !motion) {
            openDrawer()
            val logo = onNodeWithText("Gasho")
            repeat(2) {
                logo.performTouchInput { click() }
                mainClock.advanceTimeBy(1500)
            }
            mainClock.autoAdvance = false
            logo.performTouchInput { click() }
            after()
        }

    private companion object {
        /** 3 回目に押してから、合掌の画面を組み立てて動き始めるまで（数コマ）。 */
        const val APPEAR_MS = 50L
    }
}
