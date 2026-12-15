// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * 重ねたものの動き。Popover の外を押したときは、Radix の `modal={false}` と同じく、閉じるのと一緒に押した所の部品も押す。
 * 閉じるのは、Radix の Popover と同じく指を動かさずに離したとき（`closeOnPressStart` なら押し始め）。
 * ダイアログは、Radix の Dialog と同じく、開いたらフォーカスを中へ移し、Tab では中の欄を回って外へ出さない。
 */
@OptIn(ExperimentalTestApi::class)
class LayerTest {
    private class Taps {
        var other = 0
        var under = 0
        var open = false
    }

    /** 「開く」で Popover を開き、[then] で押す。下のボタン（「ほか」と、面の真下の「下」）を押した回数と、最後に開いていたかを返す。 */
    private fun run(closeOnPressStart: Boolean = false, then: ComposeUiTest.() -> Unit): Taps {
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
                            Popover(anchor = anchor, onDismiss = { open = false }, width = 200.dp, closeOnPressStart = closeOnPressStart) {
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
    fun 外を押して指を動かすと_閉じず_押し始めで閉じるものは閉じる() {
        val swipe: ComposeUiTest.() -> Unit = { onNodeWithTag("other").performTouchInput { swipeUp(startY = bottom, endY = top - 200f) } }
        assertEquals(true, run(then = swipe).open)
        assertEquals(false, run(closeOnPressStart = true, then = swipe).open)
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

    /**
     * 後ろの画面の欄（"below"）と、押すとダイアログを開くボタン（"open"）。ダイアログには欄が 2 つ（"field"・"field2"）あり、
     * 開いたときに最初の欄へフォーカスを移す（`PromptDialog` と同じ）。
     */
    private fun dialog(test: ComposeUiTest.() -> Unit) = runDesktopComposeUiTest {
        setContent {
            GashoTheme(reduceMotion = true) {
                LayerHost(Modifier.fillMaxSize()) {
                    var dialog by remember { mutableStateOf(false) }
                    Box(Modifier.fillMaxSize()) {
                        BasicTextField(rememberTextFieldState(), Modifier.testTag("below"), lineLimits = TextFieldLineLimits.SingleLine)
                        Box(Modifier.offset(20.dp, 200.dp).size(120.dp, 36.dp).tappable { dialog = true }.testTag("open"))
                    }
                    if (dialog) {
                        val focus = remember { FocusRequester() }
                        Dialog(title = "名前", onDismissRequest = { dialog = false }) {
                            LaunchedEffect(Unit) { focus.requestFocus() }
                            BasicTextField(rememberTextFieldState(), Modifier.focusRequester(focus).testTag("field"), lineLimits = TextFieldLineLimits.SingleLine)
                            BasicTextField(rememberTextFieldState(), Modifier.testTag("field2"), lineLimits = TextFieldLineLimits.SingleLine)
                        }
                    }
                }
            }
        }
        test()
    }

    @Test
    fun ダイアログを開くと_欄にフォーカスを移し_後ろの欄から外す() = dialog {
        onNodeWithTag("below").performClick()
        onNodeWithTag("below").assertIsFocused()
        onNodeWithTag("open").performTouchInput { click() }
        waitForIdle()
        onNodeWithTag("field").assertIsFocused()
        onNodeWithTag("below", useUnmergedTree = true).assertIsNotFocused()
    }

    @Test
    fun ダイアログで_Tab_は最後の欄から最初の欄へ_Shift_Tab_は最初の欄から最後の欄へ移し_後ろの欄へ移らない() = dialog {
        onNodeWithTag("open").performTouchInput { click() }
        waitForIdle()
        onNodeWithTag("field").assertIsFocused()
        onNodeWithTag("field").performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        onNodeWithTag("field2").assertIsFocused()
        onNodeWithTag("field2").performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        onNodeWithTag("field").assertIsFocused()
        onNodeWithTag("field").performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        waitForIdle()
        onNodeWithTag("field2").assertIsFocused()
        onNodeWithTag("below", useUnmergedTree = true).assertIsNotFocused()
    }
}
