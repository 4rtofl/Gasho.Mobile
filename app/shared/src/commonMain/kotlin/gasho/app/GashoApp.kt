package gasho.app

import androidx.compose.runtime.Composable
import gasho.core.designsystem.GashoTheme
import gasho.feature.pair.StartupScreen
import gasho.feature.pair.StartupText

/** アプリ全体。iOS・Android・デスクトップで同じものを出す。 */
@Composable
fun GashoApp() {
    GashoTheme {
        StartupScreen(StartupText.CHECKING)
    }
}
