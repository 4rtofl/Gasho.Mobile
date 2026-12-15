// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.panel

import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionRepo
import gasho.core.state.AppState

// セッションのパネル（ブランチのグラフ・ファイル）が使う計算。Web の `components/side-panel.tsx` の `panelRepo` と、
// `views/files.tsx` の `Missing`・`views/graph.tsx` の見つからないときの文の写し（Gasho.Web de26cba）。

/** パネルを出すセッションと、その working server。どちらかが無ければ null。 */
fun panelSession(state: AppState, machine: String, sessionId: String): Pair<MachineInfo, SessionInfo>? {
    val m = state.machines.find { it.id == machine } ?: return null
    val s = m.sessions.find { it.sessionId == sessionId } ?: return null
    return m to s
}

/** パネルのセッションが見つからないときの文。Gasho サーバーの最初の snapshot の前は、まだどのセッションも分からない。 */
fun panelMissingText(state: AppState, machine: String): String {
    if (!state.synced) return "読み込み中…"
    val name = state.machines.find { it.id == machine }?.name ?: "この working server"
    return "このセッションは見つかりません。終了したか、$name の gasho-daemon が接続していません。"
}

/** パネルが出すリポジトリ（`panelRepo`）。[repos] はタブに出すもの。フォルダーそのものがリポジトリなら、どちらも null。 */
data class PanelRepo(val repos: List<SessionRepo>?, val selected: SessionRepo?)

/** セッションのフォルダーがリポジトリを持つなら、[asked] のもの、無ければ [fit] に合う最初のもの。 */
fun panelRepo(s: SessionInfo, asked: String?, fit: (SessionRepo) -> Boolean = { true }): PanelRepo {
    val repos = s.repos?.filter(fit) ?: return PanelRepo(null, null)
    return PanelRepo(repos, repos.find { it.path == asked } ?: repos.firstOrNull())
}
