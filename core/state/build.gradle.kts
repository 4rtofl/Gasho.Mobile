plugins {
    alias(libs.plugins.gasho.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:client"))
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(project(":core:testing"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
