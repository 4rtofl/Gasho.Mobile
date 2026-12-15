// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.medium

/** 囲んだ欄（`space-y-3 rounded-2xl border border-border bg-surface/40 p-4`）。 */
@Composable
fun Section(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.xxl)
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surface.copy(alpha = 0.4f), shape)
            .cssBorder(colors.border, shape)
            .padding(Space.s4),
        verticalArrangement = Arrangement.spacedBy(Space.s3),
    ) { content() }
}

/** 欄の題（`flex items-center gap-2 text-sm font-medium`、絵は `size-4`）。 */
@Composable
fun SectionTitle(icon: ImageVector, text: String) {
    Row(Modifier.semantics { heading() }, horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, size = 16.dp, tint = GashoTheme.colors.foreground)
        Text(text, style = GashoTheme.type.sm.medium)
    }
}
