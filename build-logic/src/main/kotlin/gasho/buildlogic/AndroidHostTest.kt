// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.buildlogic

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * Android の host test（`androidHostTest`。Robolectric で Android の部品を JVM の上で動かすテスト）を足す。
 * Android の target を作らない所（手元の mac）では何もしない。理由は docs/decisions.md の「Android の端末の保存先のテスト」。
 */
fun Project.gashoAndroidHostTest() {
    if (!GashoPlatforms.android(this)) return
    val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
    fun lib(name: String) = libs.findLibrary(name).get()

    extensions.configure<KotlinMultiplatformExtension> {
        (this as ExtensionAware).extensions.configure<KotlinMultiplatformAndroidLibraryTarget>("android") {
            withHostTest { isIncludeAndroidResources = true }
        }
        sourceSets.matching { it.name == "androidHostTest" }.configureEach {
            dependencies {
                implementation(lib("robolectric"))
                implementation(lib("junit"))
            }
        }
    }
    // Robolectric は、テストを流すときに Android の部品（android-all-instrumented）を Maven Central から取る。
    // CI では、Gradle と同じく Google が置いている写しから取る（Maven Central が GitHub Actions に 429 を返すため）。
    val ci = providers.environmentVariable("CI").isPresent
    tasks.withType<Test>().configureEach {
        if (ci) systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/")
    }
}
