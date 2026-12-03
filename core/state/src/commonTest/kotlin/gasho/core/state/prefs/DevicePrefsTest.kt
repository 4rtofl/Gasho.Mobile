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
}
