package gasho.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * 機能のモジュール（feature の下）。状態と、色・文字・部品の値に頼り、画面のテスト（Roborazzi）を持つ。
 * 画面のテストの画像は、モジュールの screenshots/ に置く（正しい画像は CI の Linux で描いたもの）。
 */
class KmpFeaturePlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("gasho.kmp.compose")
        pluginManager.apply("io.github.takahirom.roborazzi")

        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.getByName("commonMain").dependencies {
                implementation(project(":core:state"))
                implementation(project(":core:designsystem"))
            }
            sourceSets.getByName("jvmTest").dependencies {
                implementation(project(":core:testing"))
            }
        }
    }
}
