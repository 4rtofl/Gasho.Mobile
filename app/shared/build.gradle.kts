// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.gasho.kmp.compose)
    // アプリの枠（frame/）の画面のテスト。画像は screenshots/ に置く。
    alias(libs.plugins.roborazzi)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:designsystem"))
            implementation(project(":core:state"))
            implementation(project(":core:ui"))
            implementation(project(":feature:devices"))
            implementation(project(":feature:files"))
            implementation(project(":feature:gassho"))
            implementation(project(":feature:graph"))
            implementation(project(":feature:pair"))
            implementation(project(":feature:home"))
            implementation(project(":feature:sidebar"))
            implementation(project(":feature:session"))
            implementation(project(":feature:launch"))
            implementation(project(":feature:repos"))
            implementation(project(":feature:worktree"))
            implementation(project(":feature:settings"))
            implementation(project(":feature:plugins"))
            // セッションの会話の、Claude が送った画像を Gasho サーバーから読む（登録の Cookie を付ける）。
            implementation(libs.coil.compose)
            implementation(libs.coil.network.ktor)
            implementation(libs.lifecycle.runtime.compose)
            implementation(libs.navigationevent.compose)
        }
        jvmMain.dependencies {
            implementation(libs.kotlinx.coroutines.swing)
        }
        // androidMain は、その target を作るときだけある（build-logic の GashoPlatforms）。
        matching { it.name == "androidMain" }.configureEach {
            // 送られたファイルを共有シートに渡す（FileProvider）。
            dependencies { implementation(libs.androidx.core) }
        }
        jvmTest.dependencies {
            implementation(project(":core:testing"))
            // 送られたファイルを取って共有シートに渡すテストで、Gasho サーバーの答えを作る。
            implementation(libs.ktor.client.mock)
        }
    }
    // iOS のアプリ（app/ios）が読み込む framework。
    targets.withType<KotlinNativeTarget>().configureEach {
        binaries.framework {
            baseName = "GashoShared"
            isStatic = true
        }
    }
}

// Compose の画面のテスト（v2 の runDesktopComposeUiTest）は、kotlinx-coroutines-test の既定の上限（1 分）で動く。
// 合掌の画面のテストは、CI の Linux で時計を 5 秒進める（1 コマ描くのに 0.1 秒ほどかかる）ので、上限を延ばす。
tasks.withType<Test>().configureEach {
    systemProperty("kotlinx.coroutines.test.default_timeout", "3m")
}
