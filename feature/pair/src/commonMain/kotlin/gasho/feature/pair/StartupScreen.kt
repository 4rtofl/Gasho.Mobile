package gasho.feature.pair

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Text

/** 登録を確かめている間と、Gasho サーバーにつながらない間の表示（Web の `App.tsx` の `Centered`）。 */
@Composable
fun StartupScreen(message: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize().background(GashoTheme.colors.background).padding(Space.s4),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = GashoTheme.type.sm,
            color = GashoTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
    }
}

/** Web の文言。 */
object StartupText {
    const val CHECKING = "読み込み中…"
    const val UNREACHABLE = "Gasho サーバーにつながりません。再試行しています…"
}
