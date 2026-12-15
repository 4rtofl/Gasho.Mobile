// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 端末の設定（Web が `localStorage` に置くもの）。Web と同じキーに、Web と同じ文字（JSON など）を置く。
 * 置き場所は端末ごとの [Settings]（Android の SharedPreferences、iOS の NSUserDefaults、デスクトップの Preferences）。
 * キーごとに今の値を [StateFlow] で流し、変えたら画面に出し直す。画面の thread から使う。
 */
class DevicePrefs(private val settings: Settings) {
    private val values = mutableMapOf<String, MutableStateFlow<String?>>()

    /** [key] の今の値と、変わったときの値。置いていなければ null。 */
    fun watch(key: String): StateFlow<String?> = flow(key).asStateFlow()

    /** [key] の今の値。置いていなければ null。 */
    operator fun get(key: String): String? = flow(key).value

    /** [key] に [value] を置く。null なら消す（Web の `removeItem`）。 */
    operator fun set(key: String, value: String?) {
        if (value == null) settings.remove(key) else settings.putString(key, value)
        flow(key).value = value
    }

    private fun flow(key: String): MutableStateFlow<String?> = values.getOrPut(key) { MutableStateFlow(settings.getStringOrNull(key)) }
}
