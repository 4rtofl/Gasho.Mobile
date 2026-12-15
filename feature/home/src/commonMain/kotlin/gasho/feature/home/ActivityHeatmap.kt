// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.medium
import gasho.core.designsystem.ring
import gasho.core.designsystem.tabularNums
import gasho.core.designsystem.webSpring
import gasho.core.protocol.TokenDay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.min
import kotlin.math.roundToInt

/** マスが出るときの動きの長さ（`.heat-cell` の `.55s`）。 */
private const val CELL_APPEAR_MS = 550f

/** 吹き出しが選んだマスへ動くばね（`Tooltip` の `useSpring`）。 */
private val TipSpring = webSpring<Float>(stiffness = 520f, damping = 42f, mass = 0.6f)

/** 吹き出しを測る前に使う大きさ（`offsetWidth ?? 130`・`offsetHeight ?? 60`）。 */
private val TipFallback = Size(130f, 60f)

/** framer-motion の tween の既定の曲線（`easeInOut`）。選んだマスの枠が動くとき。 */
private val EaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/**
 * 日ごとの量のヒートマップ（Web の `components/ui/activity-heatmap.tsx` の `ActivityHeatmap`）。[endDate] の週を右端に、幅に入る週だけ
 * 1 日 1 マスで並べ、使った日を 4 段階の青で塗る。上に期間の合計といちばん多い日、下に段階の見本を出す。
 *
 * マスを押すと、その日の量を吹き出しに出し、指を横に動かすと選ぶマスが動く（縦に動かすとホームをスクロールする。Web の `touch-pan-y`）。
 * ほかの所に触れると消す。出したときは、マスが左上から順に出てくる（動きを減らす設定と [animated] が false のときは出さない）。
 */
@Composable
internal fun ActivityHeatmap(
    data: List<TokenDay>,
    endDate: String,
    unit: String,
    format: (Double) -> String,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val anim = animated && !GashoTheme.reduceMotion
    val density = LocalDensity.current
    // 自分の幅（Web の `useElementWidth`）。測るまでは 720（Web の初めの値）。図の高さは、測る前から幅で決める（[HeatGridPolicy]）。
    var width by remember { mutableFloatStateOf(720f) }
    Column(modifier.fillMaxWidth().onSizeChanged { width = it.width / density.density }) {
        val cols = heatmapColumns(width)
        val model = remember(data, endDate, cols, width) { heatmapModel(data, endDate, cols, heatmapCell(width, cols)) }
        val summary = "${model.span}で ${format(model.total)} $unit"
        // 選んだマスの週と曜日（Web の `active`）。その日の量は、描くたびに今の値から読む。
        var active by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        val cur = active?.let { model.at(it.first, it.second) }
        // `mb-3 flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1`
        Layout(
            modifier = Modifier.fillMaxWidth().padding(bottom = Space.s3),
            measurePolicy = SummaryPolicy,
            content = {
                Text(summary, style = textOf(13.sp).medium.tabularNums, color = GashoTheme.tailwind.neutral100)
                model.best?.let { best ->
                    Text("最も多い日 ${best.title} · ${format(best.v)}", style = textOf(12.sp), color = GashoTheme.tailwind.neutral500)
                }
            },
        )
        HeatGrid(model, width, unit, summary, format, anim, active, cur) { active = it }
        // 読み上げで、選んだ日の量を知らせる（Web の `role="status"` の段落）。
        val said = cur?.let { "${it.title}：${format(it.v)} $unit" }.orEmpty()
        Box(
            Modifier.size(1.dp).clearAndSetSemantics {
                liveRegion = LiveRegionMode.Polite
                if (said.isNotEmpty()) contentDescription = said
            },
        )
        Legend()
    }
}

