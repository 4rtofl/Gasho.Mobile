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
        jvmTest.dependencies {
            implementation(project(":core:testing"))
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
