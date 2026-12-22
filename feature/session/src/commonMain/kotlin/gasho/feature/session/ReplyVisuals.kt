// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.markdown.CodeBlock
import gasho.core.designsystem.markdown.LocalChatScale
import gasho.core.designsystem.markdown.LocalCodeFence
import gasho.core.designsystem.markdown.MarkdownText
import gasho.core.designsystem.markdown.MarkdownTable
import gasho.core.designsystem.markdown.MdAlign
import gasho.core.designsystem.markdown.MdBlock
import gasho.core.designsystem.markdown.MdInline
import gasho.core.designsystem.markdown.scaled
import gasho.core.designsystem.relaxed
import gasho.core.designsystem.ring
import gasho.core.designsystem.semibold
import gasho.core.protocol.ReplyCard
import gasho.core.state.visuals.DATA_TABLE
import gasho.core.state.visuals.ReplyVisual
import gasho.core.state.visuals.VISUAL_LANG
import gasho.core.state.visuals.readReplyVisual

// 返答の `gasho-ui` のブロック（4rtofl/Gasho.Epic#647）。アプリは図を描かず、題・補足・表・出どころと
// 「図は Web の画面で表示されます」で出す。読めないブロックは、今までどおりのコードブロック。
// G2RUSL の札（4rtofl/Gasho.Epic#1460）は、描いた姿の文が付いていれば、図と同じ枠に題と文で出す。
// 表の部品 data-table（4rtofl/Gasho.Epic#851）は、Beta 機能 reply-data-table が有効なときだけ、題と表で出す。

/** 図の代わりの表の下に添える言葉。 */
internal const val VISUAL_ON_WEB = "図は Web の画面で表示されます"

/** data-table の表の下に添える言葉（Web では並べ替えと検索のできる表になる）。 */
internal const val TABLE_ON_WEB = "並べ替えと検索は Web の画面でできます"

/** G2RUSL の札の文の下に添える言葉。 */
internal const val CARD_ON_DESKTOP = "動かすには、パソコンの Gasho Canary で開いてください。"

/** 札の枠と、その前後の文の空き（コードブロックの上下と同じ）。 */
private val CARD_GAP = 16.dp

/** 返答の data-table を表で出すか（Beta 機能 reply-data-table）。Off なら、読めないブロックと同じくコードブロックのまま。 */
internal val LocalReplyDataTable = staticCompositionLocalOf { false }

private val VisualFence: @Composable (String, String) -> Unit = { language, code -> ReplyFence(language, code) }

/** Claude の返答の Markdown。`gasho-ui` のブロックを表で、[cards] の付いた札の行を描いた姿の文で出す。 */
@Composable
internal fun ReplyMarkdown(text: String, color: Color, cards: List<ReplyCard>? = null) {
    val parts = remember(text, cards) { replyParts(text, cards) }
    CompositionLocalProvider(LocalCodeFence provides VisualFence) {
        val only = parts.singleOrNull()
        if (only != null) {
            ReplyPartView(only, color)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(CARD_GAP)) { for (p in parts) ReplyPartView(p, color) }
        }
    }
}

@Composable
private fun ReplyPartView(part: ReplyPart, color: Color) = when (part) {
    is ReplyPart.Text -> MarkdownText(part.text, color = color)
    is ReplyPart.Card -> ReplyCardView(part.words)
}

@Composable
private fun ReplyFence(language: String, code: String) {
    // 書いている途中のブロックは読めないので、閉じて読めるまではコードブロックで出る。
    val dataTable = LocalReplyDataTable.current
    val visual = remember(language, code, dataTable) { if (language == VISUAL_LANG) readReplyVisual(code, dataTable) else null }
    if (visual == null) CodeBlock(language, code) else ReplyVisualView(visual)
}

/** 図と札の代わりの枠（コードブロックと同じ `rounded-xl ring-1`）。 */
@Composable
private fun ReplyFrame(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val white = GashoTheme.tailwind.white
    Column(
        modifier
            .fillMaxWidth()
            .ring(white.copy(alpha = 0.07f), 14.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(white.copy(alpha = 0.03f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** 枠の中の題。 */
@Composable
private fun ReplyFrameTitle(title: String) {
    Text(title, Modifier.semantics { heading() }, style = GashoTheme.type.sm.semibold.scaled(LocalChatScale.current), color = GashoTheme.colors.foreground)
}

/** G2RUSL の札の代わり。描いた姿の文の 1 行目を題に、残りを文に出し、下にパソコンで動かせることを添える。 */
@Composable
private fun ReplyCardView(words: String) {
    val colors = GashoTheme.colors
    val scale = LocalChatScale.current
    val shown = words.trim()
    val body = shown.substringAfter('\n', "").trimEnd()
    ReplyFrame {
        ReplyFrameTitle(shown.substringBefore('\n').trimEnd())
        if (body.isNotBlank()) Text(body, style = GashoTheme.type.sm.relaxed.scaled(scale), color = colors.foreground)
        Text(CARD_ON_DESKTOP, style = GashoTheme.type.xs.scaled(scale), color = colors.mutedForeground)
    }
}

/** 図の代わりの枠の中身。題・補足・表・注記・出どころ・Web で図になること。 */
@Composable
internal fun ReplyVisualView(visual: ReplyVisual, modifier: Modifier = Modifier) {
    val colors = GashoTheme.colors
    val xs = GashoTheme.type.xs.scaled(LocalChatScale.current)
    val table = remember(visual) {
        MdBlock.Table(
            aligns = visual.table.numeric.map { if (it) MdAlign.Right else MdAlign.Left },
            header = visual.table.head.map { listOf(MdInline.Text(it)) },
            rows = visual.table.rows.map { row -> row.map { listOf(MdInline.Text(it)) } },
        )
    }
    ReplyFrame(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ReplyFrameTitle(visual.title)
            visual.caption?.let { Text(it, style = xs, color = colors.mutedForeground) }
        }
        MarkdownTable(table, colors.foreground)
        visual.table.note?.let { Text(it, style = xs, color = colors.mutedForeground) }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            visual.source?.let { Text("出どころ：$it", style = xs, color = colors.mutedForeground) }
            Text(if (visual.component == DATA_TABLE) TABLE_ON_WEB else VISUAL_ON_WEB, style = xs, color = colors.mutedForeground)
        }
    }
}
