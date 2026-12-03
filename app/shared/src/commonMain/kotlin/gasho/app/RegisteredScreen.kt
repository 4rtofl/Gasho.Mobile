package gasho.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Text
import gasho.core.state.AppState

/**
 * 登録したあとの仮の表示。アプリの枠（上のバー・ドロワー）を作る回 2 で置き換える（docs/screens.md）。
 * 登録した端末の名前と、つないでいる working server の数を出す。
 */
@Composable
internal fun RegisteredScreen(state: AppState) {
    val machines = state.machines.count { it.connected }
    val text = buildString {
        append(state.me?.name ?: "この端末")
        append(" として登録しました。")
        if (state.synced) append("\nworking server $machines 台につながっています。")
    }
    Box(
        Modifier.fillMaxSize().background(GashoTheme.colors.background).windowInsetsPadding(WindowInsets.safeDrawing).padding(Space.s4),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground, textAlign = TextAlign.Center)
    }
}
