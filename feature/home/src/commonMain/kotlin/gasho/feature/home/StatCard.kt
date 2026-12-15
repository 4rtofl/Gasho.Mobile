// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.medium
import gasho.core.designsystem.semibold
import gasho.core.designsystem.tabularNums
import gasho.core.designsystem.webSpring
import gasho.core.state.format.decimalNumber
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** どちらへの変化が良い知らせか（Web の `goodWhen`）。[Neither] なら増減の札は灰色のまま。 */
enum class GoodWhen { Up, Down, Neither }

/** 前の期間と比べた増減（Web の `StatCard` の `rounded`・`good`）。[percent] は 0.1 の位に丸めた割合。 */
internal data class StatDelta(val percent: Double, val good: Boolean?) {
    /** 札の文字（「12%」「3.5%」、10 より小さければ 0.1 の位まで）。 */
    val text: String get() = percentText(abs(percent))

    /** 読み上げの文（「、前の24時間と比べて 増加 12%」）。 */
    fun spoken(label: String?): String {
        val word = when {
            percent > 0 -> "増加"
            percent < 0 -> "減少"
            else -> "変化なし"
        }
        return "、${label?.let { "$it " }.orEmpty()}$word $text"
    }
}

/** JavaScript の `Math.round`（ちょうど真ん中は大きい方へ）。 */
private fun jsRound(x: Double): Double = floor(x + 0.5)

/** 前の期間の値 [previous] から増減を作る。前が無いか 0 なら null（札を出さない）。 */
internal fun statDelta(value: Double, previous: Double?, goodWhen: GoodWhen): StatDelta? {
    if (previous == null || previous == 0.0) return null
    val rounded = jsRound((value - previous) / abs(previous) * 100 * 10) / 10
    val good = when {
        rounded == 0.0 || goodWhen == GoodWhen.Neither -> null
        goodWhen == GoodWhen.Up -> rounded > 0
        else -> rounded < 0
    }
    return StatDelta(rounded, good)
}

/** 割合の文字（Web の `pctText`）。[x] は 0.1 の位に丸めた 0 以上の数。 */
internal fun percentText(x: Double): String {
    if (x >= 10) return "${jsRound(x).toLong()}%"
    val tenths = jsRound(x * 10).toLong()
    return "${tenths / 10}.${tenths % 10}%"
}

/** 数のタイルの下のメーター: 値 / [total] を [color] で塗る。 */
internal data class StatMeter(val total: Int, val color: Color)

/** Web の `EASE_OUT`（cubic-bezier(0.23, 1, 0.32, 1)）。 */
internal val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

/** 線のグラフの高さと、上下の空き（Web の `H`・`padT`・`padB`）。 */
private const val SPARK_H = 52f
private const val SPARK_PAD_TOP = 8f
private const val SPARK_PAD_BOTTOM = 6f

/**
 * 数のタイル（Web の `components/ui/stat-card.tsx` の `StatCard`）。上から、絵と名前、大きな数、その下の文を並べ、一番下に、
 * [meter] があればメーターを、[trend] が 2 つ以上あれば線のグラフを置く。
 * 数は、初めて出たときに 0 から 1.1 秒で数え上がる。線のグラフに指を置くか横になぞると、いちばん近い点の値と時間帯の名前を出し、
 * タイルの外に触れると戻す。動きを減らす設定では、数え上がりと線を描く動きを止める。
 */
