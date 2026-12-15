// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.format

import gasho.core.protocol.MachineMemory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Web の `memory-meters.tsx` の `memoryPercent`・`memoryLevel`・`memoryAmount`。値は node で確かめたもの。 */
class MemoryTest {
    private fun memory(used: Long, total: Long) = MachineMemory(total = total, used = used)

    @Test
    fun 使っている割合は_Math_round_で整数の_パーセント_にして_0_から_100_に収める() {
        assertEquals(1, memoryPercent(memory(1, 200)))
        assertEquals(33, memoryPercent(memory(1, 3)))
        assertEquals(2, memoryPercent(memory(6, 400)))
        assertEquals(1, memoryPercent(memory(7, 800)))
        assertEquals(25, memoryPercent(memory(10, 40)))
        assertEquals(99, memoryPercent(memory(994, 1000)))
        assertEquals(100, memoryPercent(memory(995, 1000)))
        assertEquals(100, memoryPercent(memory(1005, 1000)))
        assertEquals(0, memoryPercent(memory(-5, 100)))
        assertEquals(100, memoryPercent(memory(5, 0)))
        // Web は NaN になる。ここは 0。
        assertEquals(0, memoryPercent(memory(0, 0)))
    }

    @Test
    fun 段は画面に出す割合で決め_80_から注意_90_から警告() {
        assertEquals(MemoryLevel.Normal, memoryLevel(0))
        assertEquals(MemoryLevel.Normal, memoryLevel(79))
        assertEquals(MemoryLevel.Caution, memoryLevel(80))
        assertEquals(MemoryLevel.Caution, memoryLevel(89))
        assertEquals(MemoryLevel.Warning, memoryLevel(90))
        assertEquals(MemoryLevel.Warning, memoryLevel(100))
        assertNull(MemoryLevel.Normal.word)
        assertEquals("注意", MemoryLevel.Caution.word)
        assertEquals("警告", MemoryLevel.Warning.word)
    }

    @Test
    fun 量は_GB_で小数_1_桁まで_toFixed_1_と同じく丸める() {
        assertEquals("9.9 / 16.0 GB", memoryAmount(memory(10_630_044_057, 17_179_869_184)))
        // 0.25 GB と 1.25 GB はちょうど真ん中で、大きい方へ丸める。
        assertEquals("0.3 / 1.3 GB", memoryAmount(memory(268_435_456, 1_342_177_280)))
        assertEquals("0.1 / 931.3 GB", memoryAmount(memory(161_061_273, 1_000_000_000_000)))
        assertEquals("0.0 / 931322574.6 GB", memoryAmount(memory(0, 1_000_000_000_000_000_000)))
    }
}
