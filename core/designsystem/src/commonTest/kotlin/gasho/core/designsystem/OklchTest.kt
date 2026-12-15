// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.test.Test
import kotlin.test.assertEquals

/** 答えは、Tailwind CSS 4 の色（同じ oklch の値）の 16 進。 */
class OklchTest {
    private fun hex(color: Color): String = (color.toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')

    @Test
    fun index_css_の灰色が_Tailwind_の_neutral_と同じ色になる() {
        assertEquals("0a0a0a", hex(DarkColors.background))
        assertEquals("fafafa", hex(DarkColors.foreground))
        assertEquals("171717", hex(DarkColors.card))
        assertEquals("262626", hex(DarkColors.muted))
        assertEquals("a1a1a1", hex(DarkColors.mutedForeground))
        assertEquals("e5e5e5", hex(DarkColors.primary))
        assertEquals("737373", hex(DarkColors.ring))
    }

    @Test
    fun 色のある値も_Tailwind_と同じ色になる() {
        assertEquals("ff6467", hex(DarkColors.destructive))
        assertEquals("1447e6", hex(DarkColors.sidebarPrimary))
    }

    @Test
    fun 透明度を持つ() {
        assertEquals(0.10f, DarkColors.border.alpha, 0.002f)
        assertEquals("ffffff", hex(DarkColors.border))
    }
}
