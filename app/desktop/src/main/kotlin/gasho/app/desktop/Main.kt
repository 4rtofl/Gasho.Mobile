// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.desktop

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import gasho.app.GashoApp
import gasho.app.desktopAppGraph

/** iPhone の幅（393×852）の窓でアプリを出す。 */
fun main() {
    val graph = desktopAppGraph()
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Gasho",
            state = rememberWindowState(size = DpSize(393.dp, 852.dp)),
        ) {
            GashoApp(graph)
        }
    }
}
