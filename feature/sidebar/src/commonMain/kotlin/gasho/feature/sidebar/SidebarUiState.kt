// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.sidebar

import gasho.core.protocol.SessionStatus
import gasho.core.state.AppState
import gasho.core.state.prefs.SavedWorktreeList
import gasho.core.state.route.Route
import gasho.core.state.worktree.PLUGIN_API
import gasho.core.state.worktree.StatusDotLook
import gasho.core.state.worktree.WorktreeSessions
import gasho.core.state.worktree.arrangeSessions
import gasho.core.state.worktree.hubUpdateToTell
import gasho.core.state.worktree.launchFolders
import gasho.core.state.worktree.narrowWorktrees
import gasho.core.state.worktree.nestWorktrees
import gasho.core.state.worktree.notInCatalog
import gasho.core.state.worktree.notificationShown
import gasho.core.state.worktree.rememberSessions
import gasho.core.state.worktree.removeWorktreeProblem
import gasho.core.state.worktree.reorderShown
import gasho.core.state.worktree.repoChoices
import gasho.core.state.worktree.sessionToOpen
import gasho.core.state.worktree.shownWhileFolded
import gasho.core.state.worktree.statusDotLook
import gasho.core.state.worktree.unreadSessions
import gasho.core.state.worktree.updateCount
import gasho.core.state.worktree.updateToTell
import gasho.core.state.worktree.worktreeDot
import gasho.core.state.worktree.worktreeId
import gasho.core.state.worktree.worktreeKey
import gasho.core.state.worktree.worktreeOrigin
import gasho.core.state.worktree.worktreeParents
import gasho.core.state.worktree.worktreeTitle
import gasho.core.state.worktree.worktreesByLastUse

/** ドロワーに出す値（Web の `App.tsx` の `sections`）。 */
data class SidebarUiState(
    /** 上の固定の部分の項目（ホーム・端末・プラグイン・設定）。 */
    val pages: List<PageItem>,
    /** 開いている項目の id（[SidebarPage.id] か、worktree の行の [WorktreeRow.id]）。無ければ null。 */
    val activeId: String?,
    val worktrees: WorktreeSection,
)

/** 固定の部分の項目。絵は画面が決める。 */
enum class SidebarPage(val id: String, val label: String, val route: Route) {
    Home("home", "ホーム", Route.Home),
    Devices("devices", "端末", Route.Devices()),
    Plugins("plugins", "プラグイン", Route.Plugins),
    Settings("settings", "設定", Route.Settings()),
}

/** 固定の部分の 1 項目。[badge] は右の札（未読の数・「更新」など）。 */
data class PageItem(val page: SidebarPage, val badge: String? = null)

/** worktree の section。 */
data class WorktreeSection(
    /** 見出し（絞り込んでいれば「worktree · 名前、名前」）。 */
    val title: String,
    /** つまみで並べた順を保存しているか（「最後に使った順に戻す」を出す）。 */
    val canRestoreOrder: Boolean,
    val filter: RepoFilterUiState,
    /** 一番上の段の行（入れ子の子は、行の [WorktreeRow.nest] に入る）。この順で並べる。 */
    val rows: List<WorktreeRow>,
)

/** 絞り込みのメニュー（Web の `components/repo-filter.tsx`）。 */
data class RepoFilterUiState(
    /** リポジトリの選択肢（名前の順）。 */
    val choices: List<RepoChoiceItem>,
    /** worktree を入れ子にするか。 */
    val nested: Boolean,
) {
    /** 絞り込んでいるか（ボタンの絵を白くする）。 */
    val narrowing: Boolean get() = choices.any { it.picked }

    /** ボタンの読み上げの名前。 */
    val label: String
        get() = choices.filter { it.picked }.takeIf { it.isNotEmpty() }
            ?.let { picked -> "リポジトリで絞り込む（${picked.joinToString("、") { it.name }}）" }
            ?: "リポジトリで絞り込む"

    /** [key] のリポジトリを入れた・外したときに、絞り込むリポジトリ（選択肢の順）。 */
    fun toggled(key: String, on: Boolean): List<String> = choices.filter { if (it.key == key) on else it.picked }.map { it.key }
}

/** 絞り込みの選択肢。[machine] は、working server が 2 台以上のときだけ添える名前。 */
data class RepoChoiceItem(val key: String, val name: String, val machine: String?, val picked: Boolean)

/** worktree の 1 行（Web の `worktreeRow`・`treeRow`）。 */
data class WorktreeRow(
    val id: String,
    /** 付けた名前か、ブランチ。 */
    val title: String,
    /** 2 行目（リポジトリと、working server が 2 台以上ならその名前）。 */
    val description: String?,
    val dot: StatusDotLook,
    /** 「オフライン」か「確認」。 */
    val badge: String?,
    /** 押したときに開く画面（最後に開いたセッション、無ければ最後に使ったセッション、無ければ worktree の画面）。 */
    val open: Route,
    val menu: WorktreeMenuUiState,
    /** この行から始めた worktree（入れ子）。無ければ null。 */
    val nest: Nest? = null,
)

