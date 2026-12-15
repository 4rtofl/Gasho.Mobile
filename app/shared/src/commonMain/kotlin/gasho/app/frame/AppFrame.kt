// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import gasho.app.AppGraph
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.ConfirmDialog
import gasho.core.designsystem.component.LocalPanelBar
import gasho.core.designsystem.component.PanelBar
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.isDesktop
import gasho.core.designsystem.markdown.LocalChatScale
import gasho.core.designsystem.windowSize
import gasho.core.client.UNIFIED_ACCOUNTS
import gasho.core.protocol.SessionCommand
import gasho.core.state.AppState
import gasho.core.state.betaEnabled
import gasho.core.state.files.isDirty
import gasho.core.state.prefs.CHAT_TEXT_DEFAULT
import gasho.core.state.route.Route
import gasho.core.state.worktree.LaunchInitial
import gasho.core.state.worktree.SessionAction
import gasho.core.state.worktree.SessionActionRequest
import gasho.core.state.worktree.WorktreeSessions
import gasho.core.state.worktree.cloneRepo
import gasho.core.state.worktree.createFolder
import gasho.core.state.worktree.forkSession
import gasho.core.state.worktree.launchSession
import gasho.core.state.worktree.movedSession
import gasho.core.state.worktree.registerRepo
import gasho.core.state.worktree.removeSession
import gasho.core.state.worktree.renameSession
import gasho.core.state.worktree.sessionLabel
import gasho.core.state.worktree.shownStatus
import gasho.core.state.worktree.unregisterRepo
import gasho.core.ui.LocalOfficialAntigravityMark
import gasho.core.ui.LocalTimeZone
import gasho.core.ui.RemoveSessionDialog
import gasho.core.ui.SessionHeaderToggle
import gasho.core.ui.SessionNameDialog
import gasho.core.ui.rememberNow
import gasho.feature.gassho.GasshoFrom
import gasho.feature.gassho.GasshoOverlay
import gasho.feature.gassho.GasshoState
import gasho.feature.home.HomeActions
import gasho.feature.home.HomeScreen
import gasho.feature.home.ScreenGrantActions
import gasho.feature.home.homeUiState
import gasho.feature.launch.LaunchActions
import gasho.feature.launch.LaunchDialog
import gasho.feature.launch.LaunchPanel
import gasho.feature.repos.CloneActions
import gasho.feature.repos.CloneRepoDialog
import gasho.feature.repos.ReposActions
import gasho.feature.repos.ReposDialog
import gasho.feature.sidebar.NameDialog
import gasho.feature.sidebar.RemoveDialog
import gasho.feature.sidebar.SidebarActions
import gasho.feature.sidebar.SidebarScreen
import gasho.feature.sidebar.findWorktree
import gasho.feature.sidebar.nameDialogUiState
import gasho.feature.sidebar.orderAfterDrag
import gasho.feature.sidebar.removeDialogUiState
import gasho.feature.sidebar.removeWorktree
import gasho.feature.sidebar.repoKeysAfterClone
import gasho.feature.sidebar.shownOrder
import gasho.feature.sidebar.sidebarUiState
import gasho.feature.sidebar.worktreeIdsByLastUse

/** worktree の行のメニューで選んだもの（Web の `WorktreeActionRequest`）。[worktree] は選んだときの形。 */
private sealed interface WorktreeAction {
    val worktree: WorktreeSessions

    data class Rename(override val worktree: WorktreeSessions) : WorktreeAction

    data class Remove(override val worktree: WorktreeSessions) : WorktreeAction
}

/** Gasho のサイト（Web の `App.tsx` の `SITE_URL`）。ロゴの合掌のあとに開く。 */
private const val SITE_URL = "https://d15rkbm4ghff09.cloudfront.net/gasho/"

/**
 * 登録したあとの画面の枠（Web の `App.tsx` の登録後の部分）。上から、お知らせの帯、上のバー、今の画面を並べ、ドロワーと
 * 行のメニューのダイアログを重ねる。戻る操作は、開いているドロワー・ダイアログ・メニューを先に閉じ、無ければ前の画面に戻る。
 * 履歴の一番前から戻ると [leaveApp] で Gasho を離れる。保存していないファイルがあれば、離れる前に聞く。
 *
 * 窓の幅が 768dp 以上なら（Web の `md:`）、上のバーとドロワーの代わりに、サイドバーを左に出したままにし、セッションの
 * パネルをセッションの横に出す。
 */
