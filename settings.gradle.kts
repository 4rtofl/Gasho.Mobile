pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.PREFER_SETTINGS
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "gasho-mobile"

include(":core:protocol")
include(":core:client")
include(":core:state")
include(":core:designsystem")
include(":core:testing")
include(":feature:pair")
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
