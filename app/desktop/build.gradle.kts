// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":app:shared"))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
}

// 手元で画面を確かめるためのもの。配らない。
compose.desktop {
    application {
        mainClass = "gasho.app.desktop.MainKt"
    }
}
