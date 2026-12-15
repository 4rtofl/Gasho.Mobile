// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.gassho

import kotlin.test.Test
import kotlin.test.assertEquals

// Web の `test/gassho.test.ts` の、押した回数の数え方の写し。
class GasshoTest {
    private fun run(vararg times: Long): Taps? = times.fold(null as Taps?) { taps, t -> countTap(taps, t) }

    @Test
    fun 前から1秒以上3秒未満で押すと_3回まで数える() {
        assertEquals(Taps(3, 3000), run(0, 1500, 3000))
        assertEquals(3, run(0, TAP_GAP_MIN_MS, 2 * TAP_GAP_MIN_MS)?.count)
        assertEquals(3, run(0, TAP_GAP_MAX_MS - 1, 2 * (TAP_GAP_MAX_MS - 1))?.count)
    }

    @Test
    fun 早すぎても遅すぎても_そこから数え直し_3回のあとも数え直す() {
        assertEquals(Taps(1, TAP_GAP_MIN_MS - 1), run(0, TAP_GAP_MIN_MS - 1))
        assertEquals(Taps(1, TAP_GAP_MAX_MS), run(0, TAP_GAP_MAX_MS))
        assertEquals(Taps(2, 3200), run(0, 1500, 1700, 3200))
        assertEquals(Taps(1, 4500), run(0, 1500, 3000, 4500))
    }
}