/** 月と曜日の名前、マス、選んだマスの枠と吹き出し（Web の `relative` の箱と、その中の `svg` と `Tooltip`）。 */
@Composable
private fun HeatGrid(
    model: HeatmapModel,
    width: Float,
    unit: String,
    summary: String,
    format: (Double) -> String,
    anim: Boolean,
    active: Pair<Int, Int>?,
    cur: HeatCell?,
    onActive: (Pair<Int, Int>?) -> Unit,
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val label = textOf(11.sp).copy(color = GashoTheme.tailwind.neutral500)
    val weekday = textOf(10.5.sp).copy(color = GashoTheme.tailwind.neutral500)
    val fills = levelFills()
    val ringColor = GashoTheme.tailwind.white
    val reduce = GashoTheme.reduceMotion

    // マスが出てくる動き: 経った時間（ms）を 1 つ進め、マスごとに遅らせて読む（`--d`: 週ごとに 12ms、曜日ごとに 20ms）。
    val appearEnd = (model.cols - 1) * 12f + 6 * 20f + CELL_APPEAR_MS
    val clock = remember { Animatable(if (anim) 0f else Float.MAX_VALUE) }
    LaunchedEffect(Unit) {
        if (anim) clock.animateTo(appearEnd, tween(appearEnd.roundToInt(), easing = LinearEasing))
    }

    // 選んだマスの枠: 前の場所（はじめは左上のマス）から 120ms で動く（`motion.rect` の `animate`。選んでいないときも左上へ戻る）。
    val ringSpec = tween<Float>(if (reduce) 0 else 120, easing = EaseInOut)
    val ringX by animateFloatAsState(model.x(active?.first ?: 0) - 1, ringSpec, label = "ringX")
    val ringY by animateFloatAsState(model.y(active?.second ?: 0) - 1, ringSpec, label = "ringY")
    val ringAlpha by animateFloatAsState(if (active != null) 1f else 0f, ringSpec, label = "ringAlpha")

    var bounds by remember { mutableStateOf(Rect.Zero) }
    val touches = LocalHomeTouches.current
    LaunchedEffect(active != null) {
        if (active != null) touches.downs.collect { if (!bounds.contains(it)) onActive(null) }
    }

    Layout(
        modifier = Modifier.fillMaxWidth().onGloballyPositioned { bounds = it.boundsInWindow() },
        measurePolicy = HeatGridPolicy,
        content = {
        Canvas(
            Modifier
                .fillMaxSize()
                .clearAndSetSemantics { contentDescription = "日ごとの${unit}のヒートマップ。$summary" }
                .pointerInput(model) {
                    fun locate(p: Offset) = onActive(model.locate(p.x / density.density, p.y / density.density)?.let { it.c to it.r })
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // マスを並べた所の外（月と曜日の名前）では何もしない（Web は、マスの上の透明な rect だけが受ける）。
                        val x = down.position.x / density.density
                        val y = down.position.y / density.density
                        if (x < HEAT_LABEL_WIDTH || y < HEAT_TOP || x >= model.x(model.cols) || y >= model.y(7)) return@awaitEachGesture
                        locate(down.position)
                        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                        if (drag != null) {
                            locate(drag.position)
                            horizontalDrag(drag.id) {
                                it.consume()
                                locate(it.position)
                            }
                        }
                    }
                },
        ) {
            val s = density.density
            for ((c, text) in model.months) {
                val layout = measurer.measure(text, label)
                drawText(layout, topLeft = Offset(model.x(c) * s, 11f * s - layout.firstBaseline))
            }
            for ((r, text) in listOf(1 to "月", 3 to "水", 5 to "金")) {
                val layout = measurer.measure(text, weekday)
                drawText(layout, topLeft = Offset(0f, (model.y(r) + model.cell / 2) * s - layout.size.height / 2f))
            }
            val cell = model.cell * s
            val corner = CornerRadius(min(3f, model.cell / 4) * s)
            for (x in model.cells) {
                val delay = x.c * 12f + x.r * 20f
                val t = ((clock.value - delay) / CELL_APPEAR_MS).coerceIn(0f, 1f)
                if (t <= 0f) continue
                val e = EaseOut.transform(t)
                val scale = 0.4f + 0.6f * e
                val topLeft = Offset(model.x(x.c) * s, model.y(x.r) * s)
                withTransform({ scale(scale, scale, pivot = topLeft + Offset(cell / 2, cell / 2)) }) {
                    drawRoundRect(fills[model.level(x.v)], topLeft, Size(cell, cell), corner, alpha = e)
                }
            }
            if (ringAlpha > 0f) {
                drawRoundRect(
                    ringColor,
                    topLeft = Offset(ringX * s, ringY * s),
                    size = Size(cell + 2 * s, cell + 2 * s),
                    cornerRadius = CornerRadius(min(4f, model.cell / 3) * s),
                    style = Stroke(1.5f * s),
                    alpha = ringAlpha,
                )
            }
        }
        HeatTooltip(at = active?.let { Offset(model.x(it.first) + model.cell / 2, model.y(it.second)) }, boundsWidth = width) {
            if (cur != null) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = GashoTheme.tailwind.neutral100, fontWeight = FontWeight.Medium)) { append(format(cur.v)) }
                        append(" ")
                        withStyle(SpanStyle(color = GashoTheme.tailwind.neutral500)) { append(unit) }
                    },
                    style = textOf(12.sp).tabularNums,
                    maxLines = 1,
                )
                Text(
                    cur.title,
                    modifier = Modifier.padding(top = Space.s0_5),
                    style = textOf(12.sp),
                    color = GashoTheme.tailwind.neutral500,
                    maxLines = 1,
                )
            }
        }
        },
    )
}