@Composable
internal fun StatCard(
    label: String,
    icon: ImageVector,
    value: Double,
    period: String,
    modifier: Modifier = Modifier,
    trend: List<Double> = emptyList(),
    trendLabels: List<String>? = null,
    previous: Double? = null,
    deltaLabel: String? = null,
    goodWhen: GoodWhen = GoodWhen.Up,
    format: (Double) -> String = { decimalNumber(it, 1) },
    color: Color = GashoTheme.chart.blue,
    meter: StatMeter? = null,
    large: Boolean = false,
) {
    val reduce = GashoTheme.reduceMotion
    val n = trend.size
    val spark = n > 1
    var active by remember { mutableStateOf<Int?>(null) }
    if (active != null && active!! >= n) active = null
    val delta = statDelta(value, previous, goodWhen)
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val touches = LocalHomeTouches.current
    LaunchedEffect(active != null) {
        if (active != null) touches.downs.collect { if (!bounds.contains(it)) active = null }
    }

    val target = active?.let { trend[it] } ?: value
    val shown = countUp(target, reduce)
    val sub = if (active == null) period else trendLabels?.getOrNull(active!!) ?: "${active!! + 1} 番目"
    val spoken = "$label：${format(value)}${delta?.spoken(deltaLabel).orEmpty()}、$sub"

    Column(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .clip(TileShape)
            .tileSurface()
            .padding(top = Space.s4, bottom = if (spark) 0.dp else Space.s4)
            .clearAndSetSemantics { contentDescription = spoken },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.s4),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s1_5), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, size = 14.dp, tint = GashoTheme.tailwind.neutral500)
                Text(label, style = textOf(12.5.sp), color = GashoTheme.tailwind.neutral500, maxLines = 1)
            }
            if (delta != null) DeltaPill(delta)
        }
        // 行の高さは文字の大きさと同じ（`leading-none`）。字の高さの箱を、その行の真ん中に置く（CSS と同じく上下にはみ出す）。
        val valueSize = if (large) 30 else 28
        Box(
            Modifier.padding(top = Space.s1_5).padding(horizontal = Space.s4).height(valueSize.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                format(shown),
                modifier = Modifier.wrapContentHeight(unbounded = true),
                style = GashoTheme.type.xs.copy(fontSize = valueSize.sp, lineHeight = TextUnit.Unspecified).semibold
                    .copy(letterSpacing = (-0.035).em),
                color = GashoTheme.tailwind.neutral50,
                maxLines = 1,
            )
        }
        Text(
            sub,
            modifier = Modifier.padding(top = Space.s1_5).padding(horizontal = Space.s4),
            style = textOf(12.sp),
            color = GashoTheme.tailwind.neutral500,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        if (!spark && meter != null) Meter(value, meter)
        if (spark) {
            Sparkline(trend, active, color, onActive = { active = it })
        }
    }
    // 選んだ点を読み上げる（Web の `role="status"`）。
    val said = active?.let { "${trendLabels?.getOrNull(it) ?: "${it + 1} 番目"}：${format(trend[it])}" }
    if (said != null) {
        Box(Modifier.size(1.dp).semantics {
            contentDescription = said
            liveRegion = LiveRegionMode.Polite
        })
    }
}

/**
 * 数え上がる数。初めは 0 から 1.1 秒、そのあとは前の値から 0.22 秒で [target] へ動く（Web の `animate(shown, target)`）。
 * [reduce] なら動かさない。
 */
@Composable
private fun countUp(target: Double, reduce: Boolean): Double {
    val progress = remember { Animatable(if (reduce) 1f else 0f) }
    var from by remember { mutableDoubleStateOf(0.0) }
    var to by remember { mutableDoubleStateOf(target) }
    var intro by remember { mutableStateOf(true) }
    LaunchedEffect(target, reduce) {
        from += (to - from) * progress.value
        to = target
        progress.snapTo(0f)
        if (reduce) {
            progress.snapTo(1f)
        } else {
            progress.animateTo(1f, tween(if (intro) 1100 else 220, easing = EaseOut))
        }
        intro = false
    }
    return from + (to - from) * progress.value
}

/** 前の期間と比べた増減の札（`rounded-full px-2 py-0.5 text-[11.5px] font-medium`）。良ければ緑、悪ければ赤、どちらでもなければ灰。 */
@Composable
private fun DeltaPill(delta: StatDelta) {
    val tw = GashoTheme.tailwind
    val (background, foreground) = when (delta.good) {
        true -> tw.emerald500.copy(alpha = 0.1f) to tw.emerald400
        false -> tw.rose500.copy(alpha = 0.1f) to tw.rose400
        null -> tw.white.copy(alpha = 0.06f) to tw.neutral500
    }
    Row(
        Modifier.background(background, CircleShape).padding(horizontal = Space.s2, vertical = Space.s0_5),
        horizontalArrangement = Arrangement.spacedBy(Space.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (delta.percent != 0.0) {
            val up = delta.percent > 0
            Canvas(Modifier.size(8.dp)) {
                // 三角（viewBox 0 0 10 10 の `M5 1.5 9 7.5H1Z`）。減ったときは逆さにする。
                val s = size.width / 10f
                val path = Path().apply {
                    if (up) {
                        moveTo(5 * s, 1.5f * s); lineTo(9 * s, 7.5f * s); lineTo(1 * s, 7.5f * s)
                    } else {
                        moveTo(5 * s, 8.5f * s); lineTo(9 * s, 2.5f * s); lineTo(1 * s, 2.5f * s)
                    }
                    close()
                }
                drawPath(path, foreground)
            }
        }
        Text(delta.text, style = textOf(11.5.sp).medium.tabularNums, color = foreground, maxLines = 1)
    }
}

/** 下のメーター（`h-1.5 rounded-full`）。地はその色の薄い段（16 進の `29`、16%）、幅は 0.5 秒かけて動く。 */
@Composable
private fun Meter(value: Double, meter: StatMeter) {
    val fraction = if (meter.total > 0) (value / meter.total).toFloat().coerceIn(0f, 1f) else 0f
    val shown by animateFloatAsState(
        fraction,
        if (GashoTheme.reduceMotion) tween(0) else tween(500, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)),
        label = "meter",
    )
    Box(Modifier.fillMaxWidth().padding(start = Space.s4, end = Space.s4, top = Space.s3)) {
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(meter.color.copy(alpha = 0x29 / 255f))) {
            if (shown > 0f) Box(Modifier.fillMaxWidth(shown).fillMaxHeight().background(meter.color, CircleShape))
        }
    }
}

