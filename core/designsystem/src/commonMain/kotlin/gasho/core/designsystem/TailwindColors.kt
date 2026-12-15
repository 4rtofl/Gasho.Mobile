// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * 画面で使う Tailwind CSS 4 の色。Tailwind の `oklch` の値を、数字を変えずに写す（docs/architecture.md の「色」）。
 * 使う色だけを、初めて使う回に足す。画面からは `GashoTheme.tailwind` で読む。
 */
object TailwindColors {
    val neutral50: Color = oklch(0.985, 0.0, 0.0)
    val neutral100: Color = oklch(0.97, 0.0, 0.0)
    val neutral200: Color = oklch(0.922, 0.0, 0.0)
    val neutral300: Color = oklch(0.87, 0.0, 0.0)
    val neutral400: Color = oklch(0.708, 0.0, 0.0)
    val neutral500: Color = oklch(0.556, 0.0, 0.0)
    val neutral600: Color = oklch(0.439, 0.0, 0.0)
    val neutral700: Color = oklch(0.371, 0.0, 0.0)
    val neutral800: Color = oklch(0.269, 0.0, 0.0)
    val neutral900: Color = oklch(0.205, 0.0, 0.0)
    val neutral950: Color = oklch(0.145, 0.0, 0.0)

    val red300: Color = oklch(0.808, 0.114, 19.571)
    val red400: Color = oklch(0.704, 0.191, 22.216)
    val red500: Color = oklch(0.637, 0.237, 25.331)
    val red600: Color = oklch(0.577, 0.245, 27.325)
    val amber50: Color = oklch(0.987, 0.022, 95.277)
    val amber100: Color = oklch(0.962, 0.059, 95.617)
    val amber200: Color = oklch(0.924, 0.12, 95.746)
    val amber300: Color = oklch(0.879, 0.169, 91.605)
    val amber400: Color = oklch(0.828, 0.189, 84.429)
    val amber500: Color = oklch(0.769, 0.188, 70.08)
    val emerald300: Color = oklch(0.845, 0.143, 164.978)
    val emerald400: Color = oklch(0.765, 0.177, 163.223)
    val emerald500: Color = oklch(0.696, 0.17, 162.48)
    val emerald950: Color = oklch(0.262, 0.051, 172.552)
    val violet200: Color = oklch(0.894, 0.057, 293.283)
    val violet300: Color = oklch(0.811, 0.111, 293.571)
    val violet400: Color = oklch(0.702, 0.183, 293.541)
    val violet500: Color = oklch(0.606, 0.25, 292.717)
    val rose400: Color = oklch(0.712, 0.194, 13.428)
    val rose500: Color = oklch(0.645, 0.246, 16.439)
    val cyan200: Color = oklch(0.917, 0.08, 205.041)
    val cyan300: Color = oklch(0.865, 0.127, 207.078)
    val cyan500: Color = oklch(0.715, 0.143, 215.221)
    val sky300: Color = oklch(0.828, 0.111, 230.318)
    val sky400: Color = oklch(0.746, 0.16, 232.661)
    val sky500: Color = oklch(0.685, 0.169, 237.323)
    val blue300: Color = oklch(0.809, 0.105, 251.813)
    val blue500: Color = oklch(0.623, 0.214, 259.815)
    val blue700: Color = oklch(0.488, 0.243, 264.376)
    val blue900: Color = oklch(0.379, 0.146, 265.522)

    val black: Color = Color.Black
    val white: Color = Color.White
}
