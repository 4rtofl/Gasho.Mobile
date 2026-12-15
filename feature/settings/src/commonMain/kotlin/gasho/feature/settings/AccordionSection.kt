// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.WrapAlign
import gasho.core.designsystem.component.WrapBetween
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.webSpring

// Web の `components/ui/unfold-accordion.tsx` の `AccordionSection` の写し（Gasho.Web de26cba）。

/** 開くときの高さ（Web の `motion-tokens.ts` の `springGentle`）と、矢印の回り（`springSnappy`）。 */
private val Height = webSpring(stiffness = 170f, damping = 26f, mass = 0.9f, visibilityThreshold = IntSize(1, 1))
private val Turn = webSpring<Float>(stiffness = 380f, damping = 30f, mass = 0.5f)

/**
 * 畳める欄（`rounded-2xl border border-border bg-surface/40`）。見出しは、左の矢印（開くと 90 度回る）と [icon] と [title]、
 * その下の [description]。見出しを押すと開閉する。[actions] は見出しの右に置き、見出しが 240dp（`basis-60`）と並んで入らなければ
 * 見出しの下に送る。畳んでいても出す。中身（[content]）は、項目のあいだを [bodySpacing] 空けて並べる。
 */
@Composable
internal fun AccordionSection(
    title: String,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    description: String? = null,
    actions: (@Composable () -> Unit)? = null,
    bodySpacing: Dp = Space.s3,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.xxl)
    val still = GashoTheme.reduceMotion
    Column(Modifier.fillMaxWidth().background(colors.surface.copy(alpha = 0.4f), shape).cssBorder(colors.border, shape)) {
        val heading: @Composable () -> Unit = { Heading(title, icon, description, open, onOpenChange) }
        if (actions == null) {
            Column(Modifier.padding(Space.s4)) { heading() }
        } else {
            WrapBetween(
                gapX = Space.s3,
                gapY = Space.s2,
                align = WrapAlign.Top,
                modifier = Modifier.padding(Space.s4),
                firstBasis = 240.dp,
                first = heading,
                second = actions,
            )
        }
        AnimatedVisibility(
            visible = open,
            enter = if (still) EnterTransition.None else expandVertically(Height, expandFrom = Alignment.Top) + fadeIn(),
            exit = if (still) ExitTransition.None else shrinkVertically(Height, shrinkTowards = Alignment.Top) + fadeOut(),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(start = Space.s4, end = Space.s4, bottom = Space.s4),
                verticalArrangement = Arrangement.spacedBy(bodySpacing),
                content = content,
            )
        }
    }
}

/** 見出しのボタン（`flex items-start gap-2 rounded-lg`）。開いているかを読み上げる。 */
@Composable
private fun Heading(title: String, icon: ImageVector?, description: String?, open: Boolean, onOpenChange: (Boolean) -> Unit) {
    val colors = GashoTheme.colors
    val turn by animateFloatAsState(if (open) 90f else 0f, if (GashoTheme.reduceMotion) snap() else Turn, label = "chevron")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.lg))
            .tappable { onOpenChange(!open) }
            .semantics(mergeDescendants = true) {
                heading()
                stateDescription = if (open) "開いている" else "畳んでいる"
                if (open) {
                    collapse { onOpenChange(false); true }
                } else {
                    expand { onOpenChange(true); true }
                }
            },
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Lucide.ChevronRight, contentDescription = null, modifier = Modifier.padding(top = Space.s0_5).rotate(turn), size = 16.dp, tint = colors.mutedForeground)
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
                icon?.let { Icon(it, contentDescription = null, size = 16.dp, tint = colors.foreground) }
                Text(title, style = GashoTheme.type.sm.medium)
            }
            description?.let { Text(it, Modifier.padding(top = Space.s0_5), style = GashoTheme.type.xs, color = colors.mutedForeground) }
        }
    }
}
