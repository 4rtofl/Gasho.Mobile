plugins {
    `kotlin-dsl`
}

dependencies {
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    compileOnly(libs.compose.compiler.gradlePlugin)
    compileOnly(libs.roborazzi.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("kmpLibrary") {
            id = "gasho.kmp.library"
            implementationClass = "gasho.buildlogic.KmpLibraryPlugin"
        }
        register("kmpCompose") {
            id = "gasho.kmp.compose"
            implementationClass = "gasho.buildlogic.KmpComposePlugin"
        }
        register("kmpFeature") {
            id = "gasho.kmp.feature"
            implementationClass = "gasho.buildlogic.KmpFeaturePlugin"
        }
    }
}