/**
 * 合計といちばん多い日の行（`flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1`）: 横に入れば、文字の下の線をそろえて
 * 左右の端に置き、入らなければ 2 行目に置く。ホームの格子がタイルの高さを聞いたときも、同じ並べ方で答える。
 */
private object SummaryPolicy : MeasurePolicy {
    private val GapX = 16.dp
    private val GapY = 4.dp

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val width = constraints.maxWidth
        val placeables = measurables.map { it.measure(Constraints(maxWidth = width)) }
        val first = placeables.getOrNull(0)
        val second = placeables.getOrNull(1)
        if (first == null) return layout(width, 0) {}
        if (second == null) return layout(width, first.height) { first.place(0, 0) }
        if (first.width + GapX.roundToPx() + second.width <= width) {
            val base = maxOf(first[FirstBaseline], second[FirstBaseline])
            val y1 = base - first[FirstBaseline]
            val y2 = base - second[FirstBaseline]
            return layout(width, maxOf(y1 + first.height, y2 + second.height)) {
                first.place(0, y1)
                second.place(width - second.width, y2)
            }
        }
        val gap = GapY.roundToPx()
        return layout(width, first.height + gap + second.height) {
            first.place(0, 0)
            second.place(0, first.height + gap)
        }
    }

    private fun IntrinsicMeasureScope.heightFor(measurables: List<IntrinsicMeasurable>, width: Int): Int {
        val heights = measurables.map { it.maxIntrinsicHeight(width) }
        if (measurables.size < 2) return heights.firstOrNull() ?: 0
        val oneLine = measurables.sumOf { it.maxIntrinsicWidth(Constraints.Infinity) } + GapX.roundToPx() <= width
        return if (oneLine) heights.max() else heights.sum() + GapY.roundToPx()
    }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int = heightFor(measurables, width)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int = heightFor(measurables, width)
}

/**
 * 図の箱: 幅いっぱいに、幅で決まる高さ（[heatmapHeight]）を取る。中の図はその大きさにし、吹き出しは中身の大きさで左上に置く
 * （場所は吹き出しが動かす）。ホームの格子がタイルの高さを聞いたときも、同じ高さを答える。
 */