@Composable
internal fun AppFrame(graph: AppGraph, state: AppState, leaveApp: (() -> Unit)? = null) {
    val navigator = graph.navigator
    val history by navigator.history.collectAsState()
    val route = history.last()
    val saved by graph.worktreeList.saved.collectAsState()
    val lastOpened by graph.lastOpened.collectAsState()
    val notice by graph.notice.collectAsState()
    val headerSaved by graph.sessionHeader.saved.collectAsState()
    val headerSmall by graph.sessionHeader.smallShown.collectAsState()
    val desktop = isDesktop()
    val roomy = roomy()
    val headerShown = graph.sessionHeader.shown(roomy, headerSaved, headerSmall)
    val chatSize by graph.chatText.size.collectAsState()
    var drawerOpen by rememberSaveable { mutableStateOf(false) }
    // ドロワーを開いているあいだの worktree の並び（Claude が動くと最後に使った順が変わり、押そうとした行が動くので止める。Gasho#109）。
    var held by remember { mutableStateOf<List<String>?>(null) }
    var action by remember { mutableStateOf<WorktreeAction?>(null) }
    // セッションのメニューで選んだもののダイアログ（Web の `SessionActionDialog`）。タブが描き直されても、フォークで画面が
    // 変わっても残すため、ここに置く。
    var sessionAction by remember { mutableStateOf<SessionActionRequest?>(null) }
    // 始められなかったフォルダーのために開く、新しいセッションの欄のダイアログ（Web の `App.tsx` の `openLaunch`）。
    var launchFor by remember { mutableStateOf<LaunchInitial?>(null) }
    // リポジトリの登録と clone のダイアログ（ドロワーの絞り込みのメニューと、その横のボタンから開く）。
    var reposOpen by remember { mutableStateOf(false) }
    var cloneOpen by remember { mutableStateOf(false) }
    // ドロワーのロゴの隠し機能（Web の `App.tsx` の `gassho`）。
    val gassho = remember { GasshoState() }

    // セッションのある worktree と、worktree を始めたフォルダーを覚える（セッションが無くなっても、一覧に残す）。
    LaunchedEffect(state.machines) { graph.worktreeList.rememberFrom(state.machines) }
    // /clear のあと、セッションは新しい id で続く: 入力欄の中身と送った発言も移す（画面に出ていないセッションも、画面が移る前に）。
    LaunchedEffect(state.machines) {
        graph.composer.moveDrafts(state.machines)
        graph.fileDrafts.moveDrafts(state.machines)
    }
    // /clear のあと、セッションは新しい id で続く: その画面（と横のパネル）も移る。
    val movedTo = (route as? Route.Session)?.let { r -> movedSession(state.machines.firstOrNull { it.id == r.machine }, r.sessionId)?.sessionId }
    LaunchedEffect(route, movedTo) {
        if (movedTo != null && route is Route.Session) navigator.go(route.copy(sessionId = movedTo), replace = true)
    }

    fun closeDrawer() {
        drawerOpen = false
        held = null
    }
    // ドロワーはスマホのもの: 窓が広くなったら隠れるので閉じ、止めていた一覧も放す（Web の `App.tsx`）。
    LaunchedEffect(desktop) { if (desktop) closeDrawer() }

    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = history.size > 1,
        onBackCompleted = { navigator.back() },
    )
    // 書きかけのファイルはアプリの中を行き来しても残り、Gasho を離れると、そのあと端末がアプリを終えたときに消える。
    // Web の `lib/file-drafts.ts` がページを離れる前に聞く（`beforeunload`）のと同じく聞く。文言はブラウザーの問いのもの。
    val fileDrafts by graph.fileDrafts.drafts.collectAsState()
    var askLeave by remember { mutableStateOf(false) }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = leaveApp != null && history.size <= 1 && fileDrafts.values.any { it.isDirty },
        onBackCompleted = { askLeave = true },
    )
    if (askLeave && leaveApp != null) {
        ConfirmDialog(
            "Gasho を離れますか？",
            detail = "行った変更が保存されない可能性があります。",
            confirm = "離れる",
            onConfirm = {
                askLeave = false
                leaveApp()
            },
            onDismiss = { askLeave = false },
        )
    }

    // パネルの見出しは、パネルが置き、上のバーが出す（Web の `PanelBarContext`）。
    val panelBar = remember { PanelBar() }
    val windowWidth = windowSize().width
    // 幅の広い形のサイドバーを畳んでいるか。Web と同じく覚えておかず、アプリを開くたびに開いた形で出す。
    var sidebarCollapsed by rememberSaveable { mutableStateOf(false) }
    val sidebar = @Composable {
        val ui = sidebarUiState(state, saved, route, held, lastOpened)
        val prefs = graph.worktreeList
        SidebarScreen(
            ui = ui,
            actions = SidebarActions(
                onOpen = { to ->
                    // 幅の広い形では、サイドバーを押したあいだ一覧を止めたままにする（Web はマウスがサイドバーの上にあるあいだ）。
                    if (!desktop) closeDrawer()
                    navigator.go(to)
                },
                onReorder = { ids -> prefs.setOrder(orderAfterDrag(state, saved, held, ids)) },
                onRestoreOrder = {
                    prefs.setOrder(null)
                    // 開いているあいだも、最後に使った順を出す。
                    held = held?.let { worktreeIdsByLastUse(state, saved) }
                },
                onFold = prefs::foldParent,
                onPickRepos = prefs::setRepoKeys,
                onNest = prefs::setNested,
                onRegisterRepos = { reposOpen = true },
                onCloneRepo = { cloneOpen = true },
                onRename = { id -> findWorktree(state, saved, id)?.let { action = WorktreeAction.Rename(it) } },
                onRemove = { id -> findWorktree(state, saved, id)?.let { action = WorktreeAction.Remove(it) } },
                onLogoTap = { at, center, size -> gassho.tap(at) { GasshoFrom(center, size) } },
            ),
            logoAway = gassho.from != null,
            collapsed = desktop && sidebarCollapsed,
            onToggle = if (desktop) ({ sidebarCollapsed = !sidebarCollapsed }) else null,
        )
    }
    val holdState = rememberUpdatedState { if (held == null) held = shownOrder(state, saved, null) }
    CompositionLocalProvider(
        LocalPanelBar provides panelBar,
        LocalOfficialAntigravityMark provides state.betaEnabled(UNIFIED_ACCOUNTS),
    ) {
        Row(Modifier.fillMaxSize()) {
            // サイドバーを押したら一覧を止め、外を押したら放す（iPad の Safari では、触った所にマウスが来て、外を触るまで残る）。
            if (desktop) SidebarAside(sidebarCollapsed, onPress = { holdState.value() }, content = sidebar)
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + if (desktop) WindowInsetsSides.End else WindowInsetsSides.Horizontal))
                    .imePadding()
                    .then(if (desktop) Modifier.onPressStart { held = null } else Modifier),
            ) {
                notice?.let { NoticeBanner(it, onClose = { graph.notice.value = null }) }
                if (!desktop) {
                    val title = topBarTitle(state, route)
                    TopBar(
                        title = title,
                        connected = state.connected,
                        onOpenDrawer = {
                            held = shownOrder(state, saved, null)
                            drawerOpen = true
                        },
                        headerShown = headerShown.takeIf { title is TopBarTitle.Session },
                        onToggleHeader = { graph.sessionHeader.toggle(roomy) },
                    )
                }
                val panel = (route as? Route.Session)?.panel
                CompositionLocalProvider(LocalChatScale provides chatSize / CHAT_TEXT_DEFAULT.toFloat()) {
                    DockedPanel(
                        windowWidth = windowWidth,
                        panel = if (desktop && panel != null && route is Route.Session) ({ Panel(graph, state, route, panel) }) else null,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        when (route) {
                            Route.Home -> Home(graph, state)
                            is Route.Devices -> Devices(graph, state, route)
                            is Route.Settings -> Settings(graph, state)
                            Route.Plugins -> Plugins(graph, state)
                            is Route.PluginPage -> PluginPage(graph, state, route)
                            // スマホでは、パネルをセッションの画面の代わりに出す。
                            is Route.Session -> when {
                                panel != null && !desktop -> Panel(graph, state, route, panel)
                                else -> Session(
                                    graph,
                                    state,
                                    route,
                                    headerShown = headerShown,
                                    headerToggle = if (desktop) ({ SessionHeaderToggle(headerShown, onToggle = { graph.sessionHeader.toggle(roomy) }) }) else null,
                                    onAction = { sessionAction = it },
                                    onAskTrust = { launchFor = it },
                                )
                            }
                            is Route.Worktree -> Worktree(graph, state, route, onAction = { sessionAction = it }, onAskTrust = { launchFor = it })
                        }
                    }
                }
            }
        }
    }

    Drawer(open = drawerOpen, onClose = ::closeDrawer, content = sidebar)
    gassho.from?.let { from -> GasshoOverlay(from, href = SITE_URL, onClose = gassho::close) }

    // 選び直したら、新しいダイアログにする。
    action?.let { a ->
        key(a) { WorktreeActionDialog(graph, a, onClose = { action = null }) }
    }
    sessionAction?.let { r ->
        key(r.action, r.machine.id, r.session.sessionId) { SessionActionDialog(graph, state, r, onClose = { sessionAction = null }) }
    }
    if (reposOpen) {
        ReposDialog(
            machines = state.machines,
            actions = remember(graph) { reposActions(graph) },
            onClose = { reposOpen = false },
        )
    }
    if (cloneOpen) {
        CloneRepoDialog(
            machines = state.machines,
            actions = remember(graph) { cloneActions(graph) },
            onClose = { cloneOpen = false },
            onCloned = { machine, path ->
                val list = graph.worktreeList
                repoKeysAfterClone(graph.store.state.value, list.saved.value, machine, path)?.let(list::setRepoKeys)
            },
        )
    }
    launchFor?.let { initial ->
        key(initial) {
            LaunchDialog(
                machines = state.machines,
                defaultAgent = state.server?.defaultAgent,
                actions = remember(graph) { launchActions(graph) },
                initial = initial,
                onClose = { launchFor = null },
                onLaunched = ::closeDrawer,
            )
        }
    }
}

