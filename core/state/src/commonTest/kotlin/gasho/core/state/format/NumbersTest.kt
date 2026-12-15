// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.format

import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * Web の `home.tsx` の `compact` と、`stat-card.tsx` の `numberFormat` の書き方。値は、node（v25.9.0、ICU 78.3）の
 * `Intl.NumberFormat("ja-JP", …)` で確かめたもの。
 */
class NumbersTest {
    @Test
    fun トークン数は_1_万未満は区切った整数_1_万からは万_億_兆_京で小数_1_桁まで() {
        val cases = listOf(
            0.0 to "0",
            1847.0 to "1,847",
            9999.0 to "9,999",
            9999.4 to "9,999",
            9999.5 to "10,000",
            10_000.0 to "1万",
            10_050.0 to "1万",
            12_345.0 to "1.2万",
            12_500.0 to "1.3万",
            75_808.0 to "7.6万",
            99_949.0 to "10万",
            99_995.0 to "10万",
            123_456.0 to "12.3万",
            1_234_567.0 to "123.5万",
            9_999_950.0 to "1000万",
            12_345_678.0 to "1234.6万",
            47_017_000.0 to "4701.7万",
            99_995_000.0 to "9999.5万",
            99_999_999.0 to "1億",
            1e8 to "1億",
            123_456_789.0 to "1.2億",
            999_950_000_000.0 to "9999.5億",
            1e12 to "1兆",
            1.5e12 to "1.5兆",
            9_999_500_000_000_000.0 to "9999.5兆",
            1e16 to "1京",
            1e19 to "1000京",
            1e20 to "10,000京",
            1e24 to "100,000,000京",
            2.0.pow(63) to "922.3京",
        )
        for ((n, text) in cases) assertEquals(text, compactNumber(n), n.toString())
    }

    @Test
    fun トークン数の負の数と_0_5_と数でないもの() {
        assertEquals("-75,808", compactNumber(-75_808.0))
        assertEquals("-100,000,000", compactNumber(-1e8))
        assertEquals("-0", compactNumber(-0.0))
        assertEquals("-0", compactNumber(-0.4))
        assertEquals("1", compactNumber(0.5))
        assertEquals("3", compactNumber(2.5))
        assertEquals("-3", compactNumber(-2.5))
        assertEquals("NaN", compactNumber(Double.NaN))
        assertEquals("∞", compactNumber(Double.POSITIVE_INFINITY))
        assertEquals("-∞", compactNumber(Double.NEGATIVE_INFINITY))
    }

    @Test
    fun トークン数は_Long_でも書ける() {
        assertEquals("9,999", compactNumber(9_999L))
        assertEquals("7.6万", compactNumber(75_808L))
        assertEquals("1億", compactNumber(99_999_999L))
        assertEquals("922.3京", compactNumber(Long.MAX_VALUE))
    }

    @Test
    fun 数は小数_1_桁までで_最短の_10_進の桁を_0_から遠い方へ丸める() {
        val cases = listOf(
            0.0 to "0",
            -0.0 to "-0",
            -0.04 to "-0",
            -0.05 to "-0.1",
            0.05 to "0.1",
            0.15 to "0.2",
            0.25 to "0.3",
            1.05 to "1.1",
            1.15 to "1.2",
            1.25 to "1.3",
            1.005 to "1",
            1.45 to "1.5",
            2.675 to "2.7",
            4.35 to "4.4",
            8.345 to "8.3",
            1.0000000000000002 to "1",
            0.1 to "0.1",
            1e-7 to "0",
            1234.56 to "1,234.6",
            1234.95 to "1,235",
            999_999.95 to "1,000,000",
            12_345_678.9 to "12,345,678.9",
            -1234.56 to "-1,234.6",
            2.0.pow(53) to "9,007,199,254,740,992",
            1e21 to "1,000,000,000,000,000,000,000",
            1.5e22 to "15,000,000,000,000,000,000,000",
            123456789012345680000.0 to "123,456,789,012,345,680,000",
        )
        for ((n, text) in cases) assertEquals(text, decimalNumber(n), n.toString())
        assertEquals("NaN", decimalNumber(Double.NaN))
        assertEquals("∞", decimalNumber(Double.POSITIVE_INFINITY))
        assertEquals("-∞", decimalNumber(Double.NEGATIVE_INFINITY))
    }

    @Test
    fun 小数の桁数を変えても_Intl_NumberFormat_と同じ() {
        assertEquals("1.01", decimalNumber(1.005, 2))
        assertEquals("1", decimalNumber(1.15, 0))
        assertEquals("3", decimalNumber(2.5, 0))
        assertEquals("123", decimalNumber(123.456, 0))
        assertEquals("0.1", decimalNumber(0.1, 20))
        assertEquals("0.33333", decimalNumber(1.0 / 3, 5))
        assertEquals("1,234.568", decimalNumber(1234.5678, 3))
        assertEquals("0.0000001", decimalNumber(1e-7, 10))
        assertEquals("0.00000123", decimalNumber(0.000001234, 8))
        assertEquals("0", decimalNumber(Double.MIN_VALUE, 3))
        assertEquals("-0", decimalNumber(-1e-7, 3))
        assertEquals("179,769,313,486,231,570" + ",000".repeat(97), decimalNumber(Double.MAX_VALUE, 0))
        // Intl.NumberFormat は RangeError。
        assertFailsWith<IllegalArgumentException> { decimalNumber(1.0, 101) }
    }

    @Test
    fun 割合は小数1桁までで_0点1パーセントに満たなければ未満と書く() {
        assertEquals("33.3%", shareText(1.0, 3.0))
        assertEquals("50%", shareText(1.0, 2.0))
        assertEquals("100%", shareText(5.0, 5.0))
        assertEquals("0%", shareText(0.0, 5.0))
        assertEquals("0%", shareText(3.0, 0.0))
        assertEquals("0.1% 未満", shareText(1.0, 2000.0))
        // ちょうど 0.1% は、0.1% と書く。
        assertEquals("0.1%", shareText(1.0, 1000.0))
        assertEquals("66.7%", shareText(2.0, 3.0))
    }
}
