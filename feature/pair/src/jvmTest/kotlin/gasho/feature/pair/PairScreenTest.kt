// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.pair

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.test.ComposeUiTest
import gasho.core.client.GashoServer
import gasho.core.designsystem.GashoTheme
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 登録の画面の操作（Web の `views/pair.tsx` と同じ決まり）。 */
@OptIn(ExperimentalTestApi::class)
class PairScreenTest {
    private data class Sent(val server: GashoServer, val code: String, val name: String)

    private val sent = mutableListOf<Sent>()

    private fun ComposeUiTest.show(server: String = "", answer: suspend () -> String? = { null }) {
        setContent {
            GashoTheme {
                PairScreen(PairUiState(server = server, name = "iPhone"), onPair = { s, c, n ->
                    sent += Sent(s, c, n)
                    answer()
                })
            }
        }
    }

    private fun ComposeUiTest.field(label: String) = onNodeWithContentDescription(label)

    private fun hasValue(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString(text))

    @Test
    fun 打った登録コードを大文字にする() = runComposeUiTest {
        show()
        field(PairText.CODE).performTextInput("abcd-efgh")
        field(PairText.CODE).assert(hasValue("ABCD-EFGH"))
    }

    @Test
    fun URL_とコードと名前がそろうまで送れない() = runComposeUiTest {
        show()
        onNodeWithText(PairText.SUBMIT).assertIsNotEnabled()
        field(PairText.SERVER).performTextInput("100.64.0.1:7740")
        onNodeWithText(PairText.SUBMIT).assertIsNotEnabled()
        field(PairText.CODE).performTextInput("ABCD-EFGH")
        onNodeWithText(PairText.SUBMIT).assertIsEnabled()
        field(PairText.NAME).performTextReplacement("   ")
        onNodeWithText(PairText.SUBMIT).assertIsNotEnabled()
    }

    @Test
    fun 送ると読んだ_URL_とコードと名前を渡し_返った言葉を出す() = runComposeUiTest {
        val answer = CompletableDeferred<String?>()
        show(server = "http://100.64.0.1:7740", answer = { answer.await() })
        field(PairText.CODE).performTextInput("abcd-efgh")
        field(PairText.NAME).performTextReplacement(" 自分の iPhone ")
        onNodeWithText(PairText.SUBMIT).performClick()

        assertEquals(listOf(Sent(GashoServer.parse("http://100.64.0.1:7740")!!, "ABCD-EFGH", "自分の iPhone")), sent)
        onNodeWithText(PairText.SUBMITTING).assertIsNotEnabled()

        answer.complete("コードが正しくないか、使用済みか、期限が切れています。")
        waitForIdle()
        onNodeWithText("コードが正しくないか、使用済みか、期限が切れています。").assertExists()
        onNodeWithText(PairText.SUBMIT).assertIsEnabled()
    }

    @Test
    fun URL_を読めなければ送らずに知らせる() = runComposeUiTest {
        show(server = "http://")
        field(PairText.CODE).performTextInput("ABCD-EFGH")
        onNodeWithText(PairText.SUBMIT).performClick()
        onNodeWithText(PairText.BAD_SERVER).assertExists()
        assertEquals(emptyList(), sent)
    }

    @Test
    fun 名前の欄で完了を押すと送る() = runComposeUiTest {
        show(server = "100.64.0.1:7740")
        field(PairText.CODE).performTextInput("ABCD-EFGH")
        field(PairText.NAME).performImeAction()
        assertEquals("iPhone", sent.single().name)
        assertEquals("http://100.64.0.1:7740", sent.single().server.toString().removeSuffix("/"))
    }

    @Test
    fun 名前は_60_文字まで() = runComposeUiTest {
        show()
        field(PairText.NAME).performTextReplacement("あ".repeat(61))
        field(PairText.NAME).assert(hasValue("あ".repeat(60)))
    }

    @Test
    fun 登録できたらエラーを消す() = runComposeUiTest {
        var answer: String? = "エラー（500）：internal error"
        show(server = "100.64.0.1:7740", answer = { answer })
        field(PairText.CODE).performTextInput("ABCD-EFGH")
        onNodeWithText(PairText.SUBMIT).performClick()
        onNodeWithText("エラー（500）：internal error").assertExists()
        answer = null
        onNodeWithText(PairText.SUBMIT).performClick()
        onNodeWithText("エラー（500）：internal error").assertDoesNotExist()
        assertEquals(2, sent.size)
    }

    @Test
    fun 接続先を変えるを押すと知らせる() = runComposeUiTest {
        var changes = 0
        setContent { GashoTheme { UnreachableScreen(onChangeServer = { changes++ }) } }
        onNodeWithText(PairText.CHANGE_SERVER).performClick()
        assertEquals(1, changes)
    }
}
