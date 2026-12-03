package gasho.feature.pair

import gasho.core.testing.capturePhoneScreen
import kotlin.test.Test

/** 見本: 01-loading、02-unreachable。 */
class StartupScreenTest {
    @Test
    fun 読み込み中() = capturePhoneScreen("startup_checking") { StartupScreen(StartupText.CHECKING) }

    @Test
    fun Gasho_サーバーにつながらない() = capturePhoneScreen("startup_unreachable") { StartupScreen(StartupText.UNREACHABLE) }
}
