plugins {
    alias(libs.plugins.gasho.kmp.feature)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Claude が送った画像を、Gasho サーバーの /media/… から読んで出す。
            implementation(libs.coil.compose)
        }
    }
}
