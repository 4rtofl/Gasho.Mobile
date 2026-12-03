package gasho.core.testing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.RoborazziOptions
import gasho.core.designsystem.GashoTheme
import io.github.takahirom.roborazzi.captureRoboImage

/** Web の見本と同じ iPhone の大きさ（393×852、3 倍）。 */
object Phone {
    const val WIDTH_DP = 393
    const val HEIGHT_DP = 852
    const val SCALE = 3f
}

/**
 * 画面を iPhone の大きさで描き、`screenshots/<name>.png`（モジュールの中）と比べる。
 * 正しい画像は CI の Linux で描いたもの（docs/decisions.md）。字の縁の描き方の差だけを許す。
 */
@OptIn(ExperimentalTestApi::class)
fun capturePhoneScreen(name: String, content: @Composable () -> Unit) {
    val width = (Phone.WIDTH_DP * Phone.SCALE).toInt()
    val height = (Phone.HEIGHT_DP * Phone.SCALE).toInt()
    runDesktopComposeUiTest(width = width, height = height) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(Phone.SCALE)) {
                GashoTheme {
                    Box(Modifier.fillMaxSize().background(GashoTheme.colors.background)) { content() }
                }
            }
        }
        onRoot().captureRoboImage(
            filePath = "screenshots/$name.png",
            roborazziOptions = RoborazziOptions(
                compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.001f),
            ),
        )
    }
}
