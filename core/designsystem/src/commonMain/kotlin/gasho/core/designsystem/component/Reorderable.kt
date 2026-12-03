package gasho.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.min

/** 行が新しい場所へ滑るときのばね（Web の `SORT_SPRING`: stiffness 520、damping 44、mass 0.8）。 */
private val SortSpring = spring<Float>(dampingRatio = 1.079f, stiffness = 650f)

/** 押してからこれだけ動いたら、並べ替えを始める（Web の `DRAG_THRESHOLD`）。 */
private val DragThreshold = 4.dp

/** 並びを変えるのは、多くてもこの間隔に 1 回（Web の `MOVE_INTERVAL`。境目で指が震えても、並びが行き来しない）。 */
private const val MOVE_INTERVAL_MS = 60L

/** 一覧の上下の端からこの距離に指があると、一覧をスクロールする（Web の `SCROLL_EDGE`。端に近いほど速い）。 */
private val ScrollEdge = 56.dp

/** 端でのスクロールの速さ（Web の `SCROLL_SPEED`: 1 コマ（60 分の 1 秒）に 18px）。 */
private val ScrollSpeed = 18.dp

/** [ReorderableColumn] の行を描くときに使えるもの。 */
interface ReorderScope {
    /** 押して動かすと、[key] の行を動かすつまみにする（Web の `data-sort-handle`）。 */
    fun Modifier.dragHandle(key: String): Modifier

    /** 読み上げで [key] の行を 1 つ上・下へ動かす操作（Web の Alt+↑↓）。行のボタンの `customActions` に渡す。 */
    fun moveActions(key: String): List<CustomAccessibilityAction>
}

/**
 * 並べ替えのできる縦の並び（Web の `lib/sortable.ts` の `useSortable` の `mode: "list"`）。[items] を [gap] 空けて並べる。
 *
 * - つまみ（[ReorderScope.dragHandle]）を押して 4dp 動かすと、その行が指の下について動き（並びの上端から下端まで）、
 *   行の上端が上の行の真ん中を越えるか、下端が下の行の真ん中を越えると、ほかの行がよける。
 * - 指が一覧の上下の端に近づくと、[scrollState] の一覧をスクロールする。
 * - 離すと、その行が新しい場所へ滑り、並びが変わっていれば [onReorder] に新しい並びの key を渡し、読み上げで
 *   「「[label]」を N 番目に移動しました（全 M 件）」と知らせる。
 * - 行が増えた・消えた・高さが変わったときも、ほかの行は新しい場所へ滑る（Web の `layout="position"`）。
 *   動きを減らす設定では、滑らせずに置く。
 *
 * 動かしている行は [content] の `lifted` が true になる（影を付けるなど）。動かしているあいだに増えた行は先頭に出し、
 * 消えた行は外す。動かしている行が消えたら、並べ替えをやめる。
 */