private object HeatGridPolicy : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val width = constraints.maxWidth
        val height = heatmapHeight(width.toDp().value).dp.roundToPx()
        val placeables = measurables.mapIndexed { i, m ->
            if (i == 0) m.measure(Constraints.fixed(width, height)) else m.measure(Constraints())
        }
        return layout(width, height) { placeables.forEach { it.place(0, 0) } }
    }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        heatmapHeight(width.toDp().value).dp.roundToPx()

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        heatmapHeight(width.toDp().value).dp.roundToPx()
}

/**
 * 選んだマスの上（上の行で入らなければ下）に出す吹き出し（Web の `Tooltip`）。[at] はマスの上の辺の真ん中で、null なら薄くして消す。
 * 横は図の幅 [boundsWidth] に収める。出したときはその場所に置き、選ぶマスが変わるとばねで動く。
 */
@Composable
private fun HeatTooltip(at: Offset?, boundsWidth: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    val x = remember { Animatable(0f) }
    val y = remember { Animatable(0f) }
    var seen by remember { mutableStateOf(false) }
    val w = if (size.width > 0) size.width / density.density else TipFallback.width
    val h = if (size.height > 0) size.height / density.density else TipFallback.height
    val tx = at?.let { (it.x - w / 2).coerceIn(0f, maxOf(0f, boundsWidth - w)) }
    val ty = at?.let { if (it.y - h - 12 < 0) it.y + 18 else it.y - h - 12 }
    LaunchedEffect(tx, ty) {
        if (tx == null || ty == null) {
            seen = false
            return@LaunchedEffect
        }
        if (seen) {
            coroutineScope {
                launch { x.animateTo(tx, TipSpring) }
                launch { y.animateTo(ty, TipSpring) }
            }
        } else {
            x.snapTo(tx)
            y.snapTo(ty)
            seen = true
        }
    }
    val alpha by animateFloatAsState(
        if (at != null) 1f else 0f,
        tween(if (GashoTheme.reduceMotion) 0 else 140, easing = EaseOut),
        label = "tipAlpha",
    )
    if (alpha <= 0f && at == null) return
    val shape = RoundedCornerShape(Radius.xl)
    Column(
        Modifier
            .offset { IntOffset((x.value * density.density).roundToInt(), (y.value * density.density).roundToInt()) }
            .onSizeChanged { size = it }
            .alpha(alpha)
            .clearAndSetSemantics { }
            .widthIn(min = 112.dp)
            .shadow(8.dp, shape, clip = false, ambientColor = GashoTheme.tailwind.black, spotColor = GashoTheme.tailwind.black)
            .ring(GashoTheme.tailwind.white.copy(alpha = 0.07f), Radius.xl)
            .background(GashoTheme.tailwind.neutral900.copy(alpha = 0.95f), shape)
            .padding(horizontal = Space.s3, vertical = Space.s2),
    ) {
        content()
    }
}

/** 段階の見本（`mt-3 flex items-center justify-end gap-2 text-[11.5px]`）: 「少ない」、5 つの色、「多い」。 */
@Composable
private fun Legend() {
    val fills = levelFills()
    val style = textOf(11.5.sp)
    val color = GashoTheme.tailwind.neutral500
    Row(
        Modifier.fillMaxWidth().padding(top = Space.s3).clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(Space.s2, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("少ない", style = style, color = color)
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (f in fills) Box(Modifier.size(11.dp).background(f, RoundedCornerShape(3.dp)))
        }
        Text("多い", style = style, color = color)
    }
}

/** 段階ごとの色（暗い地の `LEVEL_FILLS`）: 使っていない日は白の 6%、使った日は量が多いほど地から遠い青。 */
@Composable
private fun levelFills(): List<Color> {
    val t = GashoTheme.tailwind
    return listOf(t.white.copy(alpha = 0.06f), t.blue900, t.blue700, t.blue500, t.blue300)
}
