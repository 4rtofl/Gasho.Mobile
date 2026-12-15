// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember

/** 画面の色と文字。画面はここから値を取る（`GashoTheme.colors.background` など）。 */
object GashoTheme {
    val colors: GashoColors
        @Composable @ReadOnlyComposable get() = LocalGashoColors.current

    val type: GashoTypography
        @Composable @ReadOnlyComposable get() = LocalGashoTypography.current

    /** Tailwind の色（`red-400` など）。 */
    val tailwind: TailwindColors get() = TailwindColors

    /** Web がグラフとメーターに 16 進で書いている色（`CHART_BLUE` など）。 */
    val chart: ChartColors get() = ChartColors

    /** 端末の「動きを減らす」設定が入っているか（[platformReduceMotion]）。 */
    val reduceMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReduceMotion.current
}

/**
 * アプリ全体を包む。Web と同じく、常に暗い色にする。
 * [reduceMotion] は端末の「動きを減らす」設定。画面のテストは、Web の見本（動きを止めて撮った）と同じにするため true で描く。
 */
@Composable
fun GashoTheme(reduceMotion: Boolean = platformReduceMotion(), content: @Composable () -> Unit) {
    val sans = genInterfaceJp()
    val typography = remember(sans) { GashoTypography(sans) }
    CompositionLocalProvider(
        LocalGashoColors provides DarkColors,
        LocalGashoTypography provides typography,
        LocalReduceMotion provides reduceMotion,
        content = content,
    )
}
