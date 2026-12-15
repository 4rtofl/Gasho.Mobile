// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.StatusDot
import gasho.core.designsystem.component.UnreadBell
import gasho.core.state.worktree.DotColor
import gasho.core.state.worktree.StatusDotLook

/** 状態の点か、読んでいない通知のベル（Web の `StatusDot`）。見え方は `core/state` の `statusDotLook` で決める。 */
@Composable
fun StatusDotView(look: StatusDotLook, modifier: Modifier = Modifier) {
    when (look) {
        StatusDotLook.Bell -> UnreadBell(modifier)
        is StatusDotLook.Circle -> StatusDot(look.color?.let { dotColor(it) }, look.ping, modifier)
    }
}

/** 点の色の名前（`core/state` の [DotColor]）を、同じ名前の Tailwind の色にする。 */
@Composable
fun dotColor(color: DotColor): Color {
    val tw = GashoTheme.tailwind
    return when (color) {
        DotColor.Amber500 -> tw.amber500
        DotColor.Emerald500 -> tw.emerald500
        DotColor.Neutral500 -> tw.neutral500
        DotColor.Neutral700 -> tw.neutral700
    }
}
