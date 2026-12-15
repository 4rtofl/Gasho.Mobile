// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import gasho.core.state.worktree.NESTING_KEY
import gasho.core.state.worktree.NestingPrefs
import gasho.core.state.worktree.REMEMBERED_PARENTS_KEY
import gasho.core.state.worktree.REMEMBERED_WORKTREES_KEY
import gasho.core.state.worktree.RememberedWorktree
import gasho.core.state.worktree.WORKTREE_ORDER_KEY
import gasho.core.state.worktree.WORKTREE_REPO_KEY
import gasho.core.state.worktree.foldParent as foldedParent
import gasho.core.state.worktree.forgetWorktree
import gasho.core.state.worktree.readNestingPrefs
import gasho.core.state.worktree.readRememberedParents
import gasho.core.state.worktree.readRememberedWorktrees
import gasho.core.state.worktree.readSavedOrder
import gasho.core.state.worktree.rememberParents as withParents
import gasho.core.state.worktree.rememberWorktrees
import gasho.core.state.worktree.savedChoices
import gasho.core.state.worktree.setNesting as nested
import gasho.core.state.worktree.writeChoices
import gasho.core.state.worktree.writeNestingPrefs
import gasho.core.state.worktree.writeRememberedParents
import gasho.core.state.worktree.writeRememberedWorktrees
import gasho.core.state.worktree.writeSavedOrder
import gasho.core.protocol.MachineInfo
import gasho.core.state.worktree.launchFolders
import gasho.core.state.worktree.rememberedOf
import gasho.core.state.worktree.worktreesByLastUse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ドロワーの worktree の一覧のために端末に置いた値（Web の localStorage の 5 つのキー）。
 * [order]: つまみで並べた順（null なら最後に使った順）。[repoKeys]: 絞り込むリポジトリ。[remembered]: セッションが無くなっても
 * 一覧に残す worktree。[parents]: worktree を始めたフォルダー（入れ子の親を決める）。[nesting]: 入れ子にするかと、畳んだ親。
 */
data class SavedWorktreeList(
    val order: List<String>? = null,
    val repoKeys: List<String> = emptyList(),
    val remembered: List<RememberedWorktree> = emptyList(),
    val parents: Map<String, String> = emptyMap(),
    val nesting: NestingPrefs = NestingPrefs(),
)

/**
 * [SavedWorktreeList] を [prefs] から読み、書く。書いた値は [saved] で流す。読み書きの形とキーは Web と同じ
 * （`gasho.core.state.worktree` の read・write の関数）。この 5 つのキーは、このクラスだけが書く。
 */
class WorktreeListPrefs(private val prefs: DevicePrefs) {
    private val values = MutableStateFlow(read())

    val saved: StateFlow<SavedWorktreeList> = values.asStateFlow()

    /** つまみで並べた順を置く。null なら消す（「最後に使った順に戻す」）。 */
    fun setOrder(ids: List<String>?) {
        prefs[WORKTREE_ORDER_KEY] = writeSavedOrder(ids)
        values.value = values.value.copy(order = ids)
    }

    /** 絞り込むリポジトリを置く。空なら消す（すべて出す）。 */
    fun setRepoKeys(keys: List<String>) {
        prefs[WORKTREE_REPO_KEY] = writeChoices(keys)
        values.value = values.value.copy(repoKeys = keys)
    }

    /** セッションのある worktree を覚える。覚えた一覧が変わらなければ書かない。 */
    fun remember(worktrees: List<RememberedWorktree>) {
        val now = values.value.remembered
        val next = rememberWorktrees(now, worktrees)
        if (next == now) return
        prefs[REMEMBERED_WORKTREES_KEY] = writeRememberedWorktrees(next)
        values.value = values.value.copy(remembered = next)
    }

    /**
     * working server の一覧 [machines] が変わったときに呼ぶ（Web の `App.tsx` の 2 つの `useEffect`）。セッションのある worktree を覚え、
     * 一覧の worktree を始めたフォルダーを覚える。
     */
    fun rememberFrom(machines: List<MachineInfo>) {
        remember(worktreesByLastUse(machines).filter { it.sessions.isNotEmpty() }.map(::rememberedOf))
        rememberParents(launchFolders(worktreesByLastUse(machines, values.value.remembered)))
    }

    /** 削除した worktree を忘れる。 */
    fun forget(machine: String, path: String) {
        val now = values.value.remembered
        val next = forgetWorktree(now, machine, path)
        if (next == now) return
        prefs[REMEMBERED_WORKTREES_KEY] = writeRememberedWorktrees(next)
        values.value = values.value.copy(remembered = next)
    }

    /** worktree を始めたフォルダーを覚える（`launchFolders` の値）。変わらなければ書かない。 */
    fun rememberParents(folders: Map<String, String>) {
        val now = values.value.parents
        val next = withParents(now, folders)
        if (next == now) return
        prefs[REMEMBERED_PARENTS_KEY] = writeRememberedParents(next)
        values.value = values.value.copy(parents = next)
    }

    /** 入れ子にするかを置く。 */
    fun setNested(on: Boolean) = changeNesting(nested(values.value.nesting, on))

    /** 入れ子の親 [key] の下を畳むか開く。 */
    fun foldParent(key: String, folded: Boolean) = changeNesting(foldedParent(values.value.nesting, key, folded))

    private fun changeNesting(next: NestingPrefs) {
        if (next == values.value.nesting) return
        prefs[NESTING_KEY] = writeNestingPrefs(next)
        values.value = values.value.copy(nesting = next)
    }

    private fun read() = SavedWorktreeList(
        order = readSavedOrder(prefs[WORKTREE_ORDER_KEY]),
        repoKeys = savedChoices(prefs[WORKTREE_REPO_KEY]),
        remembered = readRememberedWorktrees(prefs[REMEMBERED_WORKTREES_KEY]),
        parents = readRememberedParents(prefs[REMEMBERED_PARENTS_KEY]),
        nesting = readNestingPrefs(prefs[NESTING_KEY]),
    )
}
