package gasho.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * 画面で使う Tailwind CSS 4 の色。Tailwind の `oklch` の値を、数字を変えずに写す（docs/architecture.md の「色」）。
 * 使う色だけを、初めて使う回に足す。画面からは `GashoTheme.tailwind` で読む。
 */
object TailwindColors {
    val neutral100: Color = oklch(0.97, 0.0, 0.0)
    val neutral300: Color = oklch(0.87, 0.0, 0.0)
    val neutral400: Color = oklch(0.708, 0.0, 0.0)
    val neutral500: Color = oklch(0.556, 0.0, 0.0)
    val neutral700: Color = oklch(0.371, 0.0, 0.0)
    val neutral800: Color = oklch(0.269, 0.0, 0.0)
    val neutral900: Color = oklch(0.205, 0.0, 0.0)
    val neutral950: Color = oklch(0.145, 0.0, 0.0)

    val red400: Color = oklch(0.704, 0.191, 22.216)
    val red500: Color = oklch(0.637, 0.237, 25.331)
    val red600: Color = oklch(0.577, 0.245, 27.325)
    val amber100: Color = oklch(0.962, 0.059, 95.617)
    val amber200: Color = oklch(0.924, 0.12, 95.746)
    val amber500: Color = oklch(0.769, 0.188, 70.08)
    val emerald500: Color = oklch(0.696, 0.17, 162.48)
    val sky400: Color = oklch(0.746, 0.16, 232.661)

    val black: Color = Color.Black
    val white: Color = Color.White
}
