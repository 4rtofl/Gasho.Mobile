// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.medium

/**
 * 枠で囲んだ、1 つを選ぶ選択肢（Web の `<label>` に `<input type="radio" class="accent-primary">` を入れたもの。`flex items-start
 * gap-2.5 rounded-lg border border-border px-3 py-2`。選んでいれば `border-primary/70 bg-primary/[0.06]`、選べなければ薄くする）。
 * 左に丸い印を置き、右に [content]（名前と、その下の説明）を置く。行のどこを押しても選ぶ。
 */
@Composable
fun RadioOption(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Row(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape)
            .then(if (selected) Modifier.background(colors.primary.copy(alpha = 0.06f)) else Modifier)
            .cssBorder(if (selected) colors.primary.copy(alpha = 0.7f) else colors.border, shape)
            .semantics { this.selected = selected }
            .tappable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = Space.s3, vertical = Space.s2),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RadioMark(selected, Modifier.padding(top = 3.dp))
        content()
    }
}

/** [RadioOption] の右に置く、名前と説明（`text-sm font-medium` と `text-xs text-muted-foreground`）。 */
@Composable
fun RowScope.RadioOptionText(label: String, note: String?, labelTrailing: String? = null) {
    Column(Modifier.weight(1f)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(label, style = GashoTheme.type.sm.medium)
            if (labelTrailing != null) Text(labelTrailing, Modifier.padding(top = 1.dp), style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground)
        }
        if (!note.isNullOrEmpty()) Text(note, style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground)
    }
}

/** ブラウザーのラジオボタン（`size-3.5 accent-primary`）。選んでいれば primary の輪と点、ほかは灰色の縁。 */
@Composable
private fun RadioMark(selected: Boolean, modifier: Modifier = Modifier) {
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    Canvas(modifier.size(14.dp)) {
        val r = size.minDimension / 2
        val line = 1.dp.toPx()
        if (selected) {
            drawCircle(colors.primary, r)
            drawCircle(colors.surface, r * 0.62f)
            drawCircle(colors.primary, r * 0.42f)
        } else {
            drawCircle(colors.surfaceRaised, r)
            drawCircle(tw.neutral500, r - line / 2, style = Stroke(line))
        }
    }
}
