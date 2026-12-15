// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

plugins {
    alias(libs.plugins.gasho.kmp.library)
    alias(libs.plugins.compose.compiler)
}

// 共通のコード（偽の hub）は Compose に頼らない（core/state の iOS のテストに Compose を入れないため）。
// Compose は、デスクトップだけの画面のテストの道具（jvmMain）で使う。
composeCompiler {
    targetKotlinPlatforms.set(setOf(KotlinPlatformType.jvm))
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:client"))
            // 見本のデータ（SampleWorld）は、アプリの状態（AppState）で渡す。
            api(project(":core:state"))
            api(libs.kotlinx.coroutines.core)
            // 端末の設定をテストの中に置く（MapSettings）。
            api(libs.multiplatform.settings.test)
        }
        jvmMain.dependencies {
            api(project(":core:designsystem"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            api(libs.compose.ui.test)
            api(libs.roborazzi.compose.desktop)
            implementation(libs.navigationevent.compose)
        }
    }
}
