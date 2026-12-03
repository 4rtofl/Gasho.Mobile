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