/** 入れ子の子と、畳んでいるか。畳んでいても、開いている worktree への道は [rows] に残る。 */
data class Nest(val rows: List<WorktreeRow>, val folded: Boolean)

/** 行の長押しのメニュー（Web の `components/worktree-menu.tsx` の `WorktreeContextMenu`）。 */
data class WorktreeMenuUiState(
    /** 上の見出し（[WorktreeRow.title] と同じ）。 */
    val title: String,
    /** 名前を付けていれば、その元（「ブランチ x」）を等幅で添える。 */
    val origin: String?,
    /** 削除できない理由。あれば「削除…」を押せなくし、下に理由を書く。 */
    val removeProblem: String?,
)

/**
 * [state] と端末に置いた値 [saved] から、ドロワーに出す値を作る（Web の `App.tsx` の順）。
 * [route]: 今の画面（開いている項目を決める）。[held]: ドロワーを開いたときの worktree の並び（開いているあいだは並びを変えない。
 * 4rtofl/Gasho.Legacy#109）。[lastOpened]: worktree ごとに最後に開いたセッション（`rememberOpened`）。
 */
fun sidebarUiState(
    state: AppState,
    saved: SavedWorktreeList,
    route: Route,
    held: List<String>? = null,
    lastOpened: Map<String, String> = emptyMap(),
): SidebarUiState {
    val machines = state.machines
    val unread = state.notifications.count { !it.read && notificationShown(it, machines) }
    val pluginApi = state.server?.pluginApi ?: PLUGIN_API
    val pluginBadge = updateCount(state.plugins, state.catalog, pluginApi) + notInCatalog(state.plugins, state.catalog).size
    val pages = listOf(
        PageItem(SidebarPage.Home, unread.takeIf { it > 0 }?.toString()),
        // working server の gasho-daemon か、Gasho サーバーそのものを更新できる。
        PageItem(
            SidebarPage.Devices,
            "更新".takeIf { machines.any { updateToTell(it, state.latest) != null } || hubUpdateToTell(state.server, state.latest) != null },
        ),
        // カタログに新しい版があるか、カタログに無くなったプラグイン。
        PageItem(SidebarPage.Plugins, pluginBadge.takeIf { it > 0 }?.toString()),
        PageItem(SidebarPage.Settings),
    )
    val openWorktree = openWorktreeOf(state, route)
    val activeId = when (route) {
        Route.Home -> SidebarPage.Home.id
        is Route.Devices -> SidebarPage.Devices.id
        Route.Plugins -> SidebarPage.Plugins.id
        is Route.Settings -> SidebarPage.Settings.id
        is Route.PluginPage -> null
        is Route.Session, is Route.Worktree -> openWorktree
    }
    return SidebarUiState(pages, activeId, worktreeSection(state, saved, held, lastOpened, openWorktree))
}

/** 今の画面が出している worktree の行の id（セッションならその worktree）。 */
private fun openWorktreeOf(state: AppState, route: Route): String? = when (route) {
    is Route.Session -> state.machines.firstOrNull { it.id == route.machine }
        ?.sessions?.firstOrNull { it.sessionId == route.sessionId }
        ?.let { worktreeId(route.machine, it) }
    is Route.Worktree -> worktreeKey(route.machine, route.path)
    else -> null
}

