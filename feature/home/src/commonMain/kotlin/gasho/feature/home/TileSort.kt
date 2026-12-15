// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Sortable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** 格子に置くタイル: id、読み上げる名前（「トークン」）、取る列と行、中身。 */
internal class BentoTile(val id: String, val name: String, val span: TileSpan, val content: @Composable () -> Unit)

/** [BentoGrid] のタイルを描くときに使うもの（Web の `BentoItem` が受け取る `sort`）。 */
internal interface TileSortScope {
    /** 押して動かすと、[id] のタイルを動かすつまみにする。つまみに触れた指では、ホームをスクロールしない（Web の `touch-none`）。 */
    fun Modifier.dragHandle(id: String): Modifier

    /** 読み上げで [id] のタイルを動かす操作（Web のつまみの矢印キー・Home・End）。 */
    fun moveActions(id: String): List<CustomAccessibilityAction>

    /** 動かしているタイルが、置く場所から離れている距離（px）。置く場所に出す破線の枠を、タイルの中から戻すのに使う。 */
    fun liftOffset(id: String): Offset
}

/**
 * タイルの格子（Web の `grid gap-3` と、`lib/sortable.ts` の `useSortable` の `mode: "grid"`）。[tiles] をその順に [bentoPlaces] で置く。
 *
 * - つまみ（[TileSortScope.dragHandle]）を押して 4dp 動かすと、そのタイルが指について動き（タイルの並ぶ範囲の中で）、指の下のタイルの
 *   前半なら前に、後半なら後ろに入る（[gridIndex]。動かし始めたときの場所で決める）。ほかのタイルは新しい場所へ滑る。
 * - 指がホームの見えている所の上下の端に近づくと、[scrollState] をスクロールする。
 * - 離すと、そのタイルが新しい場所へ滑り、並びが変わっていれば [onReorder] に新しい並びの id を渡し、読み上げで知らせる。
 * - 並びや高さが変わって場所が動いたタイルも、新しい場所へ滑る（Web の `layout="position"`）。動きを減らす設定では、滑らせずに置く。
 *
 * 動かしているタイルは [content] の `lifted` が true になる。
 */
