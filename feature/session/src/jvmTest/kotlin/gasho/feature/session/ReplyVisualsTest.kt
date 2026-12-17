// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.LayerHost
import kotlin.test.Test

private const val DONUT = """{"v":1,"component":"donut-chart","title":"エージェント別のセッション","caption":"この 30 日","source":"gasho-daemon session list","format":{"unit":"件"},"data":[{"label":"Claude Code","value":142},{"label":"Codex","value":71}]}"""

private const val TABLE = """{"v":1,"component":"data-table","title":"売れ筋の商品","source":"見本のデータ","columns":[{"key":"name","label":"商品","type":"text","primary":true},{"key":"revenue","label":"売上","type":"number","format":{"style":"currency"}},{"key":"trend","label":"14 日","type":"sparkline"},{"key":"change","label":"増減","type":"delta","goodWhen":"up"}],"rows":[{"name":"A","revenue":1200,"trend":[3,5,4],"change":3.2},{"name":"B","revenue":3400,"trend":[8,6],"change":-1.5}],"defaultSort":{"key":"revenue","dir":"desc"}}"""

private fun reply(json: String) = "数えました。\n\n```gasho-ui\n$json\n```\n\nClaude Code が多いです。"

/**
 * 返答の `gasho-ui` のブロック（4rtofl/Gasho.Epic#647）。読めるブロックを題・補足・表・出どころと
 * 「図は Web の画面で表示されます」で出す。読めないブロックは、今までどおりのコードブロック（言語の名前とコピー）。
 */
@OptIn(ExperimentalTestApi::class)
class ReplyVisualsTest {
    private fun shown(text: String, dataTable: Boolean = false, check: androidx.compose.ui.test.ComposeUiTest.() -> Unit) = runDesktopComposeUiTest {
        setContent {
            GashoTheme {
                LayerHost {
                    CompositionLocalProvider(LocalReplyDataTable provides dataTable) {
                        ReplyMarkdown(text, GashoTheme.colors.foreground)
                    }
                }
            }
        }
        check()
    }

    @Test
    fun 読めるブロックを題と表で出し_返答の残りも描く() = shown(reply(DONUT)) {
        onNodeWithText("数えました。").assertExists()
        onNodeWithText("エージェント別のセッション").assertExists()
        onNodeWithText("この 30 日").assertExists()
        onNodeWithText("項目").assertExists()
        onNodeWithText("割合").assertExists()
        onNodeWithText("142 件").assertExists()
        onNodeWithText("66.7%").assertExists()
        onNodeWithText("合計 213 件").assertExists()
        onNodeWithText("出どころ：gasho-daemon session list").assertExists()
        onNodeWithText(VISUAL_ON_WEB).assertExists()
        onNodeWithText("Claude Code が多いです。").assertExists()
        onAllNodesWithText("gasho-ui").assertCountEquals(0)
    }

    @Test
    fun 読めないブロックはコードブロックのまま_返答の残りは描く() = shown(
        reply("""{"component":"pie-chart","data":[]}""") + "\n\n" + reply("""{"component":"donut-chart","data":[{"label":"a","value":1},]}"""),
    ) {
        onAllNodesWithText("gasho-ui").assertCountEquals(2)
        onAllNodesWithText(VISUAL_ON_WEB).assertCountEquals(0)
        onAllNodesWithText("Claude Code が多いです。").assertCountEquals(2)
    }

    @Test
    fun ほかの言語のコードブロックは今のまま() = shown("```kotlin\nval a = 1\n```") {
        onNodeWithText("kotlin").assertExists()
        onNodeWithText("val a = 1").assertExists()
    }

    @Test
    fun reply_data_table_が_On_なら_data_table_を題と表で出す() = shown(reply(TABLE), dataTable = true) {
        onNodeWithText("売れ筋の商品").assertExists()
        onNodeWithText("商品").assertExists()
        onNodeWithText("14 日").assertExists()
        onNodeWithText("￥3,400").assertExists()
        onNodeWithText("8 → 6").assertExists()
        onNodeWithText("-1.5%").assertExists()
        onNodeWithText("3 → 4").assertExists()
        onNodeWithText("+3.2%").assertExists()
        onNodeWithText("出どころ：見本のデータ").assertExists()
        onNodeWithText(TABLE_ON_WEB).assertExists()
        onAllNodesWithText(VISUAL_ON_WEB).assertCountEquals(0)
        onAllNodesWithText("gasho-ui").assertCountEquals(0)
    }

    @Test
    fun reply_data_table_が_Off_なら_data_table_はコードブロックのまま() = shown(reply(TABLE) + "\n\n" + reply(DONUT)) {
        onAllNodesWithText("gasho-ui").assertCountEquals(1)
        onAllNodesWithText(TABLE_ON_WEB).assertCountEquals(0)
        onNodeWithText("エージェント別のセッション").assertExists()
        onAllNodesWithText(VISUAL_ON_WEB).assertCountEquals(1)
    }
}