private fun worktreeSection(
    state: AppState,
    saved: SavedWorktreeList,
    held: List<String>?,
    lastOpened: Map<String, String>,
    openWorktree: String?,
): WorktreeSection {
    val machines = state.machines
    val unread = unreadSessions(state.notifications)
    // セッションの無くなった worktree も、この端末が覚えていれば出す。
    val all = worktreesByLastUse(machines, saved.remembered)
    val repos = repoChoices(all)
    val narrowed = repos.filter { it.key in saved.repoKeys }
    // 入れ子の親: worktree を始めたフォルダー（今のものが、覚えたものより優先）。
    val parents = if (saved.nesting.on) worktreeParents(all, saved.parents + launchFolders(all)) else emptyMap()
    val byId = all.associateBy { it.id }
    // 最後に使った順を、開いているあいだは開いたときの並びに止め、つまみで並べた順にする。
    val ordered = arrangeSessions(arrangeSessions(all.map { it.id }, held), saved.order).mapNotNull(byId::get)
    val listed = narrowWorktrees(ordered, narrowed)
    val tree = nestWorktrees(listed.map { it.id }, parents)
    val children = tree.children
    val folded = saved.nesting.folded.toSet()

    fun nestedShown(key: String): List<String> =
        if (key in folded) shownWhileFolded(key, children, openWorktree) else children[key].orEmpty()
    fun allUnder(key: String): List<String> = children[key].orEmpty().flatMap { listOf(it) + allUnder(it) }
    fun shownUnder(key: String): List<String> = nestedShown(key).flatMap { listOf(it) + shownUnder(it) }
    fun waits(w: WorktreeSessions) = w.machine.connected && w.sessions.any { it.status == SessionStatus.Waiting }

    fun row(w: WorktreeSessions): WorktreeRow {
        val title = worktreeTitle(w)
        return WorktreeRow(
            id = w.id,
            title = title,
            description = listOfNotNull(w.repo, w.machine.name.takeIf { machines.size > 1 })
                .filter { it.isNotEmpty() }
                .joinToString(" · ")
                .ifEmpty { null },
            dot = statusDotLook(worktreeDot(w, unread)),
            badge = when {
                !w.machine.connected -> "オフライン"
                w.sessions.any { it.status == SessionStatus.Waiting } -> "確認"
                else -> null
            },
            open = sessionToOpen(w, lastOpened)?.let { Route.Session(w.machine.id, it.sessionId) } ?: Route.Worktree(w.machine.id, w.path),
            menu = WorktreeMenuUiState(
                title = title,
                origin = w.name?.let { worktreeOrigin(w) },
                removeProblem = removeWorktreeProblem(w.machine, w.path, if (w.subfolders) w.repoFolder else null),
            ),
        )
    }

    // 子のある行。畳んでいて、その下に隠れた worktree が確認を待っていれば、「確認」の札を出す。
    fun treeRow(w: WorktreeSessions): WorktreeRow {
        val r = row(w)
        val under = children[w.id]
        if (under.isNullOrEmpty()) return r
        val isFolded = w.id in folded
        val shown = shownUnder(w.id).toSet()
        val hiddenWaiting = isFolded && allUnder(w.id).any { it !in shown && byId[it]?.let(::waits) == true }
        return r.copy(
            badge = r.badge ?: "確認".takeIf { hiddenWaiting },
            nest = Nest(nestedShown(w.id).mapNotNull { byId[it] }.map(::treeRow), isFolded),
        )
    }

    return WorktreeSection(
        title = if (narrowed.isEmpty()) "worktree" else "worktree · ${narrowed.joinToString("、") { it.name }}",
        canRestoreOrder = saved.order != null,
        filter = RepoFilterUiState(
            choices = repos.map { RepoChoiceItem(it.key, it.name, it.machine.name.takeIf { machines.size > 1 }, it.key in saved.repoKeys) },
            nested = saved.nesting.on,
        ),
        rows = tree.roots.mapNotNull { byId[it] }.map(::treeRow),
    )
}

/**
 * 一覧の今の並び（すべての worktree の id。絞り込む前）。最後に使った順を、[held]（開いているあいだの並び）で止め、つまみで並べた順にする。
 * ドロワーを開いたときは、これを [held] にする。
 */
fun shownOrder(state: AppState, saved: SavedWorktreeList, held: List<String>?): List<String> =
    arrangeSessions(arrangeSessions(worktreesByLastUse(state.machines, saved.remembered).map { it.id }, held), saved.order)

/** 一覧のすべての worktree の id（最後に使った順）。「最後に使った順に戻す」とき、開いているあいだの並びをこれにする。 */
fun worktreeIdsByLastUse(state: AppState, saved: SavedWorktreeList): List<String> =
    worktreesByLastUse(state.machines, saved.remembered).map { it.id }

/** つまみで並べたあとに保存する並び: 今の並びの中で、見えている行 [ids] をその順にする（Web の `onReorder`）。 */
fun orderAfterDrag(state: AppState, saved: SavedWorktreeList, held: List<String>?, ids: List<String>): List<String> =
    rememberSessions(reorderShown(shownOrder(state, saved, held), ids), saved.order)

/** 行の id の worktree（メニューで選んだときの形）。 */
fun findWorktree(state: AppState, saved: SavedWorktreeList, id: String): WorktreeSessions? =
    worktreesByLastUse(state.machines, saved.remembered).firstOrNull { it.id == id }

/**
 * working server [machine] のフォルダー [path] に clone して登録したリポジトリを、絞り込んでいる一覧にも出すための、絞り込む
 * リポジトリ。ほかのリポジトリに絞り込んでいると新しいものが出ないので足す。絞り込んでいなければ null（Web の `onCloned`）。
 */
fun repoKeysAfterClone(state: AppState, saved: SavedWorktreeList, machine: String, path: String): List<String>? {
    val narrowing = repoChoices(worktreesByLastUse(state.machines, saved.remembered)).any { it.key in saved.repoKeys }
    return if (narrowing) saved.repoKeys + worktreeKey(machine, path) else null
}
