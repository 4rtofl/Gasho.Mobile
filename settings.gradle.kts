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
