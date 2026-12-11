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

private fun reply(json: String) = "数えました。\n\n```gasho-ui\n$json\n```\n\nClaude Code が多いです。"

/**
 * 返答の `gasho-ui` のブロック（4rtofl/Gasho.Epic#647）。reply-visuals が有効なら、読めるブロックを題・補足・表・出どころと
 * 「図は Web の画面で表示されます」で出す。Off のときと読めないブロックは、今までどおりのコードブロック（言語の名前とコピー）。
 */
@OptIn(ExperimentalTestApi::class)
class ReplyVisualsTest {
    private fun shown(text: String, on: Boolean, check: androidx.compose.ui.test.ComposeUiTest.() -> Unit) = runDesktopComposeUiTest {
        setContent {
            GashoTheme {
                LayerHost {
                    CompositionLocalProvider(LocalReplyVisuals provides on) { ReplyMarkdown(text, GashoTheme.colors.foreground) }
                }
            }
        }
        check()
    }

    @Test
    fun On_なら読めるブロックを題と表で出し_返答の残りも描く() = shown(reply(DONUT), on = true) {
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
    fun Off_ならコードブロックのまま() = shown(reply(DONUT), on = false) {
        onNodeWithText("gasho-ui").assertExists()
        onNodeWithText("コピー").assertExists()
        onAllNodesWithText(VISUAL_ON_WEB).assertCountEquals(0)
        onAllNodesWithText("142 件").assertCountEquals(0)
    }

    @Test
    fun 読めないブロックはコードブロックのまま_返答の残りは描く() = shown(
        reply("""{"component":"pie-chart","data":[]}""") + "\n\n" + reply("""{"component":"donut-chart","data":[{"label":"a","value":1},]}"""),
        on = true,
    ) {
        onAllNodesWithText("gasho-ui").assertCountEquals(2)
        onAllNodesWithText(VISUAL_ON_WEB).assertCountEquals(0)
        onAllNodesWithText("Claude Code が多いです。").assertCountEquals(2)
    }

    @Test
    fun ほかの言語のコードブロックは_On_でも今のまま() = shown("```kotlin\nval a = 1\n```", on = true) {
        onNodeWithText("kotlin").assertExists()
        onNodeWithText("val a = 1").assertExists()
    }
}
