// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.LocalPlatformWindowInsets
import androidx.compose.ui.platform.PlatformInsets
import androidx.compose.ui.platform.PlatformWindowInsets
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.runDesktopComposeUiTest
import gasho.app.testGraph
import gasho.core.client.MemoryRegistrationStore
import gasho.core.client.Registration
import gasho.core.state.AppStore
import gasho.core.state.route.Route
import gasho.core.testing.FakeHub
import gasho.core.testing.SampleWorld
import gasho.core.testing.Screen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/** ソフトウェアキーボードが出たときの画面（docs/screens.md の「キーボード」）。窓の高さは変わらず、IME の WindowInsets だけが増える。 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class KeyboardTest {
    private var keyboard by mutableIntStateOf(0)
    private val insets = object : PlatformWindowInsets {
        override val ime = PlatformInsets(getBottom = { keyboard })
    }

    private fun withSession(test: ComposeUiTest.() -> Unit) {
        val hub = FakeHub()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val store = AppStore(MemoryRegistrationStore(Registration(hub.server, hub.cookie)), hub, scope)
        val graph = testGraph(scope, hub, start = Route.Session(SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY), store = store)
        runDesktopComposeUiTest(width = Screen.Phone.widthDp, height = Screen.Phone.heightDp) {
            setContent {
                CompositionLocalProvider(LocalPlatformWindowInsets provides insets) { AppFrame(graph, SampleWorld.appState(FRAME_NOW)) }
            }
            waitForIdle()
            test()
        }
    }

    private fun ComposeUiTest.moveKeyboard(to: Int) {
        val from = keyboard
        // Android は、キーボードの動きに合わせて 1 コマずつ高さを知らせる。
        for (step in 1..STEPS) {
            runOnUiThread { keyboard = from + (to - from) * step / STEPS }
            mainClock.advanceTimeByFrame()
        }
        waitForIdle()
    }

    private fun ComposeUiTest.inputBottom(): Float = onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot.bottom

    private fun ComposeUiTest.scroll(): ScrollAxisRange =
        onNode(hasScrollToIndexAction()).fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]

    private fun ComposeUiTest.atEnd(): Boolean = scroll().let { it.value() >= it.maxValue() }

    @Test
    fun キーボードが出たら_入力欄をその高さだけ上げ_閉じたら戻す() = withSession {
        val before = inputBottom()
        moveKeyboard(KEYBOARD)
        assertEquals(before - KEYBOARD, inputBottom())

        moveKeyboard(0)
        assertEquals(before, inputBottom())
    }

    @Test
    fun 会話の一番下にいたら_キーボードが出ても一番下のままにする() = withSession {
        assertTrue(atEnd())
        moveKeyboard(KEYBOARD)
        assertTrue(atEnd())
    }

    @Test
    fun 会話の途中を見ていたら_キーボードが出ても動かさない() = withSession {
        onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        waitForIdle()
        val before = scroll().value()
        moveKeyboard(KEYBOARD)
        assertEquals(before, scroll().value())
    }

    private companion object {
        const val KEYBOARD = 320
        const val STEPS = 8
    }
}
