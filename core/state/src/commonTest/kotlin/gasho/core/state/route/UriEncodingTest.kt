// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.route

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** 答えは、Node の `encodeURIComponent`・`decodeURIComponent`・`URLSearchParams` で出したもの。 */
class UriEncodingTest {
    @Test
    fun encodeURIComponent_と同じ文字を残す() {
        assertEquals("a-_.!~*'()%20%2F%3F%23%26%3D%2B%25", UriEncoding.encodeComponent("a-_.!~*'() /?#&=+%"))
        assertEquals("%E4%BB%8A%E6%97%A5", UriEncoding.encodeComponent("今日"))
        assertEquals("%F0%9F%99%8F", UriEncoding.encodeComponent("🙏"))
    }

    @Test
    fun decodeURIComponent_は崩れた符号を読まない() {
        assertEquals("今日 /?", UriEncoding.decodeComponent("%E4%BB%8A%E6%97%A5%20%2F%3F"))
        assertEquals("a+b", UriEncoding.decodeComponent("a+b"))
        for (bad in listOf("%", "%A", "%GG", "%E0%A4%A", "%E0%A4", "%C0%AF", "%ED%A0%80")) {
            assertFailsWith<Exception>(bad) { UriEncoding.decodeComponent(bad) }
        }
    }

    @Test
    fun URLSearchParams_と同じに書いて読む() {
        assertEquals("q=is%3Aopen+a%2Fb%3F&x=*-._%7E", UriEncoding.encodeForm(listOf("q" to "is:open a/b?", "x" to "*-._~")))
        assertEquals(listOf("a" to "1 2", "b" to "", "c" to "%zz", "d" to "x=y"), UriEncoding.decodeForm("?a=1+2&b&&c=%zz&d=x=y"))
        assertEquals(listOf("v" to "�"), UriEncoding.decodeForm("v=%E0%A4"))
    }
}
