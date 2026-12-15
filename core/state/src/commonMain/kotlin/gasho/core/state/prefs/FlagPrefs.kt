// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import kotlinx.coroutines.flow.StateFlow

// Web の `lib/flag.ts` の `useFlag` の写し（Gasho.Web de26cba）。端末で選んだ、はい・いいえの小さい選択。選んだら `1` か
// `0` を置き、置いていなければ [fallback]。

/** [key] に置く、はい・いいえの選択。 */
class FlagPref(private val prefs: DevicePrefs, private val key: String, private val fallback: Boolean) {
    /** 置いてある値（画面で [isOn] を見直すため）。 */
    val saved: StateFlow<String?> = prefs.watch(key)

    /** [saved] の値が表す選択。置いていなければ [default]（画面の幅で変わる既定のとき）。 */
    fun isOn(saved: String? = prefs[key], default: Boolean = fallback): Boolean = when (saved) {
        "1" -> true
        "0" -> false
        else -> default
    }

    fun set(on: Boolean) {
        prefs[key] = if (on) "1" else "0"
    }
}

/** セッションのパネルで選んだもの（Web の `views/files.tsx`・`views/graph.tsx` の `useFlag`）。 */
class PanelPrefs(prefs: DevicePrefs) {
    /** ファイルの長い行を折り返すか。選ばなければ、スマホでは折り返し、幅の広い形では横にスクロールする（Web の `!isDesktop()`。`isOn` に渡す）。 */
    val wrap = FlagPref(prefs, "gasho.files.wrap", fallback = true)

    /** Markdown と SVG を、表示したものでなく文字で出すか。 */
    val source = FlagPref(prefs, "gasho.files.source", fallback = false)

    /** ブランチのグラフの、ブランチの一覧を開くか。 */
    val branchList = FlagPref(prefs, "gasho.branchList", fallback = true)
}
