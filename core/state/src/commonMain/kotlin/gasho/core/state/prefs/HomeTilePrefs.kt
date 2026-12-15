// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import gasho.core.state.worktree.readSavedOrder
import gasho.core.state.worktree.writeSavedOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** ホームのタイルをドラッグで並べた並びを保存するキー（Web の `views/home.tsx` の `TILE_ORDER_KEY`）。中身はタイルの id の JSON の配列。 */
const val TILE_ORDER_KEY = "gasho.homeTiles"

/**
 * ホームのタイルの並びを [prefs] から読み、書く（Web の `useSavedOrder(TILE_ORDER_KEY)`）。読み書きの形は、ドロワーの worktree の並びと同じ。
 * 並べたタイルは `arrangeTiles` で既定の並びと合わせて出す。
 */
class HomeTilePrefs(private val prefs: DevicePrefs) {
    private val values = MutableStateFlow(readSavedOrder(prefs[TILE_ORDER_KEY]))

    /** 並べた順。null なら既定の順。 */
    val saved: StateFlow<List<String>?> = values.asStateFlow()

    /** 並べた順を置く。null なら消す（「並びを元に戻す」と、既定の順に並べ直したとき）。 */
    fun setOrder(ids: List<String>?) {
        prefs[TILE_ORDER_KEY] = writeSavedOrder(ids)
        values.value = ids
    }
}
