// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import gasho.core.state.format.jsRound
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Web の `apps/web/src/lib/chat-text.ts` の写し（Gasho.Web de26cba）。セッションの画面の会話の文字の大きさ（設定の画面で選ぶ）。
// 本文の文字の大きさ（dp）で、会話のほかの文字（時刻・ツールの呼び出し・コード）も同じ割合で大きくする。端末ごとに置く。

/** 会話の文字の大きさを置くキー。 */
const val CHAT_TEXT_KEY = "gasho.chatTextSize"

/** 会話の本文の文字（Tailwind の text-sm）の大きさ。 */
const val CHAT_TEXT_DEFAULT = 14
const val CHAT_TEXT_MIN = 12
const val CHAT_TEXT_MAX = 20

/** 一番小さいものから一番大きいものまでの、整数の大きさ。 */
fun clampChatTextSize(size: Double): Int = jsRound(size).coerceIn(CHAT_TEXT_MIN.toDouble(), CHAT_TEXT_MAX.toDouble()).toInt()

/** 置いてある大きさ。無いか、ほかのものが置いてあれば既定の大きさ。 */
fun parseChatTextSize(saved: String?): Int {
    val size = saved?.trim()?.takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    return if (size != null && size.isFinite()) clampChatTextSize(size) else CHAT_TEXT_DEFAULT
}

/** 会話の文字の大きさを [prefs] から読み、書く。 */
class ChatTextPrefs(private val prefs: DevicePrefs) {
    private val values = MutableStateFlow(parseChatTextSize(prefs[CHAT_TEXT_KEY]))

    /** 選んだ大きさ。 */
    val size: StateFlow<Int> = values.asStateFlow()

    /** 大きさを選ぶ。既定の大きさは置かない（既定が変わったら、それに従う）。 */
    fun set(size: Int) {
        val clamped = clampChatTextSize(size.toDouble())
        prefs[CHAT_TEXT_KEY] = if (clamped == CHAT_TEXT_DEFAULT) null else clamped.toString()
        values.value = clamped
    }
}