@Composable
internal fun BentoGrid(
    tiles: List<BentoTile>,
    columns: Int,
    gap: Dp,
    onReorder: (ids: List<String>) -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState? = null,
    content: @Composable TileSortScope.(tile: BentoTile, lifted: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state = remember { TileSortState(scope) }
    val byId = tiles.associateBy { it.id }
    state.onReorder = onReorder
    state.label = { id -> byId[id]?.name ?: id }
    state.reduce = GashoTheme.reduceMotion
    state.scrollState = scrollState
    state.density = LocalDensity.current
    state.sync(tiles.map { it.id })
    Box(modifier) {
        Layout(
            modifier = Modifier.onPlaced { state.coordinates = it },
            content = {
                // 組み立ての順は、動かしているあいだ変えない（子の並びの中で部品が移ると、指の操作が取り消される）。
                for (id in state.composed) {
                    val tile = byId[id] ?: continue
                    key(id) {
                        Box(Modifier.bringIntoViewRequester(state.requester(id))) { state.content(tile, state.dragging == id) }
                    }
                }
            },
        ) { measurables, constraints ->
            val composed = state.composed.filter { it in byId }
            val measurableOf = composed.zip(measurables).toMap()
            // 置くのは、今の並びの順。
            val shown = state.order.filter { it in measurableOf }
            val places = bentoPlaces(shown.map { byId.getValue(it).span }, columns, gap.roundToPx(), constraints.maxWidth) { i, w ->
                measurableOf.getValue(shown[i]).maxIntrinsicHeight(w)
            }
            val placeables = shown.mapIndexed { i, id ->
                val r = places.rects[i]
                measurableOf.getValue(id).measure(Constraints.fixed(r.width, r.height))
            }
            state.laidOut(shown, places.rects, constraints.maxWidth)
            layout(constraints.maxWidth, places.height) {
                shown.forEachIndexed { i, id ->
                    val r = places.rects[i]
                    state.placed(id, r)
                    // 動かしているタイルと、離して滑っているタイルを、ほかのタイルの上に描く。
                    val above = state.dragging == id || state.settling == id
                    placeables[i].placeWithLayer(r.left, r.top, zIndex = if (above) 1f else 0f) {
                        val o = if (state.dragging == id) state.liftOffset(id) else state.slideOf(id)
                        translationX = o.x
                        translationY = o.y
                    }
                }
                state.forgetGone(shown)
            }
        }
        // 読み上げで、動かした結果を知らせる（Web の `aria-live="polite"` の段落）。
        Box(
            Modifier.size(1.dp).clearAndSetSemantics {
                liveRegion = LiveRegionMode.Polite
                if (state.announcement.isNotEmpty()) contentDescription = state.announcement
            },
        )
    }
}

@Stable
private class TileSortState(private val scope: CoroutineScope) : TileSortScope {
    var order by mutableStateOf(emptyList<String>())

    /** タイルを組み立てる順（動かしていないあいだは [order] と同じ）。 */
    var composed by mutableStateOf(emptyList<String>())
    var dragging by mutableStateOf<String?>(null)
    var settling by mutableStateOf<String?>(null)
    var announcement by mutableStateOf("")
    lateinit var onReorder: (List<String>) -> Unit
    lateinit var label: (String) -> String
    var reduce = false
    var scrollState: ScrollState? = null
    var density: Density = Density(1f)
    var coordinates: LayoutCoordinates? = null

    /**
     * 今の並びで置いたタイルの場所（格子の左上から、px）と、格子の幅。破線の枠（[liftOffset]）は描くときにこれを読むので、状態にする。
     * 並びが変わって指が止まっていても、枠が新しい場所へ移る（同じ場所なら描き直さない）。
     */
    private var rects by mutableStateOf(emptyMap<String, IntRect>())
    private var gridWidth = 0

    /** 指の位置（格子の左上から、px）。動かしているあいだだけ使う。 */
    private var pointer by mutableStateOf(Offset.Zero)

    /** つまみを押した所の、タイルの左上からの位置（Web の `grab`）。 */
    private var grab = Offset.Zero

    /** 動かし始めたときの並びと、そのときのタイルの場所（その並びの順）。行き先はこれで決める（[gridIndex]）。 */
    private var before = emptyList<String>()
    private var places = emptyList<Rect>()
    private var lastMove = Long.MIN_VALUE / 2
    private var lastFrame = 0L
    private var ticker: Job? = null

    /** 離したタイルの、離したときに見えていた左上。次に置いたときに、そこから新しい場所へ滑らせる。 */
    private var dropped: Pair<String, Offset>? = null
    private val placedAt = mutableMapOf<String, IntRect>()
    private val slides = mutableStateMapOf<String, Pair<Animatable<Float, AnimationVector1D>, Animatable<Float, AnimationVector1D>>>()
    private val requesters = mutableMapOf<String, BringIntoViewRequester>()
    private val handles = mutableMapOf<String, LayoutCoordinates>()

    fun requester(id: String): BringIntoViewRequester = requesters.getOrPut(id) { BringIntoViewRequester() }

    /** 渡された並び [ids] にする。動かしているあいだは、今の並びを保ち、増えたタイルを先頭に出し、消えたタイルを外す。 */
    fun sync(ids: List<String>) {
        val id = dragging
        if (id == null || id !in ids) {
            if (id != null) {
                stopTicker()
                dragging = null
            }
            if (order != ids) order = ids
            if (composed != ids) composed = ids
            return
        }
        val kept = order.toSet()
        val next = ids.filter { it !in kept } + order.filter { it in ids }
        if (next != order) order = next
        val built = composed.filter { it in ids } + ids.filter { it !in composed }
        if (built != composed) composed = built
    }

    fun laidOut(shown: List<String>, placed: List<IntRect>, width: Int) {
        rects = shown.zip(placed).toMap()
        gridWidth = width
    }

    /**
     * 置いた場所を覚え、前と違えば、前に見えていた場所から新しい場所へ滑らせる（Web の `layout="position"`）。
     * 離したタイルは、離したときに見えていた場所から滑らせる。動かしているタイルは、指についているので滑らせない。
     */
    fun placed(id: String, r: IntRect) {
        val before = placedAt.put(id, r)
        val drop = dropped
        if (drop != null && drop.first == id) {
            dropped = null
            slideFrom(id, drop.second, r.topLeft.toOffset()) { if (settling == id) settling = null }
            return
        }
        if (before == null || before.topLeft == r.topLeft || id == dragging) return
        slideFrom(id, before.topLeft.toOffset() + slideOf(id), r.topLeft.toOffset())
    }

    fun forgetGone(shown: List<String>) {
        val keep = shown.toSet()
        placedAt.keys.retainAll(keep)
        slides.keys.retainAll(keep)
        requesters.keys.retainAll(keep)
        handles.keys.retainAll(keep)
    }

    fun slideOf(id: String): Offset = slides[id]?.let { (x, y) -> Offset(x.value, y.value) } ?: Offset.Zero

    /** 動かしているタイルの見えている左上（タイルの並ぶ範囲の中に収める。Web の `follow`）。 */
    private fun shownTopLeft(id: String): Offset {
        val box = rects[id] ?: return Offset.Zero
        if (rects.isEmpty()) return box.topLeft.toOffset()
        val left = rects.values.minOf { it.left }.toFloat()
        val top = rects.values.minOf { it.top }.toFloat()
        val right = rects.values.maxOf { it.right }.toFloat()
        val bottom = rects.values.maxOf { it.bottom }.toFloat()
        val at = pointer - grab
        return Offset(
            at.x.coerceIn(left, maxOf(left, right - box.width)),
            at.y.coerceIn(top, maxOf(top, bottom - box.height)),
        )
    }

    override fun liftOffset(id: String): Offset {
        if (dragging != id) return Offset.Zero
        val box = rects[id] ?: return Offset.Zero
        return shownTopLeft(id) - box.topLeft.toOffset()
    }

    /** [id] のタイルを、見えている左上 [visual] から、置いた場所 [to] へ滑らせる。動きを減らす設定では、すぐに置く。 */
    private fun slideFrom(id: String, visual: Offset, to: Offset, onEnd: () -> Unit = {}) {
        val (x, y) = slides.getOrPut(id) { Animatable(0f) to Animatable(0f) }
        val d = visual - to
        scope.launch {
            if (reduce || d == Offset.Zero) {
                x.snapTo(0f)
                y.snapTo(0f)
            } else {
                x.snapTo(d.x)
                y.snapTo(d.y)
                val ax = launch { x.animateTo(0f, Sortable.spring) }
                val ay = launch { y.animateTo(0f, Sortable.spring) }
                ax.join()
                ay.join()
            }
            onEnd()
        }
    }

    private fun start(id: String, downInGrid: Offset): Boolean {
        val box = rects[id]
        if (dragging != null || id !in order || box == null) return false
        before = order
        places = order.map { o -> rects[o]?.let { Rect(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) } ?: Rect.Zero }
        // 離して落ち着く途中のタイルは、すぐに場所に置く。
        settling?.let { slides[it] }?.let { (sx, sy) ->
            scope.launch {
                sx.snapTo(0f)
                sy.snapTo(0f)
            }
        }
        grab = downInGrid - box.topLeft.toOffset()
        pointer = downInGrid
        lastMove = Long.MIN_VALUE / 2
        dragging = id
        settling = null
        dropped = null
        lastFrame = 0L
        ticker = scope.launch {
            while (true) withFrameMillis(::tick)
        }
        return true
    }

    /** 1 コマごとに: 端ならホームをスクロールし、並びを変える（Web の `tick`）。 */
    private fun tick(now: Long) {
        if (dragging == null) return
        val elapsed = if (lastFrame == 0L) 16L else (now - lastFrame).coerceIn(1L, 50L)
        lastFrame = now
        autoScroll(elapsed)
        if (now - lastMove >= Sortable.MOVE_INTERVAL_MS && reorder()) lastMove = now
    }

    /** 指の位置から、動かし始めたときの場所で行き先を決めて、並びを変える（Web の `reorder` の grid）。変えたら true。 */
    private fun reorder(): Boolean {
        val id = dragging ?: return false
        val from = before.indexOf(id)
        if (from < 0) return false
        val to = gridIndex(places, from, pointer, gridWidth.toFloat()) ?: return false
        val next = before.toMutableList().apply { add(to, removeAt(from)) }
        if (next == order) return false
        order = next
        return true
    }

    /** 指がホームの見えている所の上下の端に近ければ、スクロールし、タイルを指についていかせる（Web の `autoScroll`）。 */
    private fun autoScroll(elapsedMs: Long) {
        val scroll = scrollState ?: return
        val coords = coordinates?.takeIf { it.isAttached } ?: return
        val visible = coords.boundsInRoot()
        val y = coords.localToRoot(pointer).y
        val delta = with(density) {
            Sortable.autoScrollDelta(y, visible.top, visible.bottom, Sortable.scrollEdge.toPx(), Sortable.scrollSpeed.toPx(), elapsedMs)
        }
        if (delta == 0f) return
        // ホームが動いた分、指の下の場所も格子の中で動く。
        pointer += Offset(0f, scroll.dispatchRawDelta(delta))
    }

    private fun end() {
        val id = dragging ?: return
        stopTicker()
        val shown = shownTopLeft(id)
        val next = order
        val old = before
        dragging = null
        composed = next
        settling = id
        dropped = id to shown
        // 動かさなければ並んでいたはずの並び（増えたタイルは先頭、消えたタイルは外す）と比べて、人が動かしたときだけ知らせる。
        val placedIds = old.toSet()
        val now = next.toSet()
        val stayed = next.filter { it !in placedIds } + old.filter { it in now }
        if (next != stayed) {
            onReorder(next)
            announce(id, next)
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    private fun announce(id: String, inOrder: List<String>) {
        announcement = Sortable.announcement(label(id), inOrder.indexOf(id), inOrder.size)
    }

    /** 読み上げの操作で [id] を [to] 番目（0 から）に動かす（Web の `moveTo`）。動かしたタイルを画面に入れる。 */
    private fun moveTo(id: String, to: Int): Boolean {
        if (dragging != null) return false
        val from = order.indexOf(id)
        val at = to.coerceIn(0, order.size - 1)
        if (from < 0 || from == at) return false
        order = order.toMutableList().apply { add(at, removeAt(from)) }
        composed = order
        onReorder(order)
        announce(id, order)
        scope.launch {
            // 新しい場所に置いてから。
            withFrameMillis { }
            requesters[id]?.bringIntoView()
        }
        return true
    }

    /** つまみの上の位置 [p] を、格子の座標にする（タイルは指について動くので、動かない格子の座標で比べる）。 */
    private fun inGrid(id: String, p: Offset): Offset? {
        val grid = coordinates?.takeIf { it.isAttached } ?: return null
        val handle = handles[id]?.takeIf { it.isAttached } ?: return null
        return grid.localPositionOf(handle, p)
    }

    override fun Modifier.dragHandle(id: String): Modifier =
        onPlaced { handles[id] = it }.pointerInput(id) {
            val threshold = Sortable.dragThreshold.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val downAt = inGrid(id, down.position)
                // 格子の座標が取れないときは、つまみの上の差を足していく。
                var summed = Offset.Zero
                var started = false
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        summed += change.positionChange()
                        val at = inGrid(id, change.position)
                        val moved = if (at != null && downAt != null) at - downAt else summed
                        if (!started && moved.getDistance() >= threshold) {
                            started = downAt != null && start(id, downAt)
                            if (!started) break
                        }
                        if (started && at != null) pointer = at
                    }
                } finally {
                    // 離したときも、指の操作が取り消されたときも、見えている並びにする（Web は `pointercancel` でも置く）。
                    if (started) end()
                }
            }
        }

    override fun moveActions(id: String): List<CustomAccessibilityAction> {
        val i = order.indexOf(id)
        val last = order.size - 1
        if (i < 0) return emptyList()
        return buildList {
            if (i > 0) {
                add(CustomAccessibilityAction("前に移す") { moveTo(id, i - 1) })
                add(CustomAccessibilityAction("先頭に移す") { moveTo(id, 0) })
            }
            if (i < last) {
                add(CustomAccessibilityAction("後ろに移す") { moveTo(id, i + 1) })
                add(CustomAccessibilityAction("最後に移す") { moveTo(id, last) })
            }
        }
    }
}

private fun IntOffset.toOffset(): Offset = Offset(x.toFloat(), y.toFloat())
