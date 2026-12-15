// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import gasho.app.AppGraph
import gasho.core.protocol.SessionCommand
import gasho.core.state.AppState
import gasho.core.state.SERVER_TIMEOUT
import gasho.core.state.route.DevicesSection
import gasho.core.state.route.Route
import gasho.feature.devices.DevicesActions
import gasho.feature.devices.DevicesScreen
import gasho.feature.devices.devicesUiState

/** 端末の画面。`#/devices/updates` で開いたら、更新の欄までスクロールする。 */
@Composable
internal fun Devices(graph: AppGraph, state: AppState, route: Route.Devices) {
    val store = graph.store
    val actions = remember(store) {
        DevicesActions(
            api = store::api,
            unregister = store::unregister,
            checkLatest = store::checkLatest,
            // Web と同じく、gasho-daemon の更新は始めたかの答えを 20 秒待つ。
            updateDaemon = { machine, version -> store.sendCommand(machine, SessionCommand.DaemonUpdate(version), SERVER_TIMEOUT) },
            updateServer = { version -> store.updateServer(version) },
            awaitDaemonUpdate = store::awaitDaemonUpdate,
            setSenjuPolicy = { device, policy -> store.setSenjuPolicy(device, policy) },
        )
    }
    DevicesScreen(devicesUiState(state), actions, openUpdates = route.section == DevicesSection.Updates)
}
