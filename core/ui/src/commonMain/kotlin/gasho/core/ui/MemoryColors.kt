// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import gasho.core.designsystem.GashoTheme
import gasho.core.state.format.MemoryLevel

/** メモリの段階のメーターの色（Web の `MEMORY_LEVELS` の `color`）: 通常は青、「注意」は黄、「警告」は赤。 */
@Composable
fun MemoryLevel.meterColor(): Color = when (this) {
    MemoryLevel.Normal -> GashoTheme.chart.blue
    MemoryLevel.Caution -> GashoTheme.chart.amber
    MemoryLevel.Warning -> GashoTheme.chart.red
}

/** メモリの段階の割合の文字の色（Web の `MEMORY_LEVELS` の `text`、暗い色の値）。 */
@Composable
fun MemoryLevel.textColor(): Color = when (this) {
    MemoryLevel.Normal -> GashoTheme.colors.foreground
    MemoryLevel.Caution -> GashoTheme.tailwind.amber400
    MemoryLevel.Warning -> GashoTheme.tailwind.red400
}
