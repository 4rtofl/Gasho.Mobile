// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import kotlin.test.Test
import kotlin.test.assertEquals

class TextTest {
    /** 英数字と記号の字の間だけに入れる。日本語の字の前後・空白の前後・絵文字（2 つの字）の中には入れない。 */
    @Test
    fun breakAnywhere_は英数字の間だけで改行できるようにする() {
        val z = "​"
        assertEquals("a${z}b${z}/${z}c d", breakAnywhere("ab/c d"))
        assertEquals("登録しました：/${z}a。", breakAnywhere("登録しました：/a。"))
        assertEquals("a${z}b🙏", breakAnywhere("ab🙏"))
    }
}
