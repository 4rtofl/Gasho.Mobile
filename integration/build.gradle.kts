// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

plugins {
    alias(libs.plugins.kotlin.jvm)
}

// 公開済みの gasho-hub と gasho-daemon を相手にするテスト（docs/architecture.md）。手元で、
// `./gradlew :integration:test -Pgasho.integration=true` で流す。GitHub Packages を読むトークン（~/.npmrc）が要るので、CI では流さない。

/** 相手にする版（Gasho.Web の E2E の PINNED_VERSIONS と同じ）。 */
val gashoPackages = mapOf("@4rtofl/gasho-hub" to "0.28.1", "@4rtofl/gasho-daemon" to "0.41.0")

val integration = providers.gradleProperty("gasho.integration").map { it.toBoolean() }.getOrElse(false)

kotlin {
    jvmToolchain(21)
}

dependencies {
    testImplementation(project(":core:state"))
    testImplementation(kotlin("test"))
}

/** npm で、パッケージを 1 つずつ別のフォルダーに入れる。入れ終えてから名前を変えるので、途中で失敗したものは残らない。 */
abstract class InstallGasho @Inject constructor(private val exec: ExecOperations) : DefaultTask() {
    @get:Input
    abstract val packages: MapProperty<String, String>

    @get:OutputDirectory
    abstract val into: DirectoryProperty

    @TaskAction
    fun install() {
        for ((name, version) in packages.get()) {
            val dir = into.get().asFile.resolve("${name.substringAfter('/')}-$version")
            if (dir.resolve("node_modules/$name/package.json").exists()) continue
            val making = File("${dir.path}.making")
            making.deleteRecursively()
            making.mkdirs()
            making.resolve("package.json").writeText("""{"private":true,"dependencies":{"$name":"$version"}}""" + "\n")
            logger.lifecycle("$name@$version を入れます")
            exec.exec {
                workingDir = making
                commandLine("npm", "install", "--prefix", making.path, "--no-audit", "--no-fund", "--loglevel", "error")
            }
            dir.deleteRecursively()
            check(making.renameTo(dir)) { "$making を $dir にできませんでした" }
        }
    }
}

val installGasho = tasks.register<InstallGasho>("installGasho") {
    description = "公開済みの gasho-hub と gasho-daemon を npm で入れる（~/.npmrc の GitHub Packages の設定を使う）"
    packages.set(gashoPackages)
    into.set(layout.buildDirectory.dir("gasho"))
}

tasks.test {
    useJUnitPlatform()
    // -Pgasho.integration=true のときだけ流す。流すときは、毎回 gasho-hub と gasho-daemon を起動し直す。
    val run = integration
    onlyIf { run }
    if (run) dependsOn(installGasho)
    outputs.upToDateWhen { false }
    val gasho = layout.buildDirectory.dir("gasho").get().asFile
    for ((name, version) in gashoPackages) {
        val app = name.substringAfter("gasho-")
        systemProperty("gasho.integration.$app", gasho.resolve("${name.substringAfter('/')}-$version/node_modules/$name/lib/cli.js").path)
        systemProperty("gasho.integration.$app.version", version)
    }
    systemProperty("gasho.integration.tmp", layout.buildDirectory.dir("g").get().asFile.path)
    testLogging { showStandardStreams = true }
}
