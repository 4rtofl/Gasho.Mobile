plugins {
    alias(libs.plugins.gasho.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:protocol"))
            api(libs.ktor.client.core)
            implementation(libs.kotlinx.coroutines.core)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        findByName("androidMain")?.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        findByName("iosMain")?.dependencies {
            implementation(libs.ktor.client.darwin)
        }
    }
}
