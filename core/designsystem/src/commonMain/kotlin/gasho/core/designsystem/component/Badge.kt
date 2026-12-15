// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.medium
import gasho.core.designsystem.tabularNums
import gasho.core.designsystem.webSpring

/** 札の色（Web の `components/ui/badge.tsx` の `BadgeTone`）。 */
enum class BadgeTone { Neutral, Success, Warning, Danger }

/** 文字が変わったときのばね（Web の `badge.tsx` の `spring`: stiffness 520、damping 36、mass 0.6）。 */
private val RollSpring = webSpring<IntOffset>(stiffness = 520f, damping = 36f, mass = 0.6f)
private val RollFade = webSpring<Float>(stiffness = 520f, damping = 36f, mass = 0.6f)

/**
 * 札（Web の `Badge` の `soft` の見た目）。高さ 24dp の丸い地に、[text] を `text-xs font-medium` で書く。
 * [dot] なら文字の前に 6dp の点を置き、[pulse] なら点から波紋を出す（動いているものだけに使う）。
 * [text] が変わると、新しい文字が下から上がり、前の文字が上へ抜ける（Web の数や状態の文字の動き）。動きを減らす設定では、すぐ替える。
 */
@Composable
fun Badge(text: String, modifier: Modifier = Modifier, tone: BadgeTone = BadgeTone.Neutral, dot: Boolean = false, pulse: Boolean = false) {
    val tw = GashoTheme.tailwind
    // 暗い色の地と文字（`dark:` の値）。
    val (background, foreground, dotColor) = when (tone) {
        BadgeTone.Neutral -> Triple(tw.neutral800, tw.neutral300, tw.neutral400)
        BadgeTone.Success -> Triple(tw.emerald500.copy(alpha = 0.1f), tw.emerald400, tw.emerald500)
        BadgeTone.Warning -> Triple(tw.amber500.copy(alpha = 0.1f), tw.amber400, tw.amber500)
        BadgeTone.Danger -> Triple(tw.red500.copy(alpha = 0.1f), tw.red400, tw.red500)
    }
    Row(
        modifier
            .height(24.dp)
            .background(background, CircleShape)
            // `px-2.5` と、透明な 1px の枠。
            .padding(horizontal = Space.s2_5 + 1.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s1_5),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot) StatusDot(dotColor, ping = pulse, size = 6.dp)
        Roll(text, foreground)
    }
}

@Composable
private fun Roll(text: String, color: Color) {
    val style = GashoTheme.type.xs.medium.tabularNums
    if (GashoTheme.reduceMotion) {
        Text(text, style = style, color = color, maxLines = 1)
        return
    }
    AnimatedContent(
        targetState = text,
        modifier = Modifier.clipToBounds().padding(vertical = 1.dp),
        transitionSpec = {
            (slideInVertically(RollSpring) { (it * 0.7f).toInt() } + fadeIn(RollFade)) togetherWith
                (slideOutVertically(RollSpring) { -(it * 0.7f).toInt() } + fadeOut(RollFade))
        },
        label = "badge",
    ) { shown -> Text(shown, style = style, color = color, maxLines = 1) }
}
