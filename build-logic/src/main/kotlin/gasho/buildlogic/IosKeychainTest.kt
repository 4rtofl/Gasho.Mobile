// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.buildlogic

import org.gradle.api.Project
import org.gradle.api.tasks.Exec
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTargetWithSimulatorTests
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

/**
 * iOS のシミュレーターのテストで、本物の Keychain を使えるようにする。
 * Kotlin/Native は、シミュレーターを起動せずにテストを流す（`simctl spawn --standalone`）ので、Keychain が無く -25291 で失敗する。
 * そこで、シミュレーターを起動してからその中で流し、テストの実行ファイルには Keychain を使う権限（[entitlements]）を埋める。
 * Xcode がシミュレーター向けのアプリに権限を埋めるのと同じやり方（multiplatform-settings の keychain-tests と同じ。KT-61470）。
 * iOS の target を作らない所（Xcode の無い mac）では何もしない。
 */
fun Project.gashoIosKeychainTest(entitlements: Any) {
    if (!GashoPlatforms.ios(this)) return
    val entitlementsPath = file(entitlements).absolutePath
    extensions.configure<KotlinMultiplatformExtension> {
        targets.withType<KotlinNativeTargetWithSimulatorTests>().configureEach {
            testRuns.configureEach {
                executionSource.binary.linkerOpts("-sectcreate", "__TEXT", "__entitlements", entitlementsPath)
            }
        }
    }
    // 起動していなければ起動し、使えるようになるまで待つ。起動したシミュレーターは、テストのあとも動かしたままにする。
    val simulator = GashoPlatforms.iosSimulator(this)
    val boot = tasks.register<Exec>("bootIosSimulator") {
        description = "テストを流す iOS のシミュレーターを起動する"
        commandLine("xcrun", "simctl", "bootstatus", simulator.get(), "-b")
    }
    tasks.withType<KotlinNativeSimulatorTest>().configureEach {
        dependsOn(boot)
        standalone.set(false)
        device.set("booted")
    }
}
