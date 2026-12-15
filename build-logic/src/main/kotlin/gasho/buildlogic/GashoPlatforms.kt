// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.buildlogic

import org.gradle.api.Project
import org.gradle.api.provider.Provider
import java.util.Properties

/**
 * どの target を作るか。Android の SDK と Xcode が無い所（手元の mac）では、その target を作らない。
 * `-Pgasho.android=true|false`・`-Pgasho.ios=true|false` で決めることもできる。
 */
object GashoPlatforms {
    fun android(project: Project): Boolean = project.rootProject.cached("gasho.android") {
        val root = project.rootProject
        val fromEnv = listOf("ANDROID_HOME", "ANDROID_SDK_ROOT").mapNotNull { root.providers.environmentVariable(it).orNull }
        val localProperties = root.file("local.properties")
        val fromFile = if (localProperties.exists()) {
            Properties().apply { localProperties.inputStream().use { load(it) } }.getProperty("sdk.dir")
        } else {
            null
        }
        (fromEnv + listOfNotNull(fromFile)).any { root.file(it).isDirectory }
    }

    fun ios(project: Project): Boolean = project.rootProject.cached("gasho.ios") {
        val isMac = System.getProperty("os.name").startsWith("Mac")
        isMac && project.rootProject.providers.exec {
            commandLine("xcrun", "--sdk", "iphonesimulator", "--show-sdk-path")
            isIgnoreExitValue = true
        }.result.get().exitValue == 0
    }

    /** iOS のテストを流すシミュレーターの機種。CI の macos-26 にある機種を既定にし、`-Pgasho.ios.simulator` で変えられる。 */
    fun iosSimulator(project: Project): Provider<String> =
        project.providers.gradleProperty("gasho.ios.simulator").orElse("iPhone 17")

    private fun Project.cached(name: String, detect: () -> Boolean): Boolean {
        providers.gradleProperty(name).orNull?.let { return it.toBoolean() }
        val key = "$name.detected"
        val extra = extensions.extraProperties
        if (!extra.has(key)) extra.set(key, detect())
        return extra.get(key) as Boolean
    }
}
