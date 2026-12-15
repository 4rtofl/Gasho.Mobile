// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * 画面の色。Web は常に暗い色なので、`apps/web/src/index.css` の `.dark` の値を写す（名前も同じ）。
 * 機能の画面（feature の下のモジュール）は、ここの色だけを使う。
 */
@Immutable
class GashoColors(
    val background: Color,
    val foreground: Color,
    val card: Color,
    val cardForeground: Color,
    val popover: Color,
    val popoverForeground: Color,
    val primary: Color,
    val primaryForeground: Color,
    val secondary: Color,
    val secondaryForeground: Color,
    val muted: Color,
    val mutedForeground: Color,
    val accent: Color,
    val accentForeground: Color,
    val destructive: Color,
    val border: Color,
    val input: Color,
    val ring: Color,
    val chart1: Color,
    val chart2: Color,
    val chart3: Color,
    val chart4: Color,
    val chart5: Color,
    val sidebar: Color,
    val sidebarForeground: Color,
    val sidebarPrimary: Color,
    val sidebarPrimaryForeground: Color,
    val sidebarAccent: Color,
    val sidebarAccentForeground: Color,
    val sidebarBorder: Color,
    val sidebarRing: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceHover: Color,
    val borderHover: Color,
)

/** `index.css` の `.dark`。 */
val DarkColors = GashoColors(
    background = oklch(0.145, 0.0, 0.0),
    foreground = oklch(0.985, 0.0, 0.0),
    card = oklch(0.205, 0.0, 0.0),
    cardForeground = oklch(0.985, 0.0, 0.0),
    popover = oklch(0.205, 0.0, 0.0),
    popoverForeground = oklch(0.985, 0.0, 0.0),
    primary = oklch(0.922, 0.0, 0.0),
    primaryForeground = oklch(0.205, 0.0, 0.0),
    secondary = oklch(0.269, 0.0, 0.0),
    secondaryForeground = oklch(0.985, 0.0, 0.0),
    muted = oklch(0.269, 0.0, 0.0),
    mutedForeground = oklch(0.708, 0.0, 0.0),
    accent = oklch(0.269, 0.0, 0.0),
    accentForeground = oklch(0.985, 0.0, 0.0),
    destructive = oklch(0.704, 0.191, 22.216),
    border = oklch(1.0, 0.0, 0.0, alpha = 0.10f),
    input = oklch(1.0, 0.0, 0.0, alpha = 0.15f),
    ring = oklch(0.556, 0.0, 0.0),
    chart1 = oklch(0.87, 0.0, 0.0),
    chart2 = oklch(0.556, 0.0, 0.0),
    chart3 = oklch(0.439, 0.0, 0.0),
    chart4 = oklch(0.371, 0.0, 0.0),
    chart5 = oklch(0.269, 0.0, 0.0),
    sidebar = oklch(0.205, 0.0, 0.0),
    sidebarForeground = oklch(0.985, 0.0, 0.0),
    sidebarPrimary = oklch(0.488, 0.243, 264.376),
    sidebarPrimaryForeground = oklch(0.985, 0.0, 0.0),
    sidebarAccent = oklch(0.269, 0.0, 0.0),
    sidebarAccentForeground = oklch(0.985, 0.0, 0.0),
    sidebarBorder = oklch(1.0, 0.0, 0.0, alpha = 0.10f),
    sidebarRing = oklch(0.556, 0.0, 0.0),
    surface = oklch(0.18, 0.0, 0.0),
    surfaceRaised = oklch(0.22, 0.0, 0.0),
    surfaceHover = oklch(0.26, 0.0, 0.0),
    borderHover = oklch(1.0, 0.0, 0.0, alpha = 0.22f),
)

internal val LocalGashoColors = staticCompositionLocalOf { DarkColors }
