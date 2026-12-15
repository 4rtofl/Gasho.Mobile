// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.testing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.RoborazziOptions
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.LayerHost
import io.github.takahirom.roborazzi.captureRoboImage

/** 画面を描く大きさ（dp）と密度。Web の見本と同じにする。 */
enum class Screen(val widthDp: Int, val heightDp: Int, val scale: Float) {
    /** iPhone（393×852、3 倍）。 */
    Phone(393, 852, 3f),

    /** iPad の縦（820×1180、2 倍。幅の広い形の見本 `-ipad`）。 */
    Tablet(820, 1180, 2f),

    /** iPad の横（1180×820、2 倍。`-ipad-land`）。 */
    TabletLand(1180, 820, 2f),
}

/**
 * 画面を [screen] の大きさ（ふだんは iPhone）で描き、`screenshots/<name>.png`（モジュールの中）と比べる。メニュー・ダイアログ（`Layer`）も一緒に撮る。
 * [before] は撮る前の操作（ドロワーを開く、行を長押しする）。動きは、終わるまで進めてから撮る。動きの途中を撮るときは
 * [reduceMotion] を false にし、[before] で時計を止めて進める。
 * 同じ画面の続きを撮るときは、[then] に撮る名前とその前の操作を並べる（組み立て直す時間を省く。CI では 1 コマ描くのに
 * 0.1 秒ほどかかる）。
 * 正しい画像は CI の Linux で描いたもの（docs/decisions.md）。字の縁の描き方の差だけを許す。
 */
@OptIn(ExperimentalTestApi::class)
fun capturePhoneScreen(
    name: String,
    before: ComposeUiTest.() -> Unit = {},
    reduceMotion: Boolean = true,
    then: List<Pair<String, ComposeUiTest.() -> Unit>> = emptyList(),
    screen: Screen = Screen.Phone,
    content: @Composable () -> Unit,
) {
    val width = (screen.widthDp * screen.scale).toInt()
    val height = (screen.heightDp * screen.scale).toInt()
    runDesktopComposeUiTest(width = width, height = height) {
        setContent {
            CompositionLocalProvider(LocalDensity provides Density(screen.scale)) {
                // Web の見本は動きを止めて撮るので、ふだんは動きを減らす設定で描く（波紋・揺れが止まる）。
                GashoTheme(reduceMotion = reduceMotion) {
                    LayerHost(Modifier.fillMaxSize().background(GashoTheme.colors.background)) { content() }
                }
            }
        }
        for ((shot, step) in listOf(name to before) + then) {
            step()
            waitForIdle()
            // 欄の字を選んでいると、指で操作したあとは選んだ所の両端のつまみが別の root（Popup）に出るので、アプリの画面の root を撮る。
            onAllNodes(isRoot()).onFirst().captureRoboImage(
                filePath = "screenshots/$shot.png",
                roborazziOptions = RoborazziOptions(
                    compareOptions = RoborazziOptions.CompareOptions(changeThreshold = 0.001f),
                ),
            )
        }
    }
}
