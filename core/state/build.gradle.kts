plugins {
    alias(libs.plugins.gasho.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:client"))
            api(libs.kotlinx.coroutines.core)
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