/** 新しいセッションの欄が頼むことを、Gasho サーバーと画面の移り変わりにつなぐ。始まったセッションを開く。 */
private fun launchActions(graph: AppGraph) = LaunchActions(
    launch = { machine, cwd, name, trust, agent -> launchSession(graph.store, machine, cwd, agent, name, trust) },
    createFolder = { machine, parent, name -> createFolder(graph.store, machine, parent, name) },
    clone = { machine, parent, repo, name -> cloneRepo(graph.store, machine, parent, repo, name).result },
    open = { machine, sessionId -> graph.navigator.go(Route.Session(machine, sessionId)) },
)

/** リポジトリの登録のダイアログが頼むことを、Gasho サーバーにつなぐ。 */
private fun reposActions(graph: AppGraph) = ReposActions(
    register = { machine, path -> registerRepo(graph.store, machine, path).result },
    unregister = { machine, path -> unregisterRepo(graph.store, machine, path).result },
)

/** clone のダイアログが頼むことを、Gasho サーバーにつなぐ。 */
private fun cloneActions(graph: AppGraph) = CloneActions(
    clone = { machine, parent, repo, name -> cloneRepo(graph.store, machine, parent, repo, name) },
    register = { machine, path -> registerRepo(graph.store, machine, path) },
    isGone = { machine -> graph.store.state.value.machines.firstOrNull { it.id == machine }?.connected != true },
)

