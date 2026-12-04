package gasho.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** Popover の外を押したとき、Radix の `modal={false}` と同じく、閉じるのと一緒に押した所の部品も押す。 */
@OptIn(ExperimentalTestApi::class)
class PopoverTest {
    private class Taps {
        var other = 0
        var under = 0
        var open = false
    }

    /** 「開く」で Popover を開き、[then] で押す。下のボタン（「ほか」と、面の真下の「下」）を押した回数と、最後に開いていたかを返す。 */
    private fun run(then: ComposeUiTest.() -> Unit): Taps {
        val taps = Taps()
        runComposeUiTest {
            setContent {
                GashoTheme(reduceMotion = true) {
                    LayerHost(Modifier.fillMaxSize()) {
                        var open by remember { mutableStateOf(false) }
                        var anchor by remember { mutableStateOf(Rect.Zero) }
                        taps.open = open
                        Box(Modifier.fillMaxSize()) {
                            Box(
                                Modifier.offset(20.dp, 20.dp).size(120.dp, 36.dp)
                                    .onGloballyPositioned { anchor = it.boundsInRoot() }
                                    .tappable { open = !open }
                                    .testTag("open"),
                            )
                            Box(Modifier.offset(20.dp, 400.dp).size(120.dp, 36.dp).tappable { taps.other++ }.testTag("other"))
                            // 開いた面（y 62〜162dp）の真ん中の下に来る。
                            Box(Modifier.offset(20.dp, 94.dp).size(200.dp, 36.dp).tappable { taps.under++ })
                        }
                        if (open) {
                            Popover(anchor = anchor, onDismiss = { open = false }, width = 200.dp) {
                                Box(Modifier.size(200.dp, 100.dp).testTag("panel"))
                            }
                        }
                    }
                }
            }
            onNodeWithTag("open").performTouchInput { click() }
            waitForIdle()
            then()
            waitForIdle()
        }
        return taps
    }

    @Test
    fun 外のボタンを押すと_閉じて_そのボタンも押す() {
        val taps = run { onNodeWithTag("other").performTouchInput { click() } }
        assertEquals(1, taps.other)
        assertEquals(false, taps.open)
    }

    @Test
    fun 開いたボタンを押すと_閉じたままにする() {
        val taps = run { onNodeWithTag("open").performTouchInput { click() } }
        assertEquals(false, taps.open)
    }

    @Test
    fun 中を押しても閉じず_下の部品も押さない() {
        val taps = run { onNodeWithTag("panel").performTouchInput { click() } }
        assertEquals(true, taps.open)
        assertEquals(0, taps.under)
    }
}
