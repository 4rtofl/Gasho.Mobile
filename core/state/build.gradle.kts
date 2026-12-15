// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

plugins {
    alias(libs.plugins.gasho.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:client"))
            api(libs.kotlinx.coroutines.core)
            // 時刻の書き方（「昨日」は手元の暦の日付で数える）と、日本時間の日付。
            api(libs.kotlinx.datetime)
            // 端末の設定（DevicePrefs）。端末ごとの置き場所は、アプリの入り口が渡す。
            api(libs.multiplatform.settings)
        }
        commonTest.dependencies {
            implementation(project(":core:testing"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.multiplatform.settings.test)
        }
    }
}
