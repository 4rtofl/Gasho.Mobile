// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.pair

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Text

/** 登録を確かめている間の表示（Web の `App.tsx` の `<Centered>読み込み中…</Centered>`）。 */
@Composable
fun LoadingScreen(modifier: Modifier = Modifier) {
    Centered(modifier) { Message(PairText.CHECKING) }
}

/**
 * Gasho サーバーにつながらない間の表示（Web の `<Centered>`）。そのあいだも 5 秒ごとに試し直す。
 * Web に無い「接続先を変える」を足した。押すと [onChangeServer] を呼び、登録の画面で別の URL を入れられる。
 */
@Composable
fun UnreachableScreen(onChangeServer: () -> Unit, modifier: Modifier = Modifier) {
    Centered(modifier) {
        Message(PairText.UNREACHABLE)
        Button(PairText.CHANGE_SERVER, onClick = onChangeServer, kind = ButtonKind.Secondary)
    }
}

/** 画面の真ん中に縦に並べる（Web の `flex min-h-dvh items-center justify-center p-4`）。 */
@Composable
private fun Centered(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GashoTheme.colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(Space.s4),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.s4),
            content = content,
        )
    }
}

/** `text-sm text-muted-foreground`。 */
@Composable
private fun Message(text: String) {
    Text(text = text, style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground, textAlign = TextAlign.Center)
}
