// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import gasho.app.GashoApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // 画面は常に暗い色なので、上と下のバーの文字を白にする。
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // 履歴の一番前から戻ったら、Android 12 からの戻るボタンと同じく、Activity を閉じずに前のアプリへ移る。
        setContent { GashoApp((application as GashoApplication).graph, leaveApp = { moveTaskToBack(true) }) }
    }
}
