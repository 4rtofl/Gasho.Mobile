// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 並べ替えのできる縦の並び。行は 40dp、間は 2dp。テストの画面は 1dp = 1px。 */
@OptIn(ExperimentalTestApi::class)
class ReorderableColumnTest {
    private fun run(test: androidx.compose.ui.test.ComposeUiTest.(reordered: () -> List<String>?) -> Unit) = runComposeUiTest {
        var reordered: List<String>? = null
        setContent {
            GashoTheme(reduceMotion = true) {
                var items by remember { mutableStateOf(listOf("a", "b", "c", "d")) }
                ReorderableColumn(
                    items = items,
                    key = { it },
                    label = { "行 $it" },
                    onReorder = {
                        reordered = it
                        items = it
                    },
                    gap = 2.dp,
                ) { item, _ ->
                    Row(Modifier.testTag("row-$item").semantics { customActions = moveActions(item) }) {
                        Box(Modifier.width(200.dp).height(40.dp))
                        Box(Modifier.size(28.dp, 40.dp).testTag("grip-$item").dragHandle(item))
                    }
                }
            }
        }
        test { reordered }
    }

    @Test
    fun つまみを下へ動かして_次の行の真ん中を越えると入れ替わる() = run { reordered ->
        onNodeWithTag("grip-a").performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, 5f)) }
            up()
        }
        waitForIdle()
        // a の下端が b の真ん中を越える。
        assertEquals(listOf("b", "a", "c", "d"), reordered())
        onNode(hasContentDescription("「行 a」を 2 番目に移動しました（全 4 件）")).assertExists()
    }

    @Test
    fun 下端が次の行の真ん中を越えずに離すと_並びを変えない() = run { reordered ->
        onNodeWithTag("grip-a").performTouchInput {
            down(center)
            // a の下端は 60。b の真ん中は 62。
            repeat(4) { moveBy(Offset(0f, 5f)) }
            up()
        }
        waitForIdle()
        assertNull(reordered())
    }

    @Test
    fun 上へ動かすと_越えた行の上に入る() = run { reordered ->
        onNodeWithTag("grip-d").performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, -5f)) }
            up()
        }
        waitForIdle()
        // d の上端が c と b の真ん中を越え、a の真ん中は越えない。
        assertEquals(listOf("a", "d", "b", "c"), reordered())
    }

    @Test
    fun 読み上げの操作で_1_つずつ動かす() = run { reordered ->
        onNodeWithTag("row-c").performCustomAccessibilityActionWithLabel("上に移す")
        waitForIdle()
        assertEquals(listOf("a", "c", "b", "d"), reordered())
    }
}
