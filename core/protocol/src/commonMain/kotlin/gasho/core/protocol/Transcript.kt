// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// 会話の記録。

/** Claude が送ったファイル（`SentFile`）。 */
@Serializable
data class SentFile(
    val path: String,
    val kind: SentFileKind,
)

/** SendUserFile の 1 回の呼び出しで送ったファイル（`SentFiles`）。 */
@Serializable
data class SentFiles(
    val files: List<SentFile>,
    val caption: String? = null,
    val attach: Boolean? = null,
)

/**
 * 返答に札（`[g2:<ticket>]` だけの行）で置かれた G2RUSL（`ReplyCard`、4rtofl/Gasho.Epic#1460）。アプリは動く部品を描かないので、
 * 使うのは [words]（描いた姿の文）だけで、[source]（G2RUSL の文）は読まない。
 */
@Serializable
data class ReplyCard(
    val ticket: String,
    val source: String,
    val words: String,
)

/** 発言の中の 1 つの塊（`TranscriptBlock`）。知らない `type` は [Unknown] で受ける。 */
@Serializable(with = TranscriptBlock.Serializer::class)
sealed interface TranscriptBlock {
    @Serializable
    data class Text(
        val text: String,
        /** [text] に札のある G2RUSL。札が無いときと、古い gasho-daemon では null。 */
        val cards: List<ReplyCard>? = null,
    ) : TranscriptBlock

    @Serializable
    data class ToolUse(
        val id: String? = null,
        val name: String,
        val input: String,
        val summary: String? = null,
        val sent: SentFiles? = null,
    ) : TranscriptBlock

    @Serializable
    data class ToolResult(
        val toolUseId: String? = null,
        val content: String,
        val isError: Boolean,
    ) : TranscriptBlock

    @Serializable
    data object Image : TranscriptBlock

    data class Unknown(val type: String?, val json: JsonObject) : TranscriptBlock

    object Serializer : TaggedUnionSerializer<TranscriptBlock>(
        serialName = "gasho.TranscriptBlock",
        cases = listOf(
            tagged("text", Text.serializer()),
            tagged("tool_use", ToolUse.serializer()),
            tagged("tool_result", ToolResult.serializer()),
            tagged("image", Image.serializer()),
        ),
        unknown = ::Unknown,
        unknownJson = { (it as? Unknown)?.json },
    )
}

@Serializable
data class TranscriptEntry(
    val uuid: String,
    val ts: String? = null,
    val role: TranscriptRole,
    val blocks: List<TranscriptBlock>,
    val isSidechain: Boolean? = null,
    val interrupted: Boolean? = null,
    val compaction: Compaction? = null,
)

/** 会話の 1 ページ（`TranscriptPage`）。`start` は `entries[0]` の位置、`total` は全部の数。 */
@Serializable
data class TranscriptPage(
    val entries: List<TranscriptEntry>,
    val start: RoundedInt,
    val total: RoundedInt,
    val error: String? = null,
)
