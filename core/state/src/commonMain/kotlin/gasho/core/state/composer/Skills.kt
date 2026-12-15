// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.composer

import gasho.core.protocol.SessionCommand
import gasho.core.protocol.SkillInfo
import gasho.core.state.AppStore
import gasho.core.state.SessionKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

// Web の `lib/skills.ts` の写し（Gasho.Web de26cba）。セッションごとのスキルとカスタムコマンド（入力欄の `/` の候補）。候補を
// 開いたときに working server から読み（`session.skills`）、アプリが動いているあいだ持つ。1 分たってから開いたら読み直すので、
// そのあいだに足したスキルは次に開いたときに出る。

data class SkillsState(
    /** 最初に読むまで null。 */
    val list: List<SkillInfo>? = null,
    /** 最後に読めなかった理由（[list] は、その前のもの）。 */
    val error: String? = null,
    val loading: Boolean = false,
    val at: Long = 0,
)

private const val FRESH_MS = 60_000L
private val SKILLS_WAIT = 20.seconds

class SessionSkills(private val store: AppStore, private val scope: CoroutineScope, private val clock: () -> Long) {
    private val mutable = MutableStateFlow<Map<SessionKey, SkillsState>>(emptyMap())
    val skills: StateFlow<Map<SessionKey, SkillsState>> = mutable.asStateFlow()

    /** [key] のセッションのスキルとして、[at] に読んだ [list] を置く（画面のテストが、読んだあとの画面を描く）。 */
    fun put(key: SessionKey, list: List<SkillInfo>, at: Long) {
        mutable.update { it + (key to SkillsState(list = list, at = at)) }
    }

    /** セッションのスキルを読む。読んでいる途中か、1 分のうちに読んでいれば読まない。 */
    fun load(machine: String, sessionId: String) {
        val key = SessionKey(machine, sessionId)
        val cur = mutable.value[key]
        if (cur?.loading == true || (cur?.list != null && cur.error == null && clock() - cur.at < FRESH_MS)) return
        mutable.update { it + (key to SkillsState(list = cur?.list, loading = true, at = cur?.at ?: 0)) }
        scope.launch {
            val r = store.sendCommand(machine, SessionCommand.SessionSkills(sessionId), SKILLS_WAIT)
            val next = if (r.ok) {
                SkillsState(list = r.result.skills.orEmpty(), at = clock())
            } else {
                SkillsState(list = cur?.list, error = r.error ?: "読み込めませんでした。", at = clock())
            }
            mutable.update { it + (key to next) }
        }
    }
}
