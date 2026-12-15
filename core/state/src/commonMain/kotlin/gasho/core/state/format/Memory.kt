// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.format

import gasho.core.protocol.MachineMemory

// Web の `apps/web/src/components/memory-meters.tsx` の、working server のメモリの書き方の写し（Gasho.Web e72a2cc）。
// 色は持たない。画面は [MemoryLevel] ごとに色を決める。

private const val CAUTION_PERCENT = 80
private const val WARNING_PERCENT = 90
private const val GB = 1024.0 * 1024.0 * 1024.0

/** メモリの使い方の段（Web の `MemoryLevel` と `MEMORY_LEVELS` の `word`）。[word] は、割合の前に添える言葉（普通は無し）。 */
enum class MemoryLevel(val word: String?) {
    Normal(null),
    Caution("注意"),
    Warning("警告"),
}

/**
 * Web の `memoryPercent`。使っている割合を、四捨五入した整数の % で（0〜100）。
 * total が 0 で used も 0 のとき、Web は NaN になるが、ここでは 0 にする。
 */
fun memoryPercent(m: MachineMemory): Int {
    val percent = jsRound(m.used.toDouble() / m.total.toDouble() * 100)
    return if (percent.isNaN()) 0 else percent.coerceIn(0.0, 100.0).toInt()
}

/** Web の `memoryLevel`。画面に出す割合から決める（数と色が食い違わないように）。90% 以上は警告、80% 以上は注意。 */
fun memoryLevel(percent: Int): MemoryLevel = when {
    percent >= WARNING_PERCENT -> MemoryLevel.Warning
    percent >= CAUTION_PERCENT -> MemoryLevel.Caution
    else -> MemoryLevel.Normal
}

/** Web の `memoryAmount`。使っている量と全体を、GB（1024^3 バイト）で小数 1 桁まで（`9.9 / 16.0 GB`）。 */
fun memoryAmount(m: MachineMemory): String = "${gigabytes(m.used)} / ${gigabytes(m.total)} GB"

private fun gigabytes(bytes: Long): String = jsToFixed(bytes.toDouble() / GB, 1)
