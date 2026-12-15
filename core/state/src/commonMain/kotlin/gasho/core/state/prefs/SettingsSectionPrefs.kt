// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import gasho.core.state.worktree.parseSaved
import gasho.core.state.worktree.stringValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

// Web の `apps/web/src/lib/settings-sections.ts` の写し（Gasho.Web de26cba）。設定の画面のどの欄を開いているか。はじめはすべて
// 畳む。端末に置く。

/** 開いている欄のキーを置くキー。中身は `["chat-text", …]`。 */
const val SETTINGS_OPEN_KEY = "gasho.settingsOpen"

/** 置いてある、開いている欄のキー。形の違うものは飛ばす。 */
fun readSettingsOpen(saved: String?): Set<String> {
    val array = saved?.let(::parseSaved) as? JsonArray ?: return emptySet()
    return array.mapNotNullTo(LinkedHashSet()) { it.stringValue() }
}

/** 開いている欄を [prefs] から読み、書く。 */
class SettingsSectionPrefs(private val prefs: DevicePrefs) {
    private val values = MutableStateFlow(readSettingsOpen(prefs[SETTINGS_OPEN_KEY]))

    val open: StateFlow<Set<String>> = values.asStateFlow()

    /** [key] の欄を開く（[open]）か畳む。すべて畳んだら、キーを消す。 */
    fun set(key: String, open: Boolean) {
        val now = values.value
        if ((key in now) == open) return
        val next = if (open) now + key else now - key
        prefs[SETTINGS_OPEN_KEY] = if (next.isEmpty()) null else JsonArray(next.map(::JsonPrimitive)).toString()
        values.value = next
    }
}
