package gasho.core.testing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.RoborazziOptions
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.LayerHost
import io.github.takahirom.roborazzi.captureRoboImage
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Web の見本と同じ iPhone の大きさ（393×852、3 倍）。 */
object Phone {
    const val WIDTH_DP = 393
    const val HEIGHT_DP = 852
    const val SCALE = 3f
}

/**
 * 画面を iPhone の大きさで描き、`screenshots/<name>.png`（モジュールの中）と比べる。メニュー・ダイアログ（`Layer`）も一緒に撮る。
 * [before] は撮る前の操作（ドロワーを開く、行を長押しする）。動きは、終わるまで進めてから撮る。動きの途中を撮るときは
 * [reduceMotion] を false にし、[before] で時計を止めて進める。
 * 同じ画面の続きを撮るときは、[then] に撮る名前とその前の操作を並べる（組み立て直す時間を省く）。CI では 1 コマ描くのに
 * 0.1 秒ほどかかるので、時計を何秒も進めるときは [timeout] を延ばす。
 * 正しい画像は CI の Linux で描いたもの（docs/decisions.md）。字の縁の描き方の差だけを許す。
 */
@OptIn(ExperimentalTestApi::class)
fun capturePhoneScreen(
    name: String,
    before: ComposeUiTest.() -> Unit = {},
    reduceMotion: Boolean = true,
    then: List<Pair<String, ComposeUiTest.() -> Unit>> = emptyList(),
    timeout: Duration = 60.seconds,
    content: @Composable () -> Unit,
) {
    val width = (Phone.WIDTH_DP * Phone.SCALE).toInt()
    val height = (Phone.HEIGHT_DP * Phone.SCALE).toInt()
    runDesktopComposeUiTest(width = width, height = height, testTimeout = timeout) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(Phone.SCALE)) {
                // Web の見本は動きを止めて撮るので、ふだんは動きを減らす設定で描く（波紋・揺れが止まる）。
                GashoTheme(reduceMotion = reduceMotion) {
                    LayerHost(Modifier.fillMaxSize().background(GashoTheme.colors.background)) { content() }
                }
            }
        }
        for ((shot, step) in listOf(name to before) + then) {
            step()
            waitForIdle()
            onRoot().captureRoboImage(
                filePath = "screenshots/$shot.png",
                roborazziOptions = RoborazziOptions(
                    compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.001f),
                ),
            )
        }
    }
}
