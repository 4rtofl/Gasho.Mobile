package gasho.app.frame

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalUriHandler
import gasho.app.AppGraph
import gasho.core.state.AppState
import gasho.core.state.route.Route
import gasho.core.state.route.hrefOf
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
