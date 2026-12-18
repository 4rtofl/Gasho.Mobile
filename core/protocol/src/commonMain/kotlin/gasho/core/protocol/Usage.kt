// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive

// トークン・コンテキスト・プランの使用量・メモリ。

/** セッションのコンテキストの使い方（`ContextWindow`）。 */
@Serializable
data class ContextWindow(
    val used: RoundedLong,
    val size: RoundedLong,
    val percent: RoundedInt,
    val at: RoundedLong,
)

/** Claude.ai のプランの 1 つの上限（`UsageWindow`）。`percent` は 0〜100。 */
@Serializable
data class UsageWindow(
    val percent: Double,
    val resetsAt: RoundedLong,
)

/** Claude Code の status line から読んだプランの上限（`PlanLimits`）。 */
@Serializable
data class PlanLimits(
    val fiveHour: UsageWindow? = null,
    val sevenDay: UsageWindow? = null,
    val at: RoundedLong,
)

/** get_usage で読んだプランの 1 つの上限（`PlanUsageWindow`）。 */
@Serializable
data class PlanUsageWindow(
    val percent: Double,
    val resetsAt: RoundedLong? = null,
)

/** get_usage で読んだプランの上限（`PlanUsage`）。 */
@Serializable
data class PlanUsage(
    val at: RoundedLong,
    val available: Boolean,
    val fiveHour: PlanUsageWindow? = null,
    val sevenDay: PlanUsageWindow? = null,
    val sevenDaySonnet: PlanUsageWindow? = null,
    val models: List<ModelUsageWindow>,
    val account: String? = null,
) {
    /** 1 つのモデルの週の上限（`PlanUsageWindow & { name: string }`）。 */
    @Serializable
    data class ModelUsageWindow(
        val percent: Double,
        val resetsAt: RoundedLong? = null,
        val name: String,
    )
}

/** Codex が使う ChatGPT のプランの 1 つの上限（`CodexLimitWindow`）。`percent` は 0〜100。 */
@Serializable
data class CodexLimitWindow(
    val percent: Double,
    val minutes: RoundedInt? = null,
    val resetsAt: RoundedLong? = null,
)

/** Codex の app-server が伝えたプランの上限（`CodexLimits`）。 */
@Serializable
data class CodexLimits(
    val primary: CodexLimitWindow? = null,
    val secondary: CodexLimitWindow? = null,
    val plan: String? = null,
    val at: RoundedLong,
)

/** Antigravity のモデルの 1 つのグループ（`AntigravityUsageGroup`）。グループの中のモデルは、5 時間と週の上限を分け合う。 */
@Serializable
data class AntigravityUsageGroup(
    val name: String,
    /** agy が呼ぶモデルの名前。 */
    val models: List<String>,
    val fiveHour: PlanUsageWindow? = null,
    val weekly: PlanUsageWindow? = null,
)

/** `agy usage --json` で読んだ、Antigravity のアカウントの上限（`AntigravityUsage`）。agy が言わないときは `groups` が空。 */
@Serializable
data class AntigravityUsage(
    val at: RoundedLong,
    val groups: List<AntigravityUsageGroup>,
)

/** Gasho サーバーが知っている working server のプランの使用量（`MachineUsage`）。 */
@Serializable
data class MachineUsage(
    val usage: PlanUsage? = null,
    val error: String? = null,
    val reading: Boolean? = null,
    val codex: CodexLimits? = null,
    val antigravity: AntigravityUsage? = null,
)

/** 返答ごとに Claude Code が記録するトークン（`TokenUsage`）。 */
@Serializable
data class TokenUsage(
    val input: RoundedLong,
    val output: RoundedLong,
    val cacheWrite: RoundedLong,
    val cacheRead: RoundedLong,
)

/** 1 日に使ったトークン（`TokenDay`、JSON では `[日付, トークン]`）。日付は日本時間の YYYY-MM-DD。 */
@Serializable(with = TokenDaySerializer::class)
data class TokenDay(val day: String, val tokens: Long)

/** 1 時間に使ったトークン（`SessionInfo.tokenHours` の 1 つ、JSON では `[その時の始まりの ms, 使った量]`）。 */
@Serializable(with = TokenHourSerializer::class)
data class TokenHour(val at: Long, val usage: TokenUsage)

/** working server のメモリ（`MachineMemory`）。バイト数。 */
@Serializable
data class MachineMemory(
    val total: RoundedLong,
    val used: RoundedLong,
)

object TokenDaySerializer : KSerializer<TokenDay> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("gasho.TokenDay")

    override fun deserialize(decoder: Decoder): TokenDay {
        val (input, items) = decodePair(decoder, "TokenDay")
        val day = (items[0] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: throw SerializationException("TokenDay の日付が文字列ではありません")
        return TokenDay(day, input.json.decodeFromJsonElement(RoundedLongSerializer, items[1]))
    }

    override fun serialize(encoder: Encoder, value: TokenDay) {
        (encoder as JsonEncoder).encodeJsonElement(JsonArray(listOf(JsonPrimitive(value.day), JsonPrimitive(value.tokens))))
    }
}

object TokenHourSerializer : KSerializer<TokenHour> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor("gasho.TokenHour")

    override fun deserialize(decoder: Decoder): TokenHour {
        val (input, items) = decodePair(decoder, "TokenHour")
        return TokenHour(
            at = input.json.decodeFromJsonElement(RoundedLongSerializer, items[0]),
            usage = input.json.decodeFromJsonElement(TokenUsage.serializer(), items[1]),
        )
    }

    override fun serialize(encoder: Encoder, value: TokenHour) {
        val output = encoder as JsonEncoder
        output.encodeJsonElement(JsonArray(listOf(JsonPrimitive(value.at), output.json.encodeToJsonElement(TokenUsage.serializer(), value.usage))))
    }
}

private fun decodePair(decoder: Decoder, name: String): Pair<JsonDecoder, List<JsonElement>> {
    val input = decoder as? JsonDecoder ?: throw SerializationException("$name は JSON でだけ読めます")
    val array = input.decodeJsonElement() as? JsonArray ?: throw SerializationException("$name は JSON の配列です")
    if (array.size < 2) throw SerializationException("$name の配列は 2 つの値を持ちます")
    return input to array
}
