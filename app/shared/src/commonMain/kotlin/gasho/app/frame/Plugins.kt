// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import gasho.app.AppGraph
import gasho.core.state.AppState
import gasho.core.state.panel.panelMissingText
import gasho.core.state.panel.panelSession
import gasho.core.state.route.Route
import gasho.core.state.route.SessionPanel
import gasho.core.state.route.hrefOf
import gasho.feature.plugins.PluginNotice
import gasho.feature.plugins.PluginPanelNotice
import gasho.feature.plugins.PluginsActions
import gasho.feature.plugins.PluginsScreen
import gasho.feature.plugins.pluginsUiState
import kotlinx.coroutines.launch

/** プラグインの画面。プラグインの設定は、端末のブラウザーで Web の設定の画面に開く。 */
@Composable
internal fun Plugins(graph: AppGraph, state: AppState) {
    val store = graph.store
    val openWeb = rememberOpenWeb(graph)
    val actions = remember(graph, openWeb) {
        PluginsActions(
            send = { command, timeout -> store.sendPluginCommand(command, timeout) },
            requestCatalog = { store.requestCatalog(it) },
            openSettings = { openWeb(Route.Settings(it)) },
        )
    }
    PluginsScreen(remember(state) { pluginsUiState(state) }, actions)
}

/** プラグインのページ（Web の `PluginPageView`）。アプリはプラグインを動かさないので、ブラウザーで開くボタンを出す。 */
@Composable
internal fun PluginPage(graph: AppGraph, state: AppState, route: Route.PluginPage) {
    val openWeb = rememberOpenWeb(graph)
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PluginView(graph, state, route.plugin, onOpenWeb = { openWeb(route) })
    }
}

/** worktree の画面のプラグインの画面と、プラグインのページの本文（Web の `Notice`）。 */
@Composable
internal fun PluginView(graph: AppGraph, state: AppState, plugin: String, onOpenWeb: () -> Unit) {
    PluginNotice(
        info = state.plugins.firstOrNull { it.id == plugin },
        plugin = plugin,
        synced = state.synced,
        onOpenWeb = onOpenWeb,
        onOpenPlugins = { graph.navigator.go(Route.Plugins) },
    )
}

/** セッションのプラグインのパネル（Web の `PluginPanelView`）。閉じると、履歴に残さずにセッションへ戻る。 */
@Composable
internal fun PluginPanel(graph: AppGraph, state: AppState, route: Route.Session, panel: SessionPanel.Plugin) {
    val openWeb = rememberOpenWeb(graph)
    PluginPanelNotice(
        info = state.plugins.firstOrNull { it.id == panel.plugin },
        plugin = panel.plugin,
        synced = state.synced,
        missing = if (panelSession(state, route.machine, route.sessionId) == null) panelMissingText(state, route.machine) else null,
        onOpenWeb = { openWeb(route) },
        onClose = { graph.navigator.go(Route.Session(route.machine, route.sessionId), replace = true) },
    )
}

/** 端末のブラウザーで、登録した Gasho サーバーの Web の画面を開く（テストでは登録が無いので何もしない）。 */
@Composable
internal fun rememberOpenWeb(graph: AppGraph): (Route) -> Unit {
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    return remember(graph, uri, scope) {
        { route ->
            scope.launch {
                val server = graph.registrations?.read()?.server ?: return@launch
                uri.openUri(server.http("/").toString() + hrefOf(route))
            }
        }
    }
}
