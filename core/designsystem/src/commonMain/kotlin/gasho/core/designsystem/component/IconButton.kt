// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 絵だけのボタン。[size] の四角の真ん中に、[iconSize] の [icon] を [tint] の色で描く。読み上げでは [label] と読む
 * （Web の `aria-label`）。押せる範囲は、見た目のまま [tappable] で広げる。
 * Web のサイドバーの見出しの右のボタン（`SECTION_BUTTON`: 24dp の中に 16dp の絵）などに使う。
 */
@Composable
fun IconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    iconSize: Dp = 16.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .size(size)
            .tappable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, size = iconSize, tint = tint)
    }
}