@Composable
private fun SessionActionDialog(graph: AppGraph, state: AppState, request: SessionActionRequest, onClose: () -> Unit) {
    val machine = request.machine
    val sessionId = request.session.sessionId
    when (request.action) {
        SessionAction.Rename, SessionAction.Fork -> {
            val fork = request.action == SessionAction.Fork
            SessionNameDialog(
                fork = fork,
                machine = machine,
                session = request.session,
                onSubmit = { name ->
                    if (fork) forkSession(graph.store, machine.id, sessionId, name) else renameSession(graph.store, machine.id, sessionId, name)
                },
                onOpen = { id -> graph.navigator.go(Route.Session(machine.id, id)) },
                onClose = onClose,
            )
        }
        SessionAction.Remove -> {
            // 今の形で聞く（メニューを開いてから作業を始めたかもしれない）。
            val live = state.machines.firstOrNull { it.id == machine.id }?.sessions?.firstOrNull { it.sessionId == sessionId } ?: request.session
            RemoveSessionDialog(
                machine = machine,
                session = live,
                onRemove = { removeSession(graph.store, graph.navigator, machine.id, sessionId) },
                onClose = onClose,
            )
        }
    }
}

@Composable
private fun WorktreeActionDialog(graph: AppGraph, action: WorktreeAction, onClose: () -> Unit) {
    val w = action.worktree
    when (action) {
        is WorktreeAction.Rename -> NameDialog(
            ui = remember { nameDialogUiState(w) },
            onSave = { name ->
                val r = graph.store.setWorktreeName(w.machine.id, w.path, name)
                if (r.ok) null else r.error ?: "名前を変えられませんでした。"
            },
            onClose = onClose,
        )
        is WorktreeAction.Remove -> {
            // セッションは、ダイアログを開いたときの一覧（Web と同じく、今の状態から読む）。
            val ui = remember {
                val live = graph.store.state.value.machines.firstOrNull { it.id == w.machine.id }
                removeDialogUiState(if (live != null) w.copy(machine = live) else w)
            }
            RemoveDialog(
                ui = ui,
                onRemove = { deleteBranch, force ->
                    removeWorktree(
                        store = graph.store,
                        prefs = graph.worktreeList,
                        navigator = graph.navigator,
                        machine = w.machine.id,
                        path = w.path,
                        branch = w.branch?.takeIf { deleteBranch },
                        force = force,
                        showNotice = { graph.notice.value = it },
                    )
                },
                onClose = onClose,
            )
        }
    }
}

