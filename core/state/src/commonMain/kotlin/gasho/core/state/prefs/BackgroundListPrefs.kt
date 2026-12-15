// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import kotlinx.coroutines.flow.StateFlow

// Web の `components/background-tasks.tsx` の `useBackgroundListOpen` の写し（Gasho.Web de26cba）。入力欄の上の
// 「バックグラウンドで実行中」の一覧を出すか。どのセッションでも同じで、端末に置く。

/** 一覧を隠したときだけ `hidden` を置くキー。 */
const val BACKGROUND_LIST_KEY = "gasho.backgroundList"

class BackgroundListPrefs(private val prefs: DevicePrefs) {
    /** 一覧を出すか。 */
    fun isOpen(): Boolean = prefs[BACKGROUND_LIST_KEY] != "hidden"

    /** 置いてある値（[isOpen] を画面で見るため）。 */
    val saved: StateFlow<String?> = prefs.watch(BACKGROUND_LIST_KEY)

    /** 出しているなら隠し、隠しているなら出す。 */
    fun toggle() {
        prefs[BACKGROUND_LIST_KEY] = if (isOpen()) "hidden" else null
    }
}
