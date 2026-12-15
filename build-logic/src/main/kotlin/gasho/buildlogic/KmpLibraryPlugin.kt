// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.buildlogic

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

/**
 * Kotlin Multiplatform のモジュールの共通の設定。target は jvm（デスクトップ・テスト）、android、iosArm64・iosSimulatorArm64。
 * パッケージと Android の namespace は、モジュールの path から作る（`:core:state` → `gasho.core.state`）。
 */
class KmpLibraryPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val android = GashoPlatforms.android(this)
        pluginManager.apply("org.jetbrains.kotlin.multiplatform")
        if (android) pluginManager.apply("com.android.kotlin.multiplatform.library")
        group = "gasho"

        val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
        fun version(name: String) = libs.findVersion(name).get().requiredVersion

        extensions.configure<KotlinMultiplatformExtension> {
            jvmToolchain(21)
            jvm {
                compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
            }
            if (android) {
                (this as ExtensionAware).extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
                    namespace = gashoPackage
                    compileSdk {
                        version = release(version("android-compileSdk").toInt()) {
                            minorApiLevel = version("android-compileSdkMinor").toInt()
                        }
                    }
                    minSdk = version("android-minSdk").toInt()
                    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
                }
            }
            if (GashoPlatforms.ios(this@with)) {
                iosArm64()
                iosSimulatorArm64()
            }
            compilerOptions {
                freeCompilerArgs.add("-Xexpect-actual-classes")
            }
            sourceSets.getByName("commonTest").dependencies {
                implementation(kotlin("test"))
            }
        }

        // iOS のテストを流すシミュレーター（GashoPlatforms.iosSimulator）。
        val simulator = GashoPlatforms.iosSimulator(this)
        tasks.withType(KotlinNativeSimulatorTest::class.java).configureEach {
            device.set(simulator)
        }
    }
}

/** モジュールの path から作るパッケージの名前（`:core:state` → `gasho.core.state`）。 */
val Project.gashoPackage: String
    get() = "gasho." + path.removePrefix(":").replace(':', '.').replace('-', '_')
