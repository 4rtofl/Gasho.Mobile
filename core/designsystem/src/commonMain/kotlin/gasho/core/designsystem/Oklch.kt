// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * CSS の `oklch(l c h / alpha)` を sRGB の色にする。Web の `index.css` の数字を変えずに写すために使う。
 * sRGB の外の色は、各成分を 0〜1 に切り詰める。
 */
fun oklch(l: Double, c: Double, h: Double, alpha: Float = 1f): Color {
    val hue = h * PI / 180
    val a = c * cos(hue)
    val b = c * sin(hue)
    val l1 = (l + 0.3963377774 * a + 0.2158037573 * b).pow(3)
    val m1 = (l - 0.1055613458 * a - 0.0638541728 * b).pow(3)
    val s1 = (l - 0.0894841775 * a - 1.2914855480 * b).pow(3)
    val red = 4.0767416621 * l1 - 3.3077115913 * m1 + 0.2309699292 * s1
    val green = -1.2684380046 * l1 + 2.6097574011 * m1 - 0.3413193965 * s1
    val blue = -0.0041960863 * l1 - 0.7034186147 * m1 + 1.7076147010 * s1
    return Color(gamma(red), gamma(green), gamma(blue), alpha)
}

private fun gamma(linear: Double): Float {
    val x = linear.coerceIn(0.0, 1.0)
    val v = if (x <= 0.0031308) 12.92 * x else 1.055 * x.pow(1 / 2.4) - 0.055
    return v.toFloat()
}
