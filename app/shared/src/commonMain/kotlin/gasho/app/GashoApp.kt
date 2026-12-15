// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import coil3.compose.setSingletonImageLoaderFactory
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import gasho.app.frame.AppFrame
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.LayerHost
import gasho.core.state.Auth
import gasho.feature.pair.LoadingScreen
import gasho.feature.pair.PairScreen
import gasho.feature.pair.UnreachableScreen
import gasho.feature.pair.guessDeviceName
import gasho.feature.pair.pairUiState
import gasho.feature.session.LocalSentFileShare

/**
 * アプリ全体。iOS・Android・デスクトップで同じものを出す。登録の前は、Web の `App.tsx` と同じく `AppState.auth` で表示を
 * 切り替え（読み込み中・つながらない・登録の画面）、登録したあとはアプリの枠（[AppFrame]）を出す。
 * アプリが前に出たか、裏に回ったかを `AppStore` に伝える（Web の `visibilitychange`）。
 * [leaveApp] は、履歴の一番前から戻る操作で Gasho を離れる処理（Android）。その操作で離れない端末（iOS・デスクトップ）は null。
 */
@Composable
fun GashoApp(graph: AppGraph, leaveApp: (() -> Unit)? = null) {
    val store = graph.store
    // Claude が送った画像を読む（登録の Cookie を付ける）。
    setSingletonImageLoaderFactory { context -> mediaImageLoader(context, graph.registrations) }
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
        // Claude が送ったファイルを共有シートに渡す（登録の Cookie を付けて取る）。画面を移っても取り続ける。
        val share = rememberSentFileShare(graph.registrations)
        // メニュー・ダイアログ・ドロワーは、この上に重ねて描く。
        CompositionLocalProvider(LocalSentFileShare provides share) {
            LayerHost(Modifier.fillMaxSize().background(GashoTheme.colors.background)) {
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
                    Auth.Registered -> AppFrame(graph, state, leaveApp)
                }
            }
        }
    }
}
