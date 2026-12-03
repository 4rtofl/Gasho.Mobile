package gasho.app

import androidx.compose.runtime.Composable
import gasho.core.designsystem.GashoTheme
import gasho.feature.pair.LoadingScreen

/** アプリ全体。iOS・Android・デスクトップで同じものを出す。 */
@Composable
fun GashoApp() {
    GashoTheme {
        LoadingScreen()
    }
}
