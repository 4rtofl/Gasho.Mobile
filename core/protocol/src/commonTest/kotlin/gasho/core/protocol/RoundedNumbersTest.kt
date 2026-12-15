// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RoundedNumbersTest {
    @Serializable
    private data class Counts(
        @Serializable(with = RoundedIntSerializer::class) val count: Int,
        @Serializable(with = RoundedLongSerializer::class) val at: Long = 0,
    )

    private fun count(json: String) = GashoJson.decodeFromString<Counts>("""{"count":$json}""").count

    @Test
    fun 整数はそのまま読む() {
        assertEquals(3, count("3"))
        assertEquals(-7, count("-7"))
        assertEquals(1000, count("1e3"))
    }

    @Test
    fun 有限の小数は_Math_round_と同じく四捨五入する() {
        assertEquals(2, count("1.5"))
        assertEquals(3, count("2.5"))
        assertEquals(1, count("1.49"))
        assertEquals(-1, count("-1.5"))
        assertEquals(-2, count("-1.51"))
        assertEquals(0, count("-0.4"))
    }

    @Test
    fun 時刻のミリ秒は_Long_で読む() {
        val json = """{"count":0,"at":1764806400000.4}"""
        assertEquals(1764806400000L, GashoJson.decodeFromString<Counts>(json).at)
    }

    @Test
    fun 書くときは整数で書く() {
        assertEquals("""{"count":2,"at":5}""", GashoJson.encodeToString(Counts.serializer(), Counts(2, 5)))
    }

    @Test
    fun 数でないものと範囲を超える数は読まない() {
        assertFailsWith<SerializationException> { count("\"3\"") }
        assertFailsWith<SerializationException> { count("true") }
        assertFailsWith<SerializationException> { count("3000000000") }
        assertFailsWith<SerializationException> { count("1e300") }
    }
}
