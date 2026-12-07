plugins {
    alias(libs.plugins.gasho.kmp.feature)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Claude が送った画像を、Gasho サーバーの /media/… から読んで出す。
            implementation(libs.coil.compose)
            // 入力欄の添付: 写真とビデオ、ファイルを OS の選ぶ画面で選ぶ。
            implementation(libs.filekit.dialogs.compose)
        }
        // 画面のテストで、送られた画像を Gasho サーバーから読まずに描く。
        jvmTest.dependencies {
            implementation(libs.coil.test)
        }
    }
}
