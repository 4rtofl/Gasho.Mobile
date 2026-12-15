// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import gasho.app.AppGraph
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.LocalPanelDocked
import gasho.core.designsystem.isDesktop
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
import gasho.feature.files.FileUiState
import gasho.feature.files.FolderActions
import gasho.feature.files.FolderPanel
import gasho.feature.files.FolderUiState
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
    val wrapDefault = !isDesktop()
    val ui = remember(state, machine, sessionId, path, drafts[key], wrap, wrapDefault, source, now, zone) {
        fileUiState(state, machine, sessionId, path, drafts[key], graph.panels.wrap.isOn(wrap, wrapDefault), graph.panels.source.isOn(source), now, zone)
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

// Web の `lib/widths.ts` の、セッションの横のパネルの幅。
private val PANEL_WIDTH_MIN = 380.dp
private val PANEL_WIDTH_MAX = 620.dp

/** パネルを会話の上に重ねるとき、左に見えたままにする会話の幅（いちばん狭い 768dp の窓で、サイドバーとパネルが残す幅）。 */
private val CONVERSATION_MIN = 140.dp

/** パネルの横に並べた会話が、読める幅の下限（スマホの画面ほど）。 */
private val CONVERSATION_READABLE = 360.dp

/** [room]（会話とパネルで分ける幅: 窓からサイドバーを除いた幅）では、会話が読めないので、パネルを会話の上に重ねるか。 */
private fun panelOverlays(room: Dp): Boolean = room - PANEL_WIDTH_MIN < CONVERSATION_READABLE

/** [width] を、パネルの幅の範囲と、[room] で会話に残す幅に収める（Web の `clampPanelWidth`）。 */
private fun clampPanelWidth(width: Dp, room: Dp = Dp.Infinity): Dp {
    val left = if (room != Dp.Infinity && panelOverlays(room)) CONVERSATION_MIN else CONVERSATION_READABLE
    return maxOf(PANEL_WIDTH_MIN, minOf(PANEL_WIDTH_MAX, room - left, width))
}

/**
 * 幅の広い形で、[main]（セッションの画面）の右に [panel] を出す（Web の `App.tsx` の `DockedPanel`。`border-l border-border
 * bg-background`）。パネルの幅は窓の 40% を範囲に収めたもの（Web の `defaultPanelWidth`）。会話が読めない幅になるときは、
 * 会話の上に重ねて影を付け（`absolute right-0 shadow-2xl shadow-black/50`）、左に会話を少し見せる。[panel] が無ければ
 * [main] だけを出す。パネルを開き閉じしても [main] は作り直さない（スクロールと入力欄を残す）。
 */
@Composable
internal fun DockedPanel(windowWidth: Dp, panel: (@Composable () -> Unit)?, modifier: Modifier = Modifier, main: @Composable () -> Unit) {
    BoxWithConstraints(modifier) {
        val room = maxWidth
        val overlays = panelOverlays(room)
        val width = clampPanelWidth(clampPanelWidth(windowWidth * 0.4f), room)
        val border = GashoTheme.colors.border
        Layout(
            content = {
                Box { main() }
                if (panel != null) {
                    Box(
                        Modifier
                            .then(if (overlays) Modifier.shadow(25.dp, ambientColor = Color.Black, spotColor = Color.Black) else Modifier)
                            .background(GashoTheme.colors.background)
                            .drawWithContent {
                                drawContent()
                                drawLine(border, Offset(0.5.dp.toPx(), 0f), Offset(0.5.dp.toPx(), size.height), 1.dp.toPx())
                            }
                            .padding(start = 1.dp),
                    ) {
                        CompositionLocalProvider(LocalPanelDocked provides true) { panel() }
                    }
                }
            },
        ) { measurables, constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val panelW = if (measurables.size > 1) width.roundToPx().coerceAtMost(w) else 0
            val mainW = if (overlays) w else w - panelW
            val m = measurables[0].measure(Constraints.fixed(mainW, h))
            val p = measurables.getOrNull(1)?.measure(Constraints.fixed(panelW, h))
            layout(w, h) {
                m.place(0, 0)
                p?.place(w - panelW, 0)
            }
        }
    }
}
