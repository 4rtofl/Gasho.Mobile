// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

// GitHub Actions の Ubuntu の runner には、Maven Central が 429（要求が多すぎる）を返すことがある。CI では、Google が置いている
// Maven Central の写しを先に見て、無いものだけを Maven Central から取る（docs/decisions.md）。
pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        if (providers.environmentVariable("CI").isPresent) maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.PREFER_SETTINGS
    repositories {
        google()
        if (providers.environmentVariable("CI").isPresent) maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "gasho-mobile"

include(":core:protocol")
include(":core:client")
include(":core:state")
include(":core:designsystem")
include(":core:testing")
include(":core:ui")
include(":feature:devices")
include(":feature:files")
include(":feature:gassho")
include(":feature:graph")
include(":feature:home")
include(":feature:launch")
include(":feature:pair")
include(":feature:plugins")
include(":feature:repos")
include(":feature:session")
include(":feature:settings")
include(":feature:sidebar")
include(":feature:worktree")
include(":app:shared")
include(":app:desktop")
include(":integration")

// Android のアプリは、Android の SDK があるときだけ作る（手元の mac には SDK を入れない）。
// 判定は build-logic の GashoPlatforms.android と同じにする。
val androidOverride = providers.gradleProperty("gasho.android").orNull?.toBoolean()
val hasAndroidSdk = androidOverride ?: run {
    val fromEnv = listOf("ANDROID_HOME", "ANDROID_SDK_ROOT").mapNotNull { providers.environmentVariable(it).orNull }
    val localProperties = file("local.properties")
    val fromFile = if (localProperties.exists()) {
        java.util.Properties().apply { localProperties.inputStream().use { load(it) } }.getProperty("sdk.dir")
    } else {
        null
    }
    (fromEnv + listOfNotNull(fromFile)).any { file(it).isDirectory }
}
if (hasAndroidSdk) include(":app:android")
