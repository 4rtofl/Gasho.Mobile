// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * Web がグラフとメーターに 16 進で書いている色。Tailwind 3 の色の値と同じで、Tailwind 4 の同じ名前の色（oklch）とは少し違うので、
 * [TailwindColors] とは分けて、Web の値をそのまま写す。画面からは `GashoTheme.chart` で読む。
 */
object ChartColors {
    /** `CHART_BLUE`（`components/ui/stat-card.tsx`）: 1 つの系列の線と棒、メモリの通常の段階。 */
    val blue: Color = Color(0xFF3987E5)

    /** `#f59e0b`: 作業中・確認待ちの割合、メモリの「注意」。 */
    val amber: Color = Color(0xFFF59E0B)

    /** `#10b981`: 待機中の割合。 */
    val emerald: Color = Color(0xFF10B981)

    /** `#ef4444`: メモリの「警告」。 */
    val red: Color = Color(0xFFEF4444)

    /**
     * トークンの種類の色（`views/home.tsx` の `TOKEN_KINDS`。タイルの地で見分けられるように選んだ順）。入力は [blue] と同じ。
     * 色は種類ごとに決まり、量では変えない。
     */
    val tokenInput: Color = blue
    val tokenOutput: Color = Color(0xFFD95926)
    val tokenCacheWrite: Color = Color(0xFF199E70)
    val tokenCacheRead: Color = Color(0xFFC98500)

    /**
     * ブランチのグラフの線の色（`components/commit-graph.tsx` の `COLORS`）。線の番号の順に使い、使い切ったら初めから使う。
     */
    val graphLanes: List<Color> = listOf(
        Color(0xFF60A5FA),
        Color(0xFF34D399),
        Color(0xFFF472B6),
        Color(0xFFFBBF24),
        Color(0xFFA78BFA),
        Color(0xFF22D3EE),
        Color(0xFFFB923C),
        Color(0xFFA3E635),
    )
}
