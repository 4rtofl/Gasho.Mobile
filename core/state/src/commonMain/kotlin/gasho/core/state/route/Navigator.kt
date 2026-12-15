// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.route

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 開いている画面の履歴（Web のブラウザーの履歴と `lib/route.ts` の `go`・`backTo`）。最後が今の画面。
 * アプリの状態と同じく、プロセスに 1 つ持つ（`AppGraph`）。
 */
class Navigator(start: Route = Route.Home) {
    private val entries = MutableStateFlow(listOf(start))

    /** 履歴。最後が今の画面。 */
    val history: StateFlow<List<Route>> = entries.asStateFlow()

    /** 今の画面。 */
    val current: Route get() = entries.value.last()

    /** 戻れる画面があるか。無ければ、戻る操作はアプリを閉じる。 */
    val canGoBack: Boolean get() = entries.value.size > 1

    /**
     * [route] を開く。[replace] なら今の画面と入れ替え、履歴を増やさない（タブを切り替える、パネルを閉じるとき）。
     * 今と同じ画面を開くときは、何もしない（ブラウザーは、同じ `#` の URL を履歴に積まない）。
     * 入れ替えた画面が 1 つ前と同じになるときは、重ねずに 1 つ前に戻る（Web は同じ画面が 2 つ並び、戻る操作が 1 回
     * 何も変えない。アプリでは、一番前の画面で戻るとアプリを閉じるので、並べない）。
     */
    fun go(route: Route, replace: Boolean = false) {
        val now = entries.value
        if (now.last() == route) return
        val kept = if (replace) now.dropLast(1) else now
        entries.value = if (kept.lastOrNull() == route) kept else kept + route
    }

    /** 1 つ前の画面に戻る。戻れたら true。 */
    fun back(): Boolean {
        val now = entries.value
        if (now.size <= 1) return false
        entries.value = now.dropLast(1)
        return true
    }

    /**
     * [route] に戻る（Web の `backTo`）。1 つ前の画面が [route] なら戻り、でなければ今の画面を [route] に入れ替える
     * （パネルを閉じてセッションに戻るとき、パネルを直接開いていても履歴を増やさない）。
     */
    fun backTo(route: Route) {
        val now = entries.value
        if (now.size > 1 && now[now.size - 2] == route) back() else go(route, replace = true)
    }
}
