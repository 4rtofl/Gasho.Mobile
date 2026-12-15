// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app

import androidx.compose.ui.window.ComposeUIViewController
import com.russhwolf.settings.NSUserDefaultsSettings
import gasho.core.client.KeychainRegistrationStore
import gasho.core.state.AppBuild
import platform.Foundation.NSBundle
import platform.Foundation.NSUserDefaults
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_monitor_t
import platform.Network.nw_path_status_satisfied
import platform.UIKit.UIViewController
import platform.darwin.dispatch_get_main_queue

/** iOS のアプリの部品。登録は Keychain に、端末の設定は NSUserDefaults に置く。 */
private val graph: AppGraph by lazy {
    val version = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String
    startApp(KeychainRegistrationStore(), NSUserDefaultsSettings(NSUserDefaults.standardUserDefaults), AppBuild("iOS", version ?: "不明"), IosNetworkWatcher())
}

/** iOS のアプリ（app/ios の Swift）が出す画面。 */
fun MainViewController(): UIViewController = ComposeUIViewController { GashoApp(graph) }

/** ネットワークにつながっていない状態から、つながった状態に戻ったら知らせる（Network の `nw_path_monitor`）。 */
private class IosNetworkWatcher : NetworkWatcher {
    private var monitor: nw_path_monitor_t = null

    override fun start(onRestored: () -> Unit) {
        val monitor = nw_path_monitor_create()
        var satisfied: Boolean? = null
        nw_path_monitor_set_update_handler(monitor) { path ->
            val now = nw_path_get_status(path) == nw_path_status_satisfied
            if (now && satisfied == false) onRestored()
            satisfied = now
        }
        nw_path_monitor_set_queue(monitor, dispatch_get_main_queue())
        nw_path_monitor_start(monitor)
        this.monitor = monitor
    }
}
