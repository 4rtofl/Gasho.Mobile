// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** 見た目の大きさのまま、押せる範囲だけを最小の大きさまで広げる（docs/screens.md の「押せる範囲」）。 */
@OptIn(ExperimentalTestApi::class)
class TappableTest {
    /** 高さ 36dp のボタンの上の端から [above] だけ上を押し、押せたかを返す。押せる範囲の最小は 48dp（上下に 6dp ずつ広がる）。 */
    private fun tapAbove(above: Dp, enabled: Boolean = true): Int {
        var taps = 0
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalMinTouchTarget provides 48.dp) {
                    Box(Modifier.size(300.dp)) {
                        Box(Modifier.offset(50.dp, 100.dp).size(200.dp, 36.dp).tappable(enabled = enabled) { taps++ }.testTag("button"))
                    }
                }
            }
            onNodeWithTag("button").performTouchInput { click(Offset(centerX, -above.toPx())) }
        }
        return taps
    }

    @Test
    fun 見た目の外でも_最小の大きさの中なら押せる() = assertEquals(1, tapAbove(4.dp))

    @Test
    fun 最小の大きさの外は押せない() = assertEquals(0, tapAbove(8.dp))

    @Test
    fun 押せないときは呼ばない() = assertEquals(0, tapAbove(-10.dp, enabled = false))
}