/**
 * 線のグラフ（高さ 52dp、上に 12dp の空き）。タイルの幅いっぱいに、[trend] を行き過ぎない曲線で結び、下を上から下へ薄くなる色で塗り、
 * 最後の点に丸を置く。指を置くか横になぞると [onActive] にいちばん近い点を渡し、縦の線と丸がばねでその点へ動く。
 */
@Composable
private fun Sparkline(trend: List<Double>, active: Int?, color: Color, onActive: (Int) -> Unit) {
    val reduce = GashoTheme.reduceMotion
    val background = GashoTheme.colors.background
    val cursorLine = GashoTheme.tailwind.white.copy(alpha = 0.2f)
    val n = trend.size
    val draw = remember { Animatable(if (reduce) 1f else 0f) }
    val fill = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduce) return@LaunchedEffect
        coroutineScope {
            launch { draw.animateTo(1f, tween(1100, delayMillis = 150, easing = EaseOut)) }
            launch { fill.animateTo(1f, tween(800, delayMillis = 500)) }
        }
    }
    val lastAlpha by animateFloatAsState(if (active == null) 1f else 0f, tween(if (reduce) 0 else 150), label = "last")
    val cursorAlpha by animateFloatAsState(if (active == null) 0f else 1f, tween(if (reduce) 0 else 120), label = "cursor")
    val cursorX = remember { Animatable(0f) }
    val cursorY = remember { Animatable(0f) }
    var width by remember { mutableStateOf(0f) }
    val pickAt = rememberUpdatedState { x: Float ->
        if (n > 1 && width > 0f) onActive(((x / (width / (n - 1))).roundToInt()).coerceIn(0, n - 1))
    }
    // 選んだ点へ動く。選び始めは、その点へ跳ぶ（Web の `jump`）。
    var seen by remember { mutableStateOf(false) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(active, width) {
        val i = active
        if (i == null || width == 0f) {
            seen = false
            return@LaunchedEffect
        }
        val h = with(density) { SPARK_H.dp.toPx() }
        val p = sparkPoints(trend, width, h, with(density) { SPARK_PAD_TOP.dp.toPx() }, with(density) { SPARK_PAD_BOTTOM.dp.toPx() })[i]
        if (!seen || reduce) {
            cursorX.snapTo(p.x)
            cursorY.snapTo(p.y)
            seen = true
        } else {
            val spec = webSpring<Float>(stiffness = 600f, damping = 44f, mass = 0.5f)
            coroutineScope {
                launch { cursorX.animateTo(p.x, spec) }
                launch { cursorY.animateTo(p.y, spec) }
            }
        }
    }
    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(top = Space.s3)
            .height(SPARK_H.dp)
            .onGloballyPositioned { width = it.size.width.toFloat() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pickAt.value(down.position.x)
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                        change.consume()
                        pickAt.value(change.position.x)
                    }
                    if (drag != null) {
                        horizontalDrag(drag.id) {
                            it.consume()
                            pickAt.value(it.position.x)
                        }
                    }
                }
            },
    ) {
        val pts = sparkPoints(trend, size.width, size.height, SPARK_PAD_TOP.dp.toPx(), SPARK_PAD_BOTTOM.dp.toPx())
        val line = monotonePath(pts)
        // 塗りは、線のいちばん上から下の辺まで、0.22 から 0 の濃さにする（SVG の objectBoundingBox の向き）。
        val top = pts.minOf { it.y }
        drawPath(
            areaPath(pts, size.height),
            Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), color.copy(alpha = 0f)), startY = top, endY = size.height),
            alpha = fill.value,
        )
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        if (draw.value >= 1f) {
            drawPath(line, color, style = stroke)
        } else if (draw.value > 0f) {
            val measure = PathMeasure().apply { setPath(line, false) }
            val part = Path()
            measure.getSegment(0f, measure.length * draw.value, part, true)
            drawPath(part, color, style = stroke)
        }
        val last = pts.last()
        if (lastAlpha > 0f) {
            drawCircle(background, radius = 5.dp.toPx(), center = last, alpha = lastAlpha)
            drawCircle(color, radius = 3.dp.toPx(), center = last, alpha = lastAlpha)
        }
        if (cursorAlpha > 0f) {
            val x = cursorX.value
            drawLine(cursorLine, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx(), alpha = cursorAlpha)
            drawCircle(background, radius = 5.5f.dp.toPx(), center = Offset(x, cursorY.value), alpha = cursorAlpha)
            drawCircle(color, radius = 3.5f.dp.toPx(), center = Offset(x, cursorY.value), alpha = cursorAlpha)
        }
    }
}
