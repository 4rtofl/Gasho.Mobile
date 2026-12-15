// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

plugins {
    alias(libs.plugins.gasho.kmp.compose)
}

// core/state の値（状態の点の見え方、セッションの状態、メモリの段階、今の時刻）を、core/designsystem の色と部品で描く。
// 2 つ以上の機能（feature/*）で使うものだけを置く（docs/architecture.md）。
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:state"))
            api(project(":core:designsystem"))
        }
    }
}
