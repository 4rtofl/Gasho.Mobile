// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import gasho.app.AppGraph
import gasho.core.state.AppState
import gasho.core.state.route.DevicesSection
import gasho.core.state.route.Route
import gasho.feature.session.TranscriptSample
import gasho.feature.settings.SettingsActions
import gasho.feature.settings.SettingsScreen
import gasho.feature.settings.settingsUiState

/** 設定の画面。会話の文字の大きさの見本は、セッションの画面の会話の行で描く。 */
@Composable
internal fun Settings(graph: AppGraph, state: AppState) {
    val store = graph.store
    val size by graph.chatText.size.collectAsState()
    val open by graph.settingsSections.open.collectAsState()
    val actions = remember(graph) {
        SettingsActions(
            setChatTextSize = graph.chatText::set,
            setOpen = graph.settingsSections::set,
            setDefaultAgent = { store.setDefaultAgent(it) },
            setDefaultModel = { store.setDefaultModel(it) },
            setDefaultEffort = { store.setDefaultEffort(it) },
            openUpdates = { graph.navigator.go(Route.Devices(DevicesSection.Updates)) },
        )
    }
    SettingsScreen(settingsUiState(state, size, open, graph.build), actions) { entries, textSize -> TranscriptSample(entries, textSize) }
}
