// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import gasho.core.state.worktree.writeSavedOrder
import kotlinx.coroutines.flow.StateFlow

/**
 * worktree のタブの並びを置くキーの前の部分（Web の `components/session-tabs.tsx` の `TAB_ORDER_KEY`）。後ろに worktree の id を付ける。
 * 中身はセッションの id の JSON の配列。
 */
const val TAB_ORDER_KEY = "gasho.sessionTabs:"

/**
 * worktree のタブの並びを [prefs] から読み、書く（Web の `useSavedOrder(TAB_ORDER_KEY + worktree.id)`）。読み書きの形は、ドロワーの
 * worktree の並びと同じ。並べたタブは `arrangeTabs` で始めた順と合わせて出す。
 */
class SessionTabPrefs(private val prefs: DevicePrefs) {
    /** [worktree] のタブの並びの文字（`readSavedOrder` で読む）。置いていなければ null（始めた順）。 */
    fun watch(worktree: String): StateFlow<String?> = prefs.watch(TAB_ORDER_KEY + worktree)

    /** [worktree] のタブの並びを置く。null なら消す（始めた順に戻す）。 */
    fun setOrder(worktree: String, ids: List<String>?) {
        prefs[TAB_ORDER_KEY + worktree] = writeSavedOrder(ids)
    }
}
