// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.component.MorphingIcon
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide

/**
 * セッションのヘッダーを出し入れするボタン（Web の `components/session-header-toggle.tsx`。`size-8 rounded-lg
 * text-muted-foreground`）。スマホでは上のバーの右端に、幅の広い形ではタブの行の右端に出す。
 */
@Composable
fun SessionHeaderToggle(shown: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val label = if (shown) "ヘッダーを隠す" else "ヘッダーを表示"
    Box(
        modifier
            .size(32.dp)
            .clip(RoundedCornerShape(Radius.lg))
            .tappable(onClick = onToggle)
            .semantics {
                contentDescription = label
                stateDescription = if (shown) "表示中" else "非表示"
            },
        contentAlignment = Alignment.Center,
    ) {
        MorphingIcon(Lucide.PanelTopClose, Lucide.PanelTopOpen, active = !shown, tint = GashoTheme.colors.mutedForeground)
    }
}
