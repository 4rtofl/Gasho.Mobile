// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.isDesktop
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.IconButton
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.icon.Lucide

/**
 * 画面の上のお知らせの帯（Web の `App.tsx` の `notice`。worktree を削除したときの注意など、出した画面が無くなったあとに
 * 伝えること）。`border-b border-amber-500/30 bg-amber-500/10 px-3 py-2 text-xs`、字は `amber-200`。
 * 右の × で [onClose] を呼ぶ。読み上げでは、出たときに読む（`role="status"`）。
 */
@Composable
internal fun NoticeBanner(text: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val amber = GashoTheme.tailwind.amber500
    Row(
        modifier
            .fillMaxWidth()
            .background(amber.copy(alpha = 0.1f))
            .drawBehind {
                val y = size.height - 0.5.dp.toPx()
                drawLine(amber.copy(alpha = 0.3f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            // `px-3 md:px-4`
            .padding(horizontal = if (isDesktop()) Space.s4 else Space.s3).padding(top = Space.s2, bottom = Space.s2 + 1.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = GashoTheme.type.xs,
            color = GashoTheme.tailwind.amber200,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        IconButton(icon = Lucide.X, label = "閉じる", onClick = onClose, tint = GashoTheme.tailwind.amber100, size = 24.dp, iconSize = 14.dp)
    }
}
