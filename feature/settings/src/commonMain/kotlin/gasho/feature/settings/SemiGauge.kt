// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.medium
import gasho.core.designsystem.semibold
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

// Web の `components/ui/semi-gauge.tsx` の写し（Gasho.Web de26cba）。

/** 目盛りの 1 段: [id] と、名前（[name]）と、何をするか（[description]）。 */
internal data class GaugeStep<T>(val id: T, val name: String, val description: String)

// 絵の中の単位（Web と同じ）。与えられた幅（W dp まで）に縮める。
private const val W = 320f
private const val H = 150f
private const val R = 100f
private const val THICKNESS = 14f
private const val CX = W / 2
private const val CY = 138f

/** 名前を置く、輪の外の距離。 */
private const val LABEL_R = R + 28

/** 隣の弧とのあいだ（すき間と、丸い端）。 */
private const val PAD = 3.5f / R + THICKNESS / 2 / R

/** 押せる帯の幅（描く弧より広い）。 */
private const val HIT = 32f

/** 上を 0、右回りを正にした角 [a] の、中心から [r] の所。 */
private fun pt(r: Float, a: Float) = Offset(CX + r * sin(a), CY - r * cos(a))

/**
 * いくつかの段から 1 つを選ぶ半円の目盛り（左がいちばん低い）。段ごとに 1 つの弧で、選んだ段まで塗る。段の名前は輪の外に置き、
 * 押すと選ぶ。真ん中に選んだ段の名前を、輪の下にその説明を書く。何も選んでいなければ、輪は塗らず、[emptyName] と [emptyDescription] を書く。
 * [label] は、選ぶもののまとまりの名前（読み上げ）。[others] は、目盛りの下に置く、同じまとまりのほかの選択肢。
 */
@Composable
internal fun <T> SemiGauge(
    steps: List<GaugeStep<T>>,
    value: T?,
    onChange: (T) -> Unit,
    label: String,
    emptyName: String,
    emptyDescription: String,
    others: @Composable () -> Unit = {},
) {
    val colors = GashoTheme.colors
    val at = steps.indexOfFirst { it.id == value }
    val shown = steps.getOrNull(at)
    val name = shown?.name ?: emptyName
    val description = shown?.description ?: emptyDescription
    val span = (PI / steps.size).toFloat()
    val fade = tween<Float>(160)
    val pick = { i: Int -> if (steps[i].id != value) onChange(steps[i].id) }

    Column(Modifier.fillMaxWidth().semantics { selectableGroup(); contentDescription = label }, horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.widthIn(max = W.dp).fillMaxWidth().aspectRatio(W / H)) {
            val scale = constraints.maxWidth / W
            val filled = colors.primary
            val rest = GashoTheme.tailwind.white.copy(alpha = 0.07f)
            Canvas(
                Modifier.matchParentSize().pointerInput(steps, value) {
                    detectTapGestures { p ->
                        val x = p.x / scale - CX
                        val y = CY - p.y / scale
                        if (abs(hypot(x, y) - R) > HIT / 2 || y < 0) return@detectTapGestures
                        val a = atan2(x, y) + PI.toFloat() / 2
                        val i = (a / span).toInt().coerceIn(0, steps.size - 1)
                        pick(i)
                    }
                },
            ) {
                for (i in steps.indices) {
                    val a0 = -PI.toFloat() / 2 + i * span + PAD
                    val a1 = -PI.toFloat() / 2 + (i + 1) * span - PAD
                    val width = if (i == at) THICKNESS + 4 else THICKNESS
                    drawArc(
                        color = if (i <= at) filled else rest,
                        // Compose の角は右を 0 にした度。
                        startAngle = a0 * 180f / PI.toFloat() - 90f,
                        sweepAngle = (a1 - a0) * 180f / PI.toFloat(),
                        useCenter = false,
                        topLeft = Offset((CX - R) * scale, (CY - R) * scale),
                        size = Size(2 * R * scale, 2 * R * scale),
                        style = Stroke(width * scale, cap = StrokeCap.Round),
                    )
                }
            }
            for ((i, s) in steps.withIndex()) {
                val p = pt(LABEL_R, -PI.toFloat() / 2 + (i + 0.5f) * span)
                StepName(s.name, i == at, s.description, Modifier.centerAt(p.x * scale, p.y * scale)) { pick(i) }
            }
            AnimatedContent(
                targetState = name,
                modifier = Modifier.align(Alignment.BottomCenter),
                transitionSpec = { fadeIn(fade) togetherWith fadeOut(fade) },
                label = "gauge-name",
            ) { text ->
                // `text-2xl leading-none font-semibold tracking-[-0.03em]`
                Text(text, style = GashoTheme.type.xxl.semibold.copy(lineHeight = 24.sp, letterSpacing = (-0.03).em), color = colors.foreground, maxLines = 1)
            }
        }
        Spacer(Modifier.height(Space.s2))
        AnimatedContent(targetState = description, transitionSpec = { fadeIn(fade) togetherWith fadeOut(fade) }, label = "gauge-description") { text ->
            Text(text, Modifier.fillMaxWidth(), style = GashoTheme.type.xs, color = colors.mutedForeground, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(Space.s3))
        others()
    }
}

/** 段の名前（`rounded-md px-1.5 py-0.5 text-xs whitespace-nowrap`）。選んだものは `font-medium` で文字の色、ほかは淡い色。 */
@Composable
private fun StepName(name: String, selected: Boolean, description: String, modifier: Modifier, onClick: () -> Unit) {
    val colors = GashoTheme.colors
    Box(
        modifier
            .clip(RoundedCornerShape(Radius.md))
            .tappable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                this.selected = selected
                stateDescription = description
            }
            .padding(horizontal = Space.s1_5, vertical = Space.s0_5),
    ) {
        Text(
            name,
            style = if (selected) GashoTheme.type.xs.medium else GashoTheme.type.xs,
            color = if (selected) colors.foreground else colors.mutedForeground,
            maxLines = 1,
        )
    }
}

/** 中身の真ん中を、親の (x, y) に置く（`absolute -translate-x-1/2 -translate-y-1/2`）。 */
private fun Modifier.centerAt(x: Float, y: Float): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(p.width, p.height) { p.place((x - p.width / 2f).roundToInt(), (y - p.height / 2f).roundToInt()) }
}
