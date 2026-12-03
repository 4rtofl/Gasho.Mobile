package gasho.app

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/** iOS のアプリ（app/ios の Swift）が出す画面。 */
fun MainViewController(): UIViewController = ComposeUIViewController { GashoApp() }
