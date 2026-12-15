// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.animation.core.SpringSpec
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.webSpring
import kotlin.math.ceil
import kotlin.math.min

/**
 * 並べ替えの値と計算（Web の `lib/sortable.ts`）。縦の並び（[ReorderableColumn]）と、ホームのタイルの格子で同じものを使う。
 */
object Sortable {
    /** 並びが変わったものが新しい場所へ滑るときと、離したものが落ち着くときのばね（`SORT_SPRING`）。 */
    val spring: SpringSpec<Float> = webSpring(stiffness = 520f, damping = 44f, mass = 0.8f)

    /** 押してからこれだけ動いたら、並べ替えを始める（`DRAG_THRESHOLD`）。 */
    val dragThreshold: Dp = 4.dp

    /** 並びを変えるのは、多くてもこの間隔に 1 回（`MOVE_INTERVAL`。境目で指が震えても、並びが行き来しない）。 */
    const val MOVE_INTERVAL_MS: Long = 60L

    /** 見えている所の上下の端からこの距離に指があると、スクロールする（`SCROLL_EDGE`。端に近いほど速い）。 */
    val scrollEdge: Dp = 56.dp

    /** 端でのスクロールの速さ（`SCROLL_SPEED`: 1 コマ（60 分の 1 秒）に 18px）。 */
    val scrollSpeed: Dp = 18.dp

    /** 動かしたあとに読み上げる文（`announce`）。[index] は 0 から。 */
    fun announcement(label: String, index: Int, count: Int): String = "「$label」を ${index + 1} 番目に移動しました（全 $count 件）"

    /**
     * 指の縦の位置 [pointer] が、見えている所（[top]〜[bottom]）の上下の端に近いときに、スクロールする量（Web の `autoScroll`）。
     * 上の端なら負、下の端なら正、端から遠ければ 0。[edge]・[speed] は [scrollEdge]・[scrollSpeed] の px、[elapsedMs] は前のコマからの時間。
     */
    fun autoScrollDelta(pointer: Float, top: Float, bottom: Float, edge: Float, speed: Float, elapsedMs: Long): Float {
        val height = bottom - top
        if (height <= 0f) return 0f
        val e = min(edge, height / 4)
        val perFrame = speed * elapsedMs / 16.667f
        val above = top + e - pointer
        val below = pointer - (bottom - e)
        return when {
            above > 0 -> -ceil(min(1f, above / e) * perFrame)
            below > 0 -> ceil(min(1f, below / e) * perFrame)
            else -> 0f
        }
    }
}
