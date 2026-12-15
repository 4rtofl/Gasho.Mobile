// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import kotlin.math.roundToInt

/** 選択肢の 1 つ（Web の `role="radio"` のボタン）。選んだものは `bg-primary font-medium`、ほかは縁取り（`rounded-lg px-3 py-1.5 text-sm`）。 */
@Composable
internal fun Choice(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    val look = if (selected) Modifier.background(colors.primary, shape) else Modifier.cssBorder(colors.border, shape)
    Box(
        Modifier
            .clip(shape)
            .then(look)
            .tappable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = Space.s3, vertical = Space.s1_5),
    ) {
        Text(
            text,
            style = if (selected) GashoTheme.type.sm.medium else GashoTheme.type.sm,
            color = if (selected) colors.primaryForeground else colors.foreground,
            maxLines = 1,
        )
    }
}

/**
 * 文字を 1 段小さく・大きくするボタン（`STEP`: `grid size-9 place-items-center rounded-lg border`。押せないときは 40% の濃さ）。
 * 中に「A」を [style] で書く。
 */
@Composable
internal fun StepButton(label: String, style: TextStyle, enabled: Boolean, onClick: () -> Unit) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Box(
        Modifier
            .size(36.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .cssBorder(colors.border, shape)
            .tappable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text("A", style = style, color = colors.foreground)
    }
}

/**
 * 会話の文字の大きさを選ぶつまみ（Web の `<input type="range" className="h-6 accent-foreground">`。1px ずつ）。押した所か、
 * つまみを動かした所の大きさにする。Chrome と同じく、選んだ所までの帯と丸いつまみを文字の色で描く。
 */
@Composable
internal fun ChatTextSlider(value: Int, min: Int, max: Int, onChange: (Int) -> Unit, label: String, modifier: Modifier = Modifier) {
    val colors = GashoTheme.colors
    val filled = colors.foreground
    val rest = colors.input
    val thumb = 16.dp
    fun at(x: Float, width: Int, thumbPx: Float): Int {
        val track = (width - thumbPx).coerceAtLeast(1f)
        return (min + ((x - thumbPx / 2) / track).coerceIn(0f, 1f) * (max - min)).roundToInt()
    }
    Canvas(
        modifier
            .height(24.dp)
            .semantics {
                contentDescription = label
                stateDescription = "${value}px"
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), min.toFloat()..max.toFloat(), steps = max - min - 1)
                setProgress { v ->
                    val next = v.roundToInt().coerceIn(min, max)
                    if (next != value) onChange(next)
                    true
                }
            }
            .pointerInput(value, min, max) {
                val t = thumb.toPx()
                detectTapGestures { p -> at(p.x, size.width, t).let { if (it != value) onChange(it) } }
            }
            .pointerInput(value, min, max) {
                val t = thumb.toPx()
                detectHorizontalDragGestures { change, _ -> at(change.position.x, size.width, t).let { if (it != value) onChange(it) } }
            },
    ) {
        val t = thumb.toPx()
        val h = 4.dp.toPx()
        val y = size.height / 2
        val x = t / 2 + (size.width - t) * (value - min) / (max - min).toFloat()
        drawRoundRect(rest, Offset(0f, y - h / 2), Size(size.width, h), CornerRadius(h / 2))
        drawRoundRect(filled, Offset(0f, y - h / 2), Size(x, h), CornerRadius(h / 2))
        drawCircle(filled, t / 2, Offset(x, y))
    }
}

/** コピーのボタンが言うこと（Web の `MorphingButtonStatus`）。 */
internal enum class CopyStatus { Idle, Success, Error }

/**
 * 押したことの結果を、その場で言い換えるボタン（Web の `MorphingButton`: `rounded-lg border px-2.5 py-1.5 text-xs`）。
 * 成功は緑、失敗は赤で、絵と文を入れ替える。
 */
@Composable
internal fun CopyButton(status: CopyStatus, idleText: String, successText: String, errorText: String, onClick: () -> Unit) {
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    val shape = RoundedCornerShape(Radius.lg)
    val fade = tween<Float>(150)
    val still = GashoTheme.reduceMotion
    AnimatedContent(
        targetState = status,
        modifier = Modifier.clip(shape).cssBorder(colors.border, shape).tappable(onClick = onClick).padding(horizontal = Space.s2_5, vertical = Space.s1_5),
        transitionSpec = {
            if (still) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else if (targetState == CopyStatus.Idle) {
                (fadeIn(fade) + slideInVertically { -it / 3 }) togetherWith (fadeOut(fade) + scaleOut(targetScale = 0.8f))
            } else {
                (fadeIn(fade) + scaleIn(initialScale = 0.8f)) togetherWith (fadeOut(fade) + slideOutVertically { it / 3 })
            }
        },
        contentAlignment = Alignment.Center,
        label = "copy",
    ) { s ->
        val (icon, text, color) = when (s) {
            CopyStatus.Success -> Triple(Lucide.Check, successText, tw.emerald500)
            CopyStatus.Error -> Triple(Lucide.CircleExclamationPoint, errorText, tw.red400)
            CopyStatus.Idle -> Triple(Lucide.Copy, idleText, colors.foreground)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s1_5), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, size = 14.dp, tint = color)
            Text(text, style = GashoTheme.type.xs, color = color, maxLines = 1)
        }
    }
}
