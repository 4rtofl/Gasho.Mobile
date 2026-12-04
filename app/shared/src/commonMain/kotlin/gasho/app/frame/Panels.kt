package gasho.app.frame

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import gasho.app.AppGraph
import gasho.core.state.AppState
import gasho.core.state.FileKey
import gasho.core.state.files.Eol
import gasho.core.state.files.FileDraft
import gasho.core.state.route.Route
import gasho.core.state.route.SessionPanel
import gasho.core.ui.LocalClock
import gasho.core.ui.LocalTimeZone
import gasho.core.ui.rememberNow
import gasho.feature.files.FileActions
import gasho.feature.files.FilePanel
import gasho.feature.files.FolderActions
import gasho.feature.files.FolderPanel
import gasho.feature.files.FolderUiState
import gasho.feature.files.FileUiState
import gasho.feature.files.fileUiState
import gasho.feature.files.folderUiState
import gasho.feature.graph.GraphActions
import gasho.feature.graph.GraphPanel
import gasho.feature.graph.GraphUiState
import gasho.feature.graph.graphUiState

/**
 * セッションのパネル（Web の `App.tsx` の `PanelView`）。スマホなので、セッションの画面の代わりに出す。閉じると、履歴に残さずに
 * セッションへ戻る。フォルダーとファイルは、ほかのものを開くと初めから作り直す。中身は、開いたときと、Gasho サーバーと
 * working server につなぎ直したときに読む。
 */
@Composable
internal fun Panel(graph: AppGraph, state: AppState, route: Route.Session, panel: SessionPanel) {
    val close = { graph.navigator.go(Route.Session(route.machine, route.sessionId), replace = true) }
    when (panel) {
        is SessionPanel.Graph -> Graph(graph, state, route, panel.repo, close)
        is SessionPanel.Files -> {
            val path = panel.path.orEmpty()
            key(path) { Folder(graph, state, route, path, close) }
        }
        is SessionPanel.File -> key(panel.path) { File(graph, state, route, panel.path, close) }
        is SessionPanel.Plugin -> PluginPanel(graph, state, route, panel)
    }
}

/**
 * パネルの今の時刻。1 分ごとと、状態が変わって描き直すたびに読み直す（Web の `Math.max(useNow(60_000), Date.now())`）。
 * パネルを描いたあとに読み直したファイルや commit の時刻が、「1 分後」にならない。
 */
@Composable
private fun panelNow(state: AppState): Long {
    val tick = rememberNow(60_000)
    val clock = LocalClock.current
    return remember(state, tick) { maxOf(tick, clock.now().toEpochMilliseconds()) }
}

/** フォルダー [path] のパネルの行き先（`""` はセッションのフォルダー）。 */
private fun Route.Session.folder(path: String) = copy(panel = SessionPanel.Files(path.ifEmpty { null }))

@Composable
private fun Folder(graph: AppGraph, state: AppState, route: Route.Session, path: String, close: () -> Unit) {
    val store = graph.store
    val navigator = graph.navigator
    val (machine, sessionId) = route
    val drafts by graph.fileDrafts.drafts.collectAsState()
    val now = panelNow(state)
    val zone = LocalTimeZone.current
    val ui = remember(state, machine, sessionId, path, drafts, now, zone) { folderUiState(state, machine, sessionId, path, drafts, now, zone) }
    val online = state.connected && (ui as? FolderUiState.Shown)?.place?.online == true
    LaunchedEffect(machine, sessionId, path, online) { if (online) store.loadDir(machine, sessionId, path) }
    FolderPanel(
        ui,
        FolderActions(
            onClose = close,
            onOpen = { p, folder -> navigator.go(if (folder) route.folder(p) else route.copy(panel = SessionPanel.File(p))) },
            onReload = { store.loadDir(machine, sessionId, path) },
            onCreate = { p ->
                val r = store.saveFile(machine, sessionId, p, "", create = true)
                if (r.ok) {
                    graph.fileDrafts[FileKey(machine, sessionId, p)] = FileDraft(value = "", original = "", baseHash = r.result.written?.hash, eol = Eol.Lf, bom = false)
                    navigator.go(route.copy(panel = SessionPanel.File(p)))
                }
                r.result
            },
        ),
    )
}

@Composable
private fun File(graph: AppGraph, state: AppState, route: Route.Session, path: String, close: () -> Unit) {
    val store = graph.store
    val navigator = graph.navigator
    val (machine, sessionId) = route
    val key = FileKey(machine, sessionId, path)
    val drafts by graph.fileDrafts.drafts.collectAsState()
    val wrap by graph.panels.wrap.saved.collectAsState()
    val source by graph.panels.source.saved.collectAsState()
    val now = panelNow(state)
    val zone = LocalTimeZone.current
    val ui = remember(state, machine, sessionId, path, drafts[key], wrap, source, now, zone) {
        fileUiState(state, machine, sessionId, path, drafts[key], graph.panels.wrap.isOn(wrap), graph.panels.source.isOn(source), now, zone)
    }
    val online = state.connected && (ui as? FileUiState.Shown)?.place?.online == true
    LaunchedEffect(machine, sessionId, path, online) { if (online) store.loadFile(machine, sessionId, path) }
    FilePanel(
        ui,
        FileActions(
            onClose = close,
            onOpenFolder = { p -> navigator.go(route.folder(p)) },
            onReload = { store.loadFile(machine, sessionId, path) },
            onDraft = { graph.fileDrafts[key] = it },
            onSave = { content, baseHash -> store.saveFile(machine, sessionId, path, content, baseHash = baseHash).result },
            onWrap = graph.panels.wrap::set,
            onSource = graph.panels.source::set,
        ),
    )
}

@Composable
private fun Graph(graph: AppGraph, state: AppState, route: Route.Session, repo: String?, close: () -> Unit) {
    val store = graph.store
    val (machine, sessionId) = route
    val open by graph.panels.branchList.saved.collectAsState()
    val now = panelNow(state)
    val zone = LocalTimeZone.current
    val ui = remember(state, machine, sessionId, repo, open, now, zone) {
        graphUiState(state, machine, sessionId, repo, graph.panels.branchList.isOn(open), now, zone)
    }
    val shown = ui as? GraphUiState.Shown
    val selected = shown?.selected.orEmpty()
    val online = state.connected && shown?.online == true
    LaunchedEffect(machine, sessionId, selected, online) { if (online) store.loadGraph(machine, sessionId, selected) }
    GraphPanel(
        ui,
        GraphActions(
            onClose = close,
            onReload = { store.loadGraph(machine, sessionId, selected) },
            // タブは、履歴に積まずに入れ替える。
            onSelectRepo = { p -> graph.navigator.go(route.copy(panel = SessionPanel.Graph(p)), replace = true) },
            onBranchList = graph.panels.branchList::set,
        ),
    )
}
