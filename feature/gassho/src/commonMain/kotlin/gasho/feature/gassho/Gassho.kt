// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.gassho

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Web の `lib/gassho.ts` の写し（Gasho.Web de26cba）。ドロワーのロゴを 1〜3 秒あけて 3 回押すと、ロゴの 🙏 が暗くした画面の
// 真ん中へ動く。長押しすると、🙏 の左右の半分（両手）が震えながら離れ、5 秒で画面の端に着く。離すと拍手をして手が戻り、
// 1 秒後に端末のブラウザーで Gasho のサイトを開く。Web の px は、アプリの dp にする。

/** 合掌の画面を開くまでにロゴを押す回数と、押す間隔（前に押してから 1 秒以上 3 秒未満）。 */
const val TAPS = 3
const val TAP_GAP_MIN_MS = 1000L
const val TAP_GAP_MAX_MS = 3000L

/** 両手が画面の端まで離れるのにかかる時間（同じ速さで離れる）。 */
const val HOLD_TO_EDGE_MS = 5000

/** これより短く押して離したら、拍手をせずに手を戻す。 */
const val MIN_HOLD_MS = 500L

/** 拍手からサイトを開くまで。 */
const val OPEN_AFTER_CLAP_MS = 1000L

/** 🙏 がロゴから画面の真ん中へ動く時間と、着いてから画面を暗くする時間。 */
const val FLIGHT_MS = 800
const val DIM_MS = 300

/** 押しているあいだ、手の震えを変える間隔（1 秒に 30 回ほど）。 */
const val SHAKE_MS = 33L

private fun unit(value: Float): Float = value.coerceIn(0f, 1f)

/** 続けて押したロゴの回数と、最後に押した時刻（ミリ秒）。 */
data class Taps(val count: Int, val at: Long)

/** 合掌の画面を開くときの、ロゴの 🙏 の真ん中（画面の根からの px）と、字の大きさ。 */
data class GasshoFrom(val center: Offset, val size: Dp)

/** [now] に押したあとの回数。前に押してから間隔の中なら 1 つ増やし、そうでなければ、これから数え直す。 */
fun countTap(last: Taps?, now: Long): Taps {
    if (last != null && last.count < TAPS) {
        val gap = now - last.at
        if (gap >= TAP_GAP_MIN_MS && gap < TAP_GAP_MAX_MS) return Taps(last.count + 1, now)
    }
    return Taps(1, now)
}

/** 離し切ったときに、それぞれの手が動く距離。手の外側が画面の端に着く（🙏 は字の大きさ [glyphSize] ほどの幅で描かれる）。 */
fun edgeDistance(screenWidth: Float, glyphSize: Float): Float = max(0f, (screenWidth - glyphSize) / 2)

/** 手が [spread]（0: 合わせている、1: 端）から端まで、同じ速さで離れる時間（ミリ秒）。 */
fun holdDuration(spread: Float): Int = (unit(1 - spread) * HOLD_TO_EDGE_MS).roundToInt()

/** 拍手で、手が [spread] から合わさるまでの時間（ミリ秒）。速く、離れているほど少し長い。 */
fun clapDuration(spread: Float): Int = ((0.08f + 0.12f * unit(spread)) * 1000).roundToInt()

/** [spread] だけ離れて震えるときに、手が上下左右にずれる最大（離れ始めは 🙏 の大きさ [glyphSize] の 1%、端で 4%）。 */
fun shakeShift(spread: Float, glyphSize: Float): Float = glyphSize * (0.01f + 0.03f * unit(spread))

/** [spread] だけ離れて震えるときに、手が回る最大の角度（どちら向きにも。1° から、端で 3°）。 */
fun shakeTurn(spread: Float): Float = 1 + 2 * unit(spread)

/** 画面の真ん中の 🙏 の字の大きさ。画面の短い辺の 36%、200 まで。 */
fun centreSize(width: Float, height: Float): Float = min(200f, 0.36f * min(width, height)).roundToInt().toFloat()
