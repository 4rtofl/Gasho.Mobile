// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

// Web の `lib/session-header.ts` の写し（Gasho.Web de26cba）。

private const val SESSION_HEADER_KEY = "gasho.sessionHeader"

/**
 * セッションの画面のヘッダーを出すか。窓が広くて高い（`roomy`: 幅 768dp 以上、高さ 500dp 以上）ときは、選んだものを端末に
 * 置き、選んでいなければ出す。スマホと低い窓（横にしたスマホ）では置かず、セッションの画面を開くたびに閉じる（会話に場所を
 * 空ける）。
 */
class SessionHeaderPrefs(private val prefs: DevicePrefs) {
    /** 広い窓で選んだもの（[shown] を画面で見直すため）。 */
    val saved: StateFlow<String?> = prefs.watch(SESSION_HEADER_KEY)

    /** スマホと低い窓で出しているか。 */
    val smallShown = MutableStateFlow(false)

    fun shown(roomy: Boolean, saved: String? = prefs[SESSION_HEADER_KEY], small: Boolean = smallShown.value): Boolean =
        if (roomy) saved != "hidden" else small

    fun toggle(roomy: Boolean) {
        if (!roomy) {
            smallShown.value = !smallShown.value
            return
        }
        prefs[SESSION_HEADER_KEY] = if (shown(roomy = true)) "hidden" else "shown"
    }

    /** セッションの画面を開いた: スマホと低い窓では、ヘッダーを閉じて始める。 */
    fun closeSmall() {
        smallShown.value = false
    }
}
