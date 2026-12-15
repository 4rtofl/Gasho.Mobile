// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

plugins {
    alias(libs.plugins.gasho.kmp.feature)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // SVG のファイルを画像として出す（Compose の resources の SVG は Android で読めない）。
            implementation(libs.coil.compose)
            implementation(libs.coil.svg)
        }
    }
}
