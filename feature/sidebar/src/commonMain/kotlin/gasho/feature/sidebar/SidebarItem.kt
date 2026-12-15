// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.sidebar

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable

/** サイドバーを畳んで、絵だけを出しているか（Web の `SidebarContext` の `collapsed`）。 */
internal val LocalSidebarCollapsed = compositionLocalOf { false }

/** 項目の字と絵の色（開いている項目は白、ほかは `neutral-400`）。絵が読む。 */
internal val LocalItemColor = compositionLocalOf<Color> { error("LocalItemColor は SidebarItem の中で使う") }

/**
 * ドロワーの 1 項目（Web の `renderItem` の button: `h-9 gap-3 rounded-lg px-2.5 text-sm`。説明があれば `min-h-9 py-1`）。
 * 左の `size-5` の箱に [icon]、真ん中に [title] と [description]（`text-[11px] leading-4 text-neutral-500`）、右に [badge]
 * （`rounded-md bg-neutral-800 px-1.5 text-[11px] text-neutral-300`）。[active] なら背景を `neutral-800` にし、字を白くする。
 * 読み上げでは、開いている項目を「選択中」と読む（Web の `aria-current="page"`）。サイドバーを畳んでいるあいだは、字を 0.15 秒で
 * 消し（場所と読み上げは残す）、札を出さない。
 */
@Composable
internal fun SidebarItem(
    title: String,
    icon: @Composable () -> Unit,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    badge: String? = null,
    onLongClick: ((Offset) -> Unit)? = null,
    actions: List<CustomAccessibilityAction> = emptyList(),
) {
    val tw = GashoTheme.tailwind
    val color = if (active) tw.white else tw.neutral400
    val shape = RoundedCornerShape(Radius.lg)
    val collapsed = LocalSidebarCollapsed.current
    val textAlpha by animateFloatAsState(if (collapsed) 0f else 1f, tween(150, easing = EaseInOut), label = "label")
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .then(if (active) Modifier.background(tw.neutral800, shape) else Modifier)
            .tappable(onLongClickLabel = if (onLongClick != null) "メニューを開く" else null, onLongClick = onLongClick, onClick = onClick)
            .semantics {
                if (active) selected = true
                if (actions.isNotEmpty()) customActions = actions
            }
            .padding(horizontal = Space.s2_5, vertical = if (description != null) Space.s1 else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalItemColor provides color) { icon() }
        }
        Column(Modifier.weight(1f).graphicsLayer { alpha = textAlpha }) {
            Text(title, style = GashoTheme.type.sm, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (description != null) {
                Text(
                    description,
                    style = GashoTheme.type.xs.copy(fontSize = 11.sp, lineHeight = 16.sp),
                    color = tw.neutral500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (badge != null && !collapsed) Badge(badge)
    }
}

/** framer-motion が不透明度に使う既定の動き（0.3 秒、`cubic-bezier(0.25, 0.1, 0.35, 1)`）。 */
private val FadeEasing = CubicBezierEasing(0.25f, 0.1f, 0.35f, 1f)

/** 項目の右の札。出たとき（ドロワーを開いたときも）に、薄い状態から現れる（Web の `motion.span` の `opacity: 0 → 1`）。 */
@Composable
private fun Badge(text: String) {
    val tw = GashoTheme.tailwind
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, tween(300, easing = FadeEasing)) }
    Text(
        text,
        // `text-[11px]` は字の大きさだけを変え、行の高さは `text-sm` の 20px のまま。
        style = GashoTheme.type.sm.copy(fontSize = 11.sp, fontFeatureSettings = "tnum"),
        color = tw.neutral300,
        maxLines = 1,
        modifier = Modifier
            .graphicsLayer { this.alpha = alpha.value }
            .background(tw.neutral800, RoundedCornerShape(Radius.md))
            .padding(horizontal = Space.s1_5),
    )
}
