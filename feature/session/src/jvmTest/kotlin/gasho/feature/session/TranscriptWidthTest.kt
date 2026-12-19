// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.LayerHost
import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptRole
import gasho.core.state.TranscriptState
import kotlin.test.Test
import kotlin.test.assertEquals

private const val FOOTER = "footer"

/** コードブロックの上の行の、左右の余白（`CodeBlock` の `padding(start = 14.dp, end = 6.dp)`）。 */
private const val CODE_START = 14f
private const val CODE_END = 6f

/**
 * 会話の行の左右の端が、入力欄の左右の端とそろう（4rtofl/Gasho.Epic#1055）。幅の広い形では、どちらも 768dp で真ん中に寄る。
 * 狭い形では、どちらも左右に同じ余白（16dp、768dp 以上は 24dp）を取る。行の端は、幅いっぱいに広がる返答のコードブロックで測る。
 */
@OptIn(ExperimentalTestApi::class)
class TranscriptWidthTest {
    /** 幅 [width]dp の窓で、返答の行と入力欄の左右の端を測る。密度は 1 なので、px が dp。 */
    private fun measure(width: Int): Pair<Rect, Rect> {
        var row = Rect.Zero
        var footer = Rect.Zero
        runDesktopComposeUiTest(width = width, height = 800) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    GashoTheme {
                        LayerHost {
                            Transcript(
                                state = TranscriptState(entries = listOf(REPLY), total = 1),
                                source = SOURCE,
                                onLoadOlder = {},
                                onRetry = {},
                                footer = { Box(Modifier.fillMaxWidth().height(40.dp).testTag(FOOTER)) },
                            )
                        }
                    }
                }
            }
            val language = onNodeWithText("kotlin").fetchSemanticsNode().boundsInRoot
            val copy = onNodeWithContentDescription("コードをコピー").fetchSemanticsNode().boundsInRoot
            row = Rect(language.left - CODE_START, language.top, copy.right + CODE_END, copy.bottom)
            footer = onNodeWithTag(FOOTER).fetchSemanticsNode().boundsInRoot
        }
        return row to footer
    }

    private fun assertAligned(width: Int, left: Float, right: Float) {
        val (row, footer) = measure(width)
        assertEquals(left, footer.left, 0.5f, "入力欄の左端（幅 $width）")
        assertEquals(right, footer.right, 0.5f, "入力欄の右端（幅 $width）")
        assertEquals(footer.left, row.left, 0.5f, "返答の左端（幅 $width）")
        assertEquals(footer.right, row.right, 0.5f, "返答の右端（幅 $width）")
    }

    @Test
    fun 幅の広い形では_返答と入力欄がどちらも_768dp_で真ん中に寄る() = assertAligned(1180, left = 206f, right = 974f)

    @Test
    fun 幅が_768dp_に近いと_返答と入力欄がどちらも左右に_24dp_を取る() = assertAligned(800, left = 24f, right = 776f)

    @Test
    fun 狭い形では_返答と入力欄がどちらも左右に_16dp_を取る() = assertAligned(393, left = 16f, right = 377f)
}

private val SOURCE = MediaSource("m-1", "s-1", online = true, connected = true, origin = "http://100.64.0.1:7740")

private val REPLY = TranscriptEntry(
    uuid = "a-1",
    role = TranscriptRole.Assistant,
    blocks = listOf(TranscriptBlock.Text("直しました。\n\n```kotlin\nval side = chatSide(maxWidth, inset)\n```")),
)
