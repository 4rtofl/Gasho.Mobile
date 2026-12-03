import gasho.buildlogic.gashoAndroidHostTest

plugins {
    alias(libs.plugins.gasho.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

// Android Keystore に置いた登録を読み直すテスト（src/androidHostTest、Robolectric）。
gashoAndroidHostTest()

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core:protocol"))
            api(libs.ktor.client.core)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.ktor.client.mock)
            implementation(libs.ktor.server.cio)
            implementation(libs.ktor.server.websockets)
            implementation(libs.kotlinx.coroutines.test)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        // androidMain と iosMain は、その target を作るときだけある（build-logic の GashoPlatforms）。
        // build script を読む時点ではまだ無いので、できたときに足す。
        matching { it.name == "androidMain" }.configureEach {
            dependencies { implementation(libs.ktor.client.okhttp) }
        }
        matching { it.name == "iosMain" }.configureEach {
            dependencies {
                implementation(libs.ktor.client.darwin)
                implementation(libs.multiplatform.settings)
            }
        }
    }
}
