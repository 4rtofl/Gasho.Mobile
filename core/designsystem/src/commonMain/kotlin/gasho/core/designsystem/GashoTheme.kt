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
}

/** アプリ全体を包む。Web と同じく、常に暗い色にする。 */
@Composable
fun GashoTheme(content: @Composable () -> Unit) {
    val sans = genInterfaceJp()
    val typography = remember(sans) { GashoTypography(sans) }
    CompositionLocalProvider(
        LocalGashoColors provides DarkColors,
        LocalGashoTypography provides typography,
        content = content,
    )
}
