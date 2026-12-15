// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide

/**
 * 「← ホーム」（Web の `views/session.tsx` の `BackLink`・`views/worktree.tsx` の `HomeLink`、`text-xs text-muted-foreground`）。
 * Web ではボタンが、まわりの文字の行に置かれ、その行の高さを取る。[modifier] で、その行の中の上下の空きを渡す（文字の並ぶ線に
 * そろえた所）。
 */
@Composable
fun BackLink(onHome: () -> Unit, modifier: Modifier = Modifier) {
    val muted = GashoTheme.colors.mutedForeground
    Row(
        modifier.tappable(onClick = onHome),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Lucide.ArrowLeft, contentDescription = null, size = 14.dp, tint = muted)
        Text("ホーム", style = GashoTheme.type.xs, color = muted)
    }
}
