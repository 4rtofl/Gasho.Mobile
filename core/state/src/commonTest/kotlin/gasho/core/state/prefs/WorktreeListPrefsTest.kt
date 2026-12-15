// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class WorktreeListPrefsTest {
    @Test
    fun 書いた値を_Web_と同じキーと形で置き_作り直しても読める() {
        val settings = MapSettings()
        val prefs = WorktreeListPrefs(DevicePrefs(settings))
        prefs.setOrder(listOf("m\u001f/a", "m\u001f/b"))
        prefs.setRepoKeys(listOf("m\u001f/repo"))
        prefs.setNested(false)
        prefs.foldParent("m\u001f/a", true)
        prefs.rememberParents(mapOf("m\u001f/b" to "/a"))

        assertEquals("[\"m\\u001f/a\",\"m\\u001f/b\"]", settings.getStringOrNull("gasho.worktreeOrder"))
        assertEquals("{\"on\":false,\"folded\":[\"m\\u001f/a\"]}", settings.getStringOrNull("gasho.worktreeNesting"))

        val again = WorktreeListPrefs(DevicePrefs(settings)).saved.value
        assertEquals(prefs.saved.value, again)
        assertEquals(listOf("m\u001f/repo"), again.repoKeys)
        assertFalse(again.nesting.on)
    }

    @Test
    fun 最後に使った順に戻すと_キーを消す() {
        val settings = MapSettings()
        val prefs = WorktreeListPrefs(DevicePrefs(settings))
        prefs.setOrder(listOf("x"))
        prefs.setOrder(null)
        assertNull(settings.getStringOrNull("gasho.worktreeOrder"))
        assertNull(prefs.saved.value.order)
        prefs.setRepoKeys(emptyList())
        assertNull(settings.getStringOrNull("gasho.worktreeRepo"))
    }
}
