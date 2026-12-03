plugins {
    alias(libs.plugins.gasho.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:designsystem"))
        }
        jvmMain.dependencies {
            api(libs.compose.ui.test)
            api(libs.roborazzi.compose.desktop)
        }
    }
}
