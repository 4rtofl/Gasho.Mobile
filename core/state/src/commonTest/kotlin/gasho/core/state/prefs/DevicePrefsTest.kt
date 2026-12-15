// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DevicePrefsTest {
    @Test
    fun 置いた値を読み_流し_消せる() {
        val settings = MapSettings("gasho.worktrees" to "[\"a\"]")
        val prefs = DevicePrefs(settings)
        val order = prefs.watch("gasho.worktrees")
        assertEquals("[\"a\"]", order.value)

        prefs["gasho.worktrees"] = "[\"b\",\"a\"]"
        assertEquals("[\"b\",\"a\"]", order.value)
        assertEquals("[\"b\",\"a\"]", settings.getStringOrNull("gasho.worktrees"))

        prefs["gasho.worktrees"] = null
        assertNull(order.value)
        assertNull(settings.getStringOrNull("gasho.worktrees"))
    }

    @Test
    fun 作り直しても置いた値を読める() {
        val settings = MapSettings()
        DevicePrefs(settings)["gasho.worktreeNesting"] = "true"
        assertEquals("true", DevicePrefs(settings)["gasho.worktreeNesting"])
    }

    /** Web の `test/chat-text.test.ts` の写し。 */
    @Test
    fun 会話の文字の大きさは範囲の中の整数で_ほかのものは既定の大きさ() {
        assertEquals(16, parseChatTextSize("16"))
        assertEquals(16, parseChatTextSize("15.6"))
        assertEquals(CHAT_TEXT_MAX, parseChatTextSize("99"))
        assertEquals(CHAT_TEXT_MIN, parseChatTextSize("3"))
        for (saved in listOf(null, "", " ", "large", "Infinity", "NaN")) assertEquals(CHAT_TEXT_DEFAULT, parseChatTextSize(saved), saved)
        val settings = MapSettings()
        val prefs = ChatTextPrefs(DevicePrefs(settings))
        prefs.set(18)
        assertEquals("18", settings.getStringOrNull(CHAT_TEXT_KEY))
        assertEquals(18, prefs.size.value)
        // 既定の大きさは置かない。
        prefs.set(CHAT_TEXT_DEFAULT)
        assertNull(settings.getStringOrNull(CHAT_TEXT_KEY))
    }

    @Test
    fun 閉じた帯は_worktree_ごとに新しいものを先に覚え_形の違うものは読まない() {
        val settings = MapSettings(OUTSIDE_DISMISSED_KEY to """[{"worktree":"m\u001f/a","sessions":["o1"]},{"worktree":3},{"worktree":"m\u001f/b","sessions":[1]}]""")
        val prefs = OutsideDismissedPrefs(DevicePrefs(settings))
        assertEquals(listOf("o1"), prefs.list.value.dismissedOf("m\u001f/a"))
        prefs.dismiss("m\u001f/b", listOf("x"))
        prefs.dismiss("m\u001f/a", listOf("o1", "o2"))
        assertEquals(listOf("m\u001f/a", "m\u001f/b"), prefs.list.value.map { it.worktree })
        assertEquals(listOf("o1", "o2"), OutsideDismissedPrefs(DevicePrefs(settings)).list.value.dismissedOf("m\u001f/a"))
        assertEquals(emptyList(), prefs.list.value.dismissedOf("m\u001f/c"))
        repeat(OUTSIDE_DISMISSED_MAX) { prefs.dismiss("w$it", emptyList()) }
        assertEquals(OUTSIDE_DISMISSED_MAX, prefs.list.value.size)
        assertEquals(emptyList(), prefs.list.value.dismissedOf("m\u001f/a"))
    }
}
