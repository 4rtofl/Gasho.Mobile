// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import kotlin.math.floor

/**
 * 整数のフィールドを、有限の小数でも四捨五入して読む（4rtofl/Gasho.Mobile#2 の受ける側の決まり 3）。
 * 丸め方は JavaScript の `Math.round` と同じ `floor(x + 0.5)`（`-1.5` は `-1`）。`kotlin.math.round` は偶数へ丸めるので使わない。
 * 書くときは整数で書く。
 */
object RoundedIntSerializer : KSerializer<Int> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("gasho.RoundedInt", PrimitiveKind.INT)

    override fun deserialize(decoder: Decoder): Int {
        val value = decodeRounded(decoder)
        if (value < Int.MIN_VALUE || value > Int.MAX_VALUE) throw SerializationException("整数の範囲を超えています: $value")
        return value.toInt()
    }

    override fun serialize(encoder: Encoder, value: Int) = encoder.encodeInt(value)
}

/** [RoundedIntSerializer] の Long 版。時刻（ms）や大きな数に使う。 */
object RoundedLongSerializer : KSerializer<Long> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("gasho.RoundedLong", PrimitiveKind.LONG)

    override fun deserialize(decoder: Decoder): Long = decodeRounded(decoder)

    override fun serialize(encoder: Encoder, value: Long) = encoder.encodeLong(value)
}

private fun decodeRounded(decoder: Decoder): Long {
    if (decoder !is JsonDecoder) return decoder.decodeLong()
    val element = decoder.decodeJsonElement()
    val primitive = element as? JsonPrimitive ?: throw SerializationException("数ではありません: $element")
    if (primitive.isString) throw SerializationException("数ではありません: $primitive")
    primitive.longOrNull?.let { return it }
    val number = primitive.doubleOrNull ?: throw SerializationException("数ではありません: $primitive")
    if (!number.isFinite()) throw SerializationException("有限の数ではありません: $primitive")
    val rounded = floor(number + 0.5)
    if (rounded < Long.MIN_VALUE.toDouble() || rounded >= Long.MAX_VALUE.toDouble()) {
        throw SerializationException("整数の範囲を超えています: $primitive")
    }
    return rounded.toLong()
}

/** 四捨五入して読む整数（[RoundedIntSerializer]）。TypeScript の `number` のうち、数（pid、件数、番号、位置）に使う。 */
typealias RoundedInt = @Serializable(with = RoundedIntSerializer::class) Int

/** 四捨五入して読む整数（[RoundedLongSerializer]）。時刻（ms）・バイト数・トークン数に使う。 */
typealias RoundedLong = @Serializable(with = RoundedLongSerializer::class) Long
