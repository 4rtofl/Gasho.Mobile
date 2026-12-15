// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.buildClassSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.reflect.KClass

/**
 * `type` の値で中身の形が決まる union（TypeScript の `{ type: "a"; … } | { type: "b"; … }`）を読み書きする。
 * 知らない `type` は [unknown] で受け、メッセージを落とさない（4rtofl/Gasho.Mobile#2 の受ける側の決まり 1）。
 */
open class TaggedUnionSerializer<T : Any>(
    private val serialName: String,
    val cases: List<TaggedCase<out T>>,
    private val unknown: (type: String?, json: JsonObject) -> T,
    private val unknownJson: (T) -> JsonObject?,
    val key: String = "type",
) : KSerializer<T> {
    override val descriptor: SerialDescriptor = buildClassSerialDescriptor(serialName)

    private val byType: Map<String, TaggedCase<out T>> = buildMap {
        for (case in cases) for (type in case.types) check(put(type, case) == null) { "$serialName の $key \"$type\" が重なっています" }
    }

    /** 知っている `type` の値。 */
    val types: Set<String> get() = byType.keys

    override fun deserialize(decoder: Decoder): T {
        val input = decoder as? JsonDecoder ?: throw SerializationException("$serialName は JSON でだけ読めます")
        val json = input.decodeJsonElement() as? JsonObject ?: throw SerializationException("$serialName は JSON のオブジェクトです")
        return fromJson(input.json, json)
    }

    override fun serialize(encoder: Encoder, value: T) {
        val output = encoder as? JsonEncoder ?: throw SerializationException("$serialName は JSON でだけ書けます")
        output.encodeJsonElement(toJson(output.json, value))
    }

    fun fromJson(json: Json, value: JsonObject): T {
        val type = (value[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val case = type?.let(byType::get) ?: return unknown(type, value)
        return case.decode(json, key, type, value)
    }

    fun toJson(json: Json, value: T): JsonObject {
        unknownJson(value)?.let { return it }
        val case = cases.firstOrNull { it.owns(value) } ?: throw SerializationException("${value::class} は $serialName にありません")
        @Suppress("UNCHECKED_CAST")
        return (case as TaggedCase<T>).encode(json, key, value)
    }
}

/** union の 1 つの形。[types] のどれかの値を持つ JSON を読み書きする。 */
interface TaggedCase<T : Any> {
    val types: Set<String>

    fun owns(value: Any): Boolean

    fun decode(json: Json, key: String, type: String, value: JsonObject): T

    fun encode(json: Json, key: String, value: T): JsonObject
}

/** 1 つの `type` の値が 1 つの class になる形。`type` 以外のフィールドを [serializer] で読み書きする。 */
class TaggedClass<T : Any>(
    val type: String,
    private val kClass: KClass<T>,
    val serializer: KSerializer<T>,
) : TaggedCase<T> {
    override val types: Set<String> = setOf(type)

    override fun owns(value: Any): Boolean = kClass.isInstance(value)

    override fun decode(json: Json, key: String, type: String, value: JsonObject): T =
        json.decodeFromJsonElement(serializer, JsonObject(value - key))

    override fun encode(json: Json, key: String, value: T): JsonObject =
        JsonObject(mapOf(key to JsonPrimitive(type)) + json.encodeToJsonElement(serializer, value).jsonObject)
}

inline fun <reified C : Any> tagged(type: String, serializer: KSerializer<C>): TaggedClass<C> = TaggedClass(type, C::class, serializer)