/** 上のバーの真ん中: パネルならその見出し、Gasho が出すセッションならその名前、ほかはロゴ（Web の `<header>`）。 */
private fun topBarTitle(state: AppState, route: Route): TopBarTitle {
    if (route !is Route.Session) return TopBarTitle.Brand
    if (route.panel != null) return TopBarTitle.Panel
    val machine = state.machines.firstOrNull { it.id == route.machine }
    val session = machine?.sessions?.firstOrNull { it.sessionId == route.sessionId }
    if (session?.managed != true) return TopBarTitle.Brand
    return TopBarTitle.Session(sessionLabel(session), if (machine.connected) shownStatus(session) else null, session.hibernation)
}

/**
 * ホーム。時刻で変わる表示（「3 分前」）は、30 秒ごとに描き直す。開いたときと、Gasho サーバーにつなぎ直したときに、日ごとのトークンを
 * 頼む（Web の `TokenHeatmap` の `requestTokenDays` と `onConnected`）。
 */
@Composable
private fun Home(graph: AppGraph, state: AppState) {
    val now = rememberNow()
    val zone = LocalTimeZone.current
    val ui = remember(state, now, zone) { homeUiState(state, now, zone) }
    val tileOrder by graph.homeTiles.saved.collectAsState()
    LaunchedEffect(state.connected) {
        if (state.connected) graph.store.requestTokenDays()
    }
    val launch = remember(graph) { launchActions(graph) }
    HomeScreen(
        ui = ui,
        tileOrder = tileOrder,
        actions = remember(graph) {
            HomeActions(
                onOpen = graph.navigator::go,
                onMarkRead = { id -> graph.store.markRead(listOf(id)) },
                onTileOrder = graph.homeTiles::setOrder,
                screens = ScreenGrantActions(
                    onGrant = { machine, sessionId, device, level ->
                        graph.store.sendCommand(machine, SessionCommand.ScreenGrant(sessionId, device, level)).takeUnless { it.ok }?.let { it.error.orEmpty() }
                    },
                    onRevoke = { machine, sessionId, device ->
                        graph.store.sendCommand(machine, SessionCommand.ScreenRevoke(sessionId, device)).takeUnless { it.ok }?.let { it.error.orEmpty() }
                    },
                ),
            )
        },
        launchPanel = { onClose -> LaunchPanel(state.machines, state.server?.defaultAgent, launch, onClose) },
    )
}

/** 窓が広くて高いか（Web の `lib/session-header.ts` の `ROOMY`: 幅 768dp 以上、高さ 500dp 以上）。セッションのヘッダーを出すかを覚える。 */
@Composable
private fun roomy(): Boolean = isDesktop() && windowSize().height >= 500.dp

/** 中を押し始めたら [onPress] を呼ぶ（中の部品も押す）。 */
private fun Modifier.onPressStart(onPress: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onPress()
    }
}
