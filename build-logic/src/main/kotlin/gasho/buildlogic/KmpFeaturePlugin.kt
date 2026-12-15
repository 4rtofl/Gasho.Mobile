// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * 機能のモジュール（feature の下）。状態と、色・文字・部品の値と、状態を描く共通の部品（core/ui）に頼り、画面のテスト（Roborazzi）を持つ。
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
                implementation(project(":core:ui"))
            }
            // 画面に出す値の計算のテスト（commonTest）も、見本のデータ（SampleWorld）を使う。
            sourceSets.getByName("commonTest").dependencies {
                implementation(project(":core:testing"))
            }
        }
    }
}
