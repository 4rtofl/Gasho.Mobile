// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.Space

/**
 * 箇条書きの 1 項目（Web の `list-disc pl-4`）。中身を 16dp 右に寄せ、その左に点を置く。
 * 点の大きさと位置は、Web の見本（`text-xs` の項目）で Chrome が描いた点を測った値。点は 1 行目（[style] の行の高さ）の真ん中に置く。
 */
@Composable
fun BulletItem(style: TextStyle, color: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val firstLine = with(LocalDensity.current) { style.lineHeight.toDp() }
    Row(modifier) {
        Box(Modifier.width(Space.s4).height(firstLine), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.padding(start = 0.5.dp).size(13.dp / 3).background(color, CircleShape))
        }
        content()
    }
}
