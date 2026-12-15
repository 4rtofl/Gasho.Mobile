// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.protocol.MachineInfo

// この端末から始めて、working server がまだ一覧に載せていないセッション（Web の `lib/sessions.ts`）。

/**
 * 始めたばかりのセッションが working server の一覧に無くても、そのページが「見つからない」と言わずに待つ時間（ミリ秒）。
 * 古い gasho-daemon は、セッションを載せた一覧を送る前に答える。その一覧は、次の一覧の読み直し（`claude agents` を
 * 読むので、忙しい Mac では 3 秒以上かかる）で届く。
 */
const val STARTING_MS: Long = 30_000

/** `session.launch`・`session.fork`・`session.resume` の答えのセッションを、working server が一覧に載せるまで覚える。 */
fun AppState.rememberStarting(machine: String, sessionId: String, now: Long): AppState =
    copy(starting = starting.filterValues { now - it < STARTING_MS } + (SessionKey(machine, sessionId) to now))

/** working server が一覧に載せたセッションは、始まっている（あとで一覧から消えたら、終わったということ）。 */
fun AppState.forgetStarting(machine: MachineInfo): AppState {
    if (starting.isEmpty()) return this
    val listed = machine.sessions.mapTo(HashSet()) { SessionKey(machine.id, it.sessionId) }
    return copy(starting = starting.filterKeys { it !in listed })
}

/** working server が一覧に載せていないセッションのページが、「始めています」と言うか。 */
fun AppState.isStarting(machine: String, sessionId: String, now: Long): Boolean {
    val at = starting[SessionKey(machine, sessionId)] ?: return false
    return now - at < STARTING_MS
}
