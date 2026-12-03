package gasho.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import gasho.core.designsystem.GashoTheme
import gasho.core.state.AppStore
import gasho.core.state.Auth
import gasho.feature.pair.LoadingScreen
import gasho.feature.pair.PairScreen
import gasho.feature.pair.UnreachableScreen
import gasho.feature.pair.guessDeviceName
import gasho.feature.pair.pairUiState

/** アプリ全体。iOS・Android・デスクトップで同じものを出す。 */
@Composable
fun GashoApp(graph: AppGraph) = GashoApp(graph.store)

/**
 * 登録の前は、Web の `App.tsx` と同じく `AppState.auth` で表示を切り替える（読み込み中・つながらない・登録の画面）。
 * アプリが前に出たか、裏に回ったかを [store] に伝える（Web の `visibilitychange`）。
 */
@Composable
fun GashoApp(store: AppStore) {
    GashoTheme {
        val state by store.state.collectAsState()
        LifecycleStartEffect(store) {
            store.setVisible(true)
            onStopOrDispose { store.setVisible(false) }
        }
        // 「接続先を変える」で登録の画面を開いたか。開いたときは、戻る操作で前の Gasho サーバーにつなぎ直す。
        var changingServer by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(state.auth) {
            if (state.auth != Auth.Unregistered) changingServer = false
        }
        when (state.auth) {
            Auth.Checking -> LoadingScreen()
            Auth.Unreachable -> UnreachableScreen(
                onChangeServer = {
                    changingServer = true
                    store.changeServer()
                },
            )
            Auth.Unregistered -> {
                NavigationBackHandler(
                    state = rememberNavigationEventState(NavigationEventInfo.None),
                    isBackEnabled = changingServer,
                    onBackCompleted = {
                        changingServer = false
                        store.start()
                    },
                )
                PairScreen(pairUiState(state, guessDeviceName()), onPair = store::pair)
            }
            Auth.Registered -> RegisteredScreen(state)
        }
    }
}
