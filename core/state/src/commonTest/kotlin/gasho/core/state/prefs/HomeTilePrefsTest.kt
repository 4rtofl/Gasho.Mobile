// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomeTilePrefsTest {
    @Test
    fun 並べた順を_Web_と同じキーと形で置き_作り直しても読める() {
        val settings = MapSettings()
        val prefs = HomeTilePrefs(DevicePrefs(settings))
        prefs.setOrder(listOf("tokens", "busy"))
        assertEquals("[\"tokens\",\"busy\"]", settings.getStringOrNull("gasho.homeTiles"))
        assertEquals(listOf("tokens", "busy"), HomeTilePrefs(DevicePrefs(settings)).saved.value)
    }

    @Test
    fun 元の並びに戻すと_キーを消す() {
        val settings = MapSettings()
        val prefs = HomeTilePrefs(DevicePrefs(settings))
        prefs.setOrder(listOf("tokens"))
        prefs.setOrder(null)
        assertNull(settings.getStringOrNull("gasho.homeTiles"))
        assertNull(prefs.saved.value)
    }

    @Test
    fun 壊れた値は_置いていないのと同じに読む() {
        val settings = MapSettings().apply { putString("gasho.homeTiles", "{") }
        assertNull(HomeTilePrefs(DevicePrefs(settings)).saved.value)
    }
}
