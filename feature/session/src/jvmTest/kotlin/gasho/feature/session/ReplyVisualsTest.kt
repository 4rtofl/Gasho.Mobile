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
import gasho.core.protocol.ReplyCard
import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptRole
import kotlin.test.Test

private const val DONUT = """{"v":1,"component":"donut-chart","title":"エージェント別のセッション","caption":"この 30 日","source":"gasho-daemon session list","format":{"unit":"件"},"data":[{"label":"Claude Code","value":142},{"label":"Codex","value":71}]}"""

private const val TABLE = """{"v":1,"component":"data-table","title":"売れ筋の商品","source":"見本のデータ","columns":[{"key":"name","label":"商品","type":"text","primary":true},{"key":"revenue","label":"売上","type":"number","format":{"style":"currency"}},{"key":"trend","label":"14 日","type":"sparkline"},{"key":"change","label":"増減","type":"delta","goodWhen":"up"}],"rows":[{"name":"A","revenue":1200,"trend":[3,5,4],"change":3.2},{"name":"B","revenue":3400,"trend":[8,6],"change":-1.5}],"defaultSort":{"key":"revenue","dir":"desc"}}"""

/** gasho-daemon の crate `g2rusl` が、見本の文（`fixtures/good/choose`）から作る描いた姿の文。 */
private const val WORDS = "どの案で進めますか\n案（返事に書いてください）\n  ・A 今の形のまま出す：今日中\n  ・B 見出しをそろえてから出す：1〜2 日"

private val CARD = ReplyCard(ticket = "6tqf2d", source = "<Card title=\"どの案で進めますか\"></Card>", words = WORDS)

private const val CARD_REPLY = "案は 2 つです。\n\n[g2:6tqf2d]\n\n急ぐなら A です。"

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

    /** Claude の発言 1 つを、会話の行として出す。 */
    private fun shownEntry(text: String, cards: List<ReplyCard>?, check: androidx.compose.ui.test.ComposeUiTest.() -> Unit) = runDesktopComposeUiTest {
        val entry = TranscriptEntry(uuid = "a-1", role = TranscriptRole.Assistant, blocks = listOf(TranscriptBlock.Text(text, cards)))
        setContent { GashoTheme { LayerHost { TranscriptRow(TranscriptItem.Entry("a-1", entry)) } } }
        check()
    }

    @Test
    fun 描いた姿の文が付いた札は_行の代わりに題と文を枠に出す() = shownEntry(CARD_REPLY, listOf(CARD)) {
        onNodeWithText("案は 2 つです。").assertExists()
        onNodeWithText("どの案で進めますか").assertExists()
        onNodeWithText("案（返事に書いてください）\n  ・A 今の形のまま出す：今日中\n  ・B 見出しをそろえてから出す：1〜2 日").assertExists()
        onNodeWithText("動かすには、パソコンの Gasho Canary で開いてください。").assertExists()
        onNodeWithText("急ぐなら A です。").assertExists()
        onAllNodesWithText("[g2:", substring = true).assertCountEquals(0)
        // G2RUSL の文は出さない。
        onAllNodesWithText("<Card", substring = true).assertCountEquals(0)
    }

    @Test
    fun 題だけの文は_題だけを枠に出す() = shownEntry("[g2:6tqf2d]", listOf(CARD.copy(words = "題だけ"))) {
        onNodeWithText("題だけ").assertExists()
        onNodeWithText(CARD_ON_DESKTOP).assertExists()
    }

    @Test
    fun 文が付いていない札は行のまま出す() {
        for (cards in listOf(null, emptyList(), listOf(CARD.copy(ticket = "abc123")))) shownEntry(CARD_REPLY, cards) {
            onNodeWithText("案は 2 つです。").assertExists()
            onNodeWithText("[g2:6tqf2d]").assertExists()
            onNodeWithText("急ぐなら A です。").assertExists()
            onAllNodesWithText(CARD_ON_DESKTOP).assertCountEquals(0)
        }
    }

    @Test
    fun 札と図のある返答は_どちらも枠に出す() = shownEntry("$CARD_REPLY\n\n${reply(DONUT)}", listOf(CARD)) {
        onNodeWithText("どの案で進めますか").assertExists()
        onNodeWithText(CARD_ON_DESKTOP).assertExists()
        onNodeWithText("エージェント別のセッション").assertExists()
        onNodeWithText(VISUAL_ON_WEB).assertExists()
    }
}
