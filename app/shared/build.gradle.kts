import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.gasho.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:designsystem"))
            implementation(project(":core:state"))
            implementation(project(":feature:pair"))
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