@Composable
fun <T> ReorderableColumn(
    items: List<T>,
    key: (T) -> String,
    label: (T) -> String,
    onReorder: (keys: List<String>) -> Unit,
    modifier: Modifier = Modifier,
    gap: Dp = 0.dp,
    scrollState: ScrollState? = null,
    content: @Composable ReorderScope.(item: T, lifted: Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state = remember { ReorderState(scope) }
    val byKey = items.associateBy(key)
    state.onReorder = onReorder
    state.label = { id -> byKey[id]?.let(label) ?: id }
    state.reduce = GashoTheme.reduceMotion
    state.scrollState = scrollState
    state.density = LocalDensity.current
    state.sync(items.map(key))
    Box(modifier) {
        Layout(
            modifier = Modifier.onPlaced { state.coordinates = it },
            content = {
                // 組み立ての順は、動かしているあいだ変えない（子の並びの中で部品が移ると、指の操作が取り消される）。
                for (id in state.composed) {
                    val item = byKey[id] ?: continue
                    key(id) {
                        Box(Modifier.bringIntoViewRequester(state.requester(id))) { state.content(item, state.dragging == id) }
                    }
                }
            },
        ) { measurables, constraints ->
            val gapPx = gap.roundToPx()
            state.gap = gapPx
            val composed = state.composed.filter { it in byKey }
            val byId = composed.zip(measurables.map { it.measure(constraints.copy(minHeight = 0)) }).toMap()
            // 置くのは、今の並びの順。
            val shown = state.order.filter { it in byId }
            shown.forEach { id -> state.heights[id] = byId.getValue(id).height }
            val placeables = shown.map(byId::getValue)
            val width = placeables.maxOfOrNull { it.width }?.coerceAtLeast(constraints.minWidth) ?: constraints.minWidth
            val height = placeables.sumOf { it.height } + gapPx * (placeables.size - 1).coerceAtLeast(0)
            state.total = height
            layout(width, height.coerceAtLeast(constraints.minHeight)) {
                var y = 0
                shown.forEach { id ->
                    val p = byId.getValue(id)
                    val top = y
                    state.placed(id, top)
                    // 動かしている行と、離して滑っている行を、ほかの行の上に描く。
                    val above = state.dragging == id || state.settling == id
                    p.placeRelativeWithLayer(0, top, zIndex = if (above) 1f else 0f) {
                        translationY = if (state.dragging == id) state.liftedTop() - top else state.slideOf(id)
                    }
                    y += p.height + gapPx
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
private class ReorderState(private val scope: CoroutineScope) : ReorderScope {
    var order by mutableStateOf(emptyList<String>())

    /** 行を組み立てる順（動かしていないあいだは [order] と同じ）。 */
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
    val heights = mutableMapOf<String, Int>()
    var gap = 0
    var total = 0

    /** つまみを押した位置の、並びの中での上からの距離（自動スクロールで、指の位置に使う）。 */
    private var grab = 0f
    private var dragDelta by mutableFloatStateOf(0f)
    private var startTop = 0f
    private var startOrder = emptyList<String>()
    private var lastMove = Long.MIN_VALUE / 2
    private var lastFrame = 0L
    private var ticker: Job? = null
    private val placedTops = mutableMapOf<String, Int>()
    private val slides = mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>()
    private val requesters = mutableMapOf<String, BringIntoViewRequester>()
    private val handles = mutableMapOf<String, LayoutCoordinates>()

    fun requester(id: String): BringIntoViewRequester = requesters.getOrPut(id) { BringIntoViewRequester() }

    /**
     * 渡された並び [ids] にする。動かしているあいだは、今の並びを保ち、増えた行を先頭に出し、消えた行を外す
     * （Web の `useSortable` の `order`）。動かしている行が消えたら、やめる。
     */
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

    fun topOf(id: String, inOrder: List<String> = order): Float {
        var top = 0f
        for (o in inOrder) {
            if (o == id) return top
            top += (heights[o] ?: 0) + gap
        }
        return top
    }

    private fun middleOf(id: String): Float = topOf(id) + (heights[id] ?: 0) / 2f

    /** 動かしている行の上端（並びの上端から下端までに収める。Web の `follow`）。 */
    fun liftedTop(): Float {
        val h = heights[dragging] ?: 0
        return (startTop + dragDelta).coerceIn(0f, (total - h).toFloat().coerceAtLeast(0f))
    }

    fun slideOf(id: String): Float = slides[id]?.value ?: 0f

    /**
     * 並べた場所を覚え、前と違えば、前に見えていた場所から新しい場所へ滑らせる（Web の `layout="position"`）。
     * 動かしている行は、指についているので滑らせない。
     */
    fun placed(id: String, top: Int) {
        val before = placedTops.put(id, top) ?: return
        if (before == top || id == dragging) return
        slideFrom(id, before.toFloat() + slideOf(id), top.toFloat())
    }

    fun forgetGone(shown: List<String>) {
        val keep = shown.toSet()
        placedTops.keys.retainAll(keep)
        heights.keys.retainAll(keep)
        slides.keys.retainAll(keep)
        requesters.keys.retainAll(keep)
        handles.keys.retainAll(keep)
    }

    /** [id] の行を、見えている上端 [visual] から、並びの場所 [to] へ滑らせる。動きを減らす設定では、すぐに置く。 */
    private fun slideFrom(id: String, visual: Float, to: Float, onEnd: () -> Unit = {}) {
        val anim = slides.getOrPut(id) { Animatable(0f) }
        if (reduce || visual == to) {
            scope.launch {
                anim.snapTo(0f)
                onEnd()
            }
            return
        }
        scope.launch {
            anim.snapTo(visual - to)
            anim.animateTo(0f, SortSpring)
            onEnd()
        }
    }

    private fun start(id: String, downInColumn: Float?): Boolean {
        if (dragging != null || id !in order) return false
        startOrder = order
        startTop = topOf(id) + slideOf(id)
        grab = (downInColumn ?: (startTop + (heights[id] ?: 0) / 2f)) - startTop
        dragDelta = 0f
        lastMove = Long.MIN_VALUE / 2
        dragging = id
        settling = null
        lastFrame = 0L
        ticker = scope.launch {
            while (true) withFrameMillis(::tick)
        }
        return true
    }

    /** 押した所から指が動いた分 [dy]（並びの座標で。一覧のスクロールで並びが動いた分を含む）。 */
    private fun dragTo(dy: Float) {
        if (dragging == null) return
        dragDelta = dy
    }

    /** 1 コマごとに: 端なら一覧をスクロールし、並びを変える（Web の `tick`）。 */
    private fun tick(now: Long) {
        if (dragging == null) return
        val elapsed = if (lastFrame == 0L) 16L else (now - lastFrame).coerceIn(1L, 50L)
        lastFrame = now
        autoScroll(elapsed)
        if (now - lastMove >= MOVE_INTERVAL_MS && reorder()) lastMove = now
    }

    /** 動かしている行の場所から、並びの中の場所を決めて移す（Web の `listIndex`）。移したら true。 */
    private fun reorder(): Boolean {
        val id = dragging ?: return false
        val from = order.indexOf(id)
        if (from < 0) return false
        val top = liftedTop()
        var to = from
        while (to > 0 && top < middleOf(order[to - 1])) to--
        if (to == from) {
            val bottom = top + (heights[id] ?: 0)
            while (to < order.size - 1 && bottom > middleOf(order[to + 1])) to++
        }
        if (to == from) return false
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        return true
    }

    /** 指が一覧の見えている所の上下の端に近ければ、一覧をスクロールし、行を指についていかせる（Web の `autoScroll`）。 */
    private fun autoScroll(elapsedMs: Long) {
        val scroll = scrollState ?: return
        val coords = coordinates?.takeIf { it.isAttached } ?: return
        val visible = coords.boundsInRoot()
        if (visible.height <= 0f) return
        val pointer = coords.localToRoot(Offset(0f, startTop + dragDelta + grab)).y
        val edge = min(with(density) { ScrollEdge.toPx() }, visible.height / 4)
        val perFrame = with(density) { ScrollSpeed.toPx() } * elapsedMs / 16.667f
        val speed = { depth: Float -> ceil(min(1f, depth / edge) * perFrame) }
        val above = visible.top + edge - pointer
        val below = pointer - (visible.bottom - edge)
        val delta = when {
            above > 0 -> -speed(above)
            below > 0 -> speed(below)
            else -> return
        }
        // 一覧が動いた分、指の下の行も並びの中で動く。
        dragDelta += scroll.dispatchRawDelta(delta)
    }

    private fun end() {
        val id = dragging ?: return
        stopTicker()
        // 離したときの場所でも並びを決める（コマを待たずに離したとき）。
        reorder()
        finish(id, keep = true)
    }

    private fun cancel() {
        val id = dragging ?: return
        stopTicker()
        finish(id, keep = false)
    }

    private fun finish(id: String, keep: Boolean) {
        val visual = liftedTop()
        val before = startOrder
        if (!keep) order = order.filter { it !in before } + before.filter { it in order }
        val next = order
        dragging = null
        composed = next
        settling = id
        placedTops[id] = topOf(id).toInt()
        slideFrom(id, visual, topOf(id)) { if (settling == id) settling = null }
        if (!keep) return
        // 動かさなければ並んでいたはずの並び（増えた行は先頭、消えた行は外す）と比べて、人が動かしたときだけ知らせる。
        val placed = before.toSet()
        val now = next.toSet()
        val stayed = next.filter { it !in placed } + before.filter { it in now }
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
        announcement = "「${label(id)}」を ${inOrder.indexOf(id) + 1} 番目に移動しました（全 ${inOrder.size} 件）"
    }

    /** 読み上げの操作で 1 つ動かす（Web の `moveTo`）。動かした行を画面に入れる。 */
    private fun move(id: String, by: Int): Boolean {
        if (dragging != null) return false
        val i = order.indexOf(id)
        val to = i + by
        if (i < 0 || to !in order.indices) return false
        order = order.toMutableList().apply { add(to, removeAt(i)) }
        composed = order
        onReorder(order)
        announce(id, order)
        scope.launch {
            // 新しい場所に並べてから。
            withFrameMillis { }
            requesters[id]?.bringIntoView()
        }
        return true
    }

    /**
     * つまみの上の位置 [p] を、並びの座標にする。行は指について動くので、つまみの上の位置どうしの差は、指の動きから
     * 行の動きを引いたものになる。動かない並びの座標で比べる。
     */
    private fun inColumn(key: String, p: Offset): Offset? {
        val column = coordinates?.takeIf { it.isAttached } ?: return null
        val handle = handles[key]?.takeIf { it.isAttached } ?: return null
        return column.localPositionOf(handle, p)
    }

    override fun Modifier.dragHandle(key: String): Modifier =
        onPlaced { handles[key] = it }.pointerInput(key) {
            val threshold = DragThreshold.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val downAt = inColumn(key, down.position)
                // 並びの座標が取れないときは、つまみの上の差を足していく。
                var summed = Offset.Zero
                var started = false
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            if (started) end()
                            started = false
                            break
                        }
                        summed += change.positionChange()
                        val at = inColumn(key, change.position)
                        val moved = if (at != null && downAt != null) at - downAt else summed
                        // つまみに触れた指で、一覧をスクロールしない・ドロワーを動かさない（Web の `touch-action: none`）。
                        change.consume()
                        if (!started && moved.getDistance() >= threshold) {
                            started = start(key, downAt?.y)
                            if (!started) break
                        }
                        // 押した所から動いた分（動き始めの 4dp を含む）、行を指の下に動かす。
                        if (started) dragTo(moved.y)
                    }
                } finally {
                    if (started) cancel()
                }
            }
        }

    override fun moveActions(key: String): List<CustomAccessibilityAction> {
        val i = order.indexOf(key)
        return buildList {
            if (i > 0) add(CustomAccessibilityAction("上に移す") { move(key, -1) })
            if (i in 0 until order.size - 1) add(CustomAccessibilityAction("下に移す") { move(key, 1) })
        }
    }
}
