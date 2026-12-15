// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.paddingFrom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import gasho.core.designsystem.GashoTheme

/**
 * 小さい見出しと入力欄（Web の `<label className="block space-y-1.5"><span className="text-xs text-muted-foreground">見出し</span>
 * <input className="w-full …" /></label>`）。
 *
 * span は label の行（16px・行の高さ 24px）の中にあるので、見出しはその行の字の下の線にそろい、入力欄はすぐ次の行に来る
 * （`space-y-1.5` の下の余白は、行の中の span には効かない）。見出しを入力欄の 6dp 上に置くと、Web より 4dp 上に出る。
 */
@Composable
fun Field(label: String, modifier: Modifier = Modifier, input: @Composable () -> Unit) {
    val measurer = rememberTextMeasurer()
    val line = GashoTheme.type.base
    val strut = remember(measurer, line) { measurer.measure("あ", line) }
    val density = LocalDensity.current
    Column(modifier) {
        Text(
            label,
            with(density) { Modifier.heightIn(min = strut.size.height.toDp()).paddingFrom(FirstBaseline, before = strut.firstBaseline.toDp()) },
            style = GashoTheme.type.xs,
            color = GashoTheme.colors.mutedForeground,
        )
        input()
    }
}
