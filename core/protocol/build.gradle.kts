// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

plugins {
    alias(libs.plugins.gasho.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.serialization.json)
        }
    }
}

// 型のずれのテスト（ReferenceProtocolTest）は、参照用に置いた元の index.ts を読む。差し替えたら流し直す。
tasks.withType<Test>().configureEach {
    inputs.file("reference/index.ts").withPathSensitivity(PathSensitivity.RELATIVE)
}
