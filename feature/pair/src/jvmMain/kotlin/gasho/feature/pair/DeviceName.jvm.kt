// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.pair

actual fun guessDeviceName(): String {
    val os = System.getProperty("os.name").orEmpty()
    return when {
        os.startsWith("Mac") -> "Mac"
        os.startsWith("Windows") -> "Windows"
        os.startsWith("Linux") -> "Linux"
        else -> os.ifEmpty { "デスクトップ" }
    }
}
