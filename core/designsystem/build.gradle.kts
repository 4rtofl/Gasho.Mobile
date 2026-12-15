// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

plugins {
    alias(libs.plugins.gasho.kmp.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // メニュー・ダイアログを、戻る操作（iOS の左端からのスワイプ・Android の戻る）で閉じる。
            implementation(libs.navigationevent.compose)
            // Claude とあなたの発言の Markdown を GFM で読む（描くのはこのモジュールの Markdown.kt）。
            implementation(libs.jetbrains.markdown)
        }
    }
}
