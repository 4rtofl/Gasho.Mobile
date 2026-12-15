// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.prefs

import gasho.core.state.worktree.parseSaved
import gasho.core.state.worktree.stringList
import gasho.core.state.worktree.stringValue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Web の `apps/web/src/lib/outside-dismissed.ts` の写し（Gasho.Web de26cba）。worktree のタブの上の「Gasho の外で…」の帯を
// 閉じたときに開いていた、Gasho の外の会話（worktree ごと）。それだけが開いているあいだ、帯は閉じたまま。

/** 閉じた帯を置くキー。中身は `[{"worktree": …, "sessions": [...]}]`。 */
const val OUTSIDE_DISMISSED_KEY = "gasho.outsideSessions.dismissed"

/** 覚える worktree の数の上限（いちばん前に閉じたものから落とす）。 */
const val OUTSIDE_DISMISSED_MAX = 100

/** 1 つの worktree（`worktreeId`）の帯を閉じたときに開いていた会話。 */
data class DismissedOutside(val worktree: String, val sessions: List<String>)

/** 置いてある記録。形の違うものは飛ばす。 */
fun readDismissedOutside(saved: String?): List<DismissedOutside> {
    val array = saved?.let(::parseSaved) as? JsonArray ?: return emptyList()
    return array.mapNotNull { x ->
        val o = x as? JsonObject ?: return@mapNotNull null
        val worktree = o["worktree"]?.stringValue() ?: return@mapNotNull null
        val sessions = o["sessions"].stringList() ?: return@mapNotNull null
        DismissedOutside(worktree, sessions)
    }
}

fun writeDismissedOutside(list: List<DismissedOutside>): String = JsonArray(
    list.map { d -> JsonObject(mapOf("worktree" to JsonPrimitive(d.worktree), "sessions" to JsonArray(d.sessions.map(::JsonPrimitive)))) },
).toString()

/** 閉じた帯を [prefs] から読み、書く。 */
class OutsideDismissedPrefs(private val prefs: DevicePrefs) {
    private val values = MutableStateFlow(readDismissedOutside(prefs[OUTSIDE_DISMISSED_KEY]))

    val list: StateFlow<List<DismissedOutside>> = values.asStateFlow()

    /** [worktree] の帯を、今開いている会話 [sessions] の分だけ閉じる。 */
    fun dismiss(worktree: String, sessions: List<String>) {
        val next = (listOf(DismissedOutside(worktree, sessions)) + values.value.filter { it.worktree != worktree }).take(OUTSIDE_DISMISSED_MAX)
        prefs[OUTSIDE_DISMISSED_KEY] = writeDismissedOutside(next)
        values.value = next
    }
}

/** [worktree] の帯を最後に閉じたときに開いていた会話。閉じていなければ空。 */
fun List<DismissedOutside>.dismissedOf(worktree: String): List<String> = firstOrNull { it.worktree == worktree }?.sessions.orEmpty()
