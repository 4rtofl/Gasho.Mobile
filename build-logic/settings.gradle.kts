// CI では Google が置いている Maven Central の写しを先に見る（../settings.gradle.kts と同じ）。
dependencyResolutionManagement {
    repositories {
        google()
        if (providers.environmentVariable("CI").isPresent) maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
