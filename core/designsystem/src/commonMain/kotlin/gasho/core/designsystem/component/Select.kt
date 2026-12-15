// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide

/** 選ぶ欄の候補（`<option>`）。[value] で選び、[text] を出す。 */
data class SelectOption(val value: String, val text: String, val enabled: Boolean = true)

/**
 * 選ぶ欄（Web の `<select className="w-full rounded-lg border border-border bg-background px-3 py-2 text-sm">`）。入力欄と同じ箱に、
 * 選んでいる候補と、右に上下の矢印を出す。押すと、欄のすぐ下に、欄と同じ幅で候補を並べる（[Menu]）。[label] は読み上げの名前
 * （Web で欄を包む `<label>` の文）。押せないとき（[enabled] が false）は、欄を 60% の濃さにする（`disabled:opacity-60`）。
 */
@Composable
fun Select(
    value: String,
    options: List<SelectOption>,
    onSelect: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = GashoTheme.colors
    var open by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val shown = options.firstOrNull { it.value == value }?.text.orEmpty()
    val shape = RoundedCornerShape(Radius.lg)
    Row(
        modifier
            .fillMaxWidth()
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .alpha(if (enabled) 1f else 0.6f)
            .background(colors.background, shape)
            .cssBorder(if (open) colors.borderHover else colors.border, shape)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                stateDescription = shown
            }
            .tappable(enabled = enabled, role = Role.DropdownList, widenTouch = false) { open = true }
            .padding(horizontal = Space.s3, vertical = Space.s2),
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(shown, Modifier.weight(1f), style = GashoTheme.type.sm, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Lucide.ChevronsUpDown, contentDescription = null, size = 16.dp, tint = colors.mutedForeground)
    }
    if (!open) return
    val width = with(LocalDensity.current) { bounds.width.toDp() }
    Menu(anchor = MenuAnchor.Below(bounds, alignEnd = false), onDismiss = { open = false }, label = label, width = width) {
        for (o in options) {
            MenuChoiceItem(o.text, selected = o.value == value, enabled = o.enabled, onClick = {
                open = false
                if (o.value != value) onSelect(o.value)
            })
        }
    }
}
