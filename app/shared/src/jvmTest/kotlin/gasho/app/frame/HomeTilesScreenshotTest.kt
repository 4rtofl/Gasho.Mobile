// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.russhwolf.settings.MapSettings
import gasho.core.protocol.TokenDay
import gasho.core.state.prefs.TILE_ORDER_KEY
import gasho.core.testing.SampleWorld
import kotlin.test.Test

private const val NOW = SHOT_NOW

/**
 * 回 4 のホームを、Web の見本と同じ大きさで描く（docs/screens.md の「4. ホーム（2）」）。見本の 11-home-scroll-2〜4 に写っている状態
 * （トークンが 0、内訳が空、ヒートマップ、操作が 0 件）は [HomeScreenshotTest] で撮る。ここでは、Web の見本が無い状態
 * （トークンと操作があるとき、ヒートマップの答え待ち・送る gasho-daemon が無い・量が 0 件、選んだマスの吹き出し、並べ替えの途中と後）を撮る。
 */
@OptIn(ExperimentalTestApi::class)
class HomeTilesScreenshotTest {
    private val heatmap = hasContentDescription("日ごとのトークンのヒートマップ", substring = true)

    @Test
    fun トークンと内訳() = captureFrame("home_tokens", busyHome(NOW)) { scrollHomeTo(handle("トークン")) }

    @Test
    fun 最近の操作() = captureFrame("home_operations", busyHome(NOW)) { scrollHomeTo(handle("最近の操作")) }

    /** Beta 機能 senju が On のときの画面の操作。#42 が続けて呼んだ 7 回は「画面の操作 7 回・DELL-PC」の 1 行にまとまる。 */
    @Test
    fun 最近の操作の画面の操作() = captureFrame("home_operations_screen", screenHome(NOW)) { scrollHomeTo(handle("最近の操作")) }

    /** まとめた行を押して開いたところ。中の 1 回ずつを、新しい順に、絵と要約と時刻で出す。 */
    @Test
    fun 画面の操作のまとめを開く() = captureFrame("home_operations_screen_open", screenHome(NOW)) {
        scrollHomeTo(handle("最近の操作"))
        onNodeWithText("画面の操作 7 回・DELL-PC").performClick()
    }

    @Test
    fun ヒートマップのマスを選ぶと吹き出しを出す() = captureFrame("home_heatmap_selected", busyHome(NOW)) {
        scrollHomeTo(handle("トークンのヒートマップ"))
        // 右から 4 週目の火曜日（2026年11月10日）。
        tapCell(column = 18, row = 2)
    }

    @Test
    fun ヒートマップの答え待ち() = captureFrame("home_heatmap_loading", busyHome(NOW).copy(tokenDays = null)) {
        scrollHomeTo(handle("トークンのヒートマップ"))
    }

    @Test
    fun 日ごとの量を送る_gasho_daemon_が無い() =
        captureFrame("home_heatmap_not_reported", busyHome(NOW).copy(tokenDays = emptyMap(), tokenDaysReported = false)) {
            scrollHomeTo(handle("トークンのヒートマップ"))
        }

    @Test
    fun 日ごとの量が_0_件() =
        captureFrame("home_heatmap_empty", busyHome(NOW).copy(tokenDays = mapOf(SampleWorld.MAC_STUDIO to emptyList<TokenDay>()), tokenDaysReported = true)) {
            scrollHomeTo(handle("トークンのヒートマップ"))
        }

    @Test
    fun タイルを並べ替えている途中() = captureFrame("home_reordering", busyHome(NOW)) {
        scrollHomeTo(handle("通知"), margin = 120f)
        // 「トークン」のつまみを押したまま、通知のタイルの上半分まで上げる（離さずに撮る）。
        onNode(handle("トークン")).performTouchInput {
            down(center)
            moveBy(Offset(0f, -10.dp.toPx()), delayMillis = 50)
            moveBy(Offset(0f, -150.dp.toPx()), delayMillis = 200)
        }
        // ほかのタイルが滑り終わるまで進め、そこで時計を止める（動かしている間は、コマごとの処理が続く）。
        mainClock.advanceTimeBy(1_000)
        mainClock.autoAdvance = false
    }

    @Test
    fun 並べ替えたあとは_並びを元に戻す_を出す() = captureFrame("home_reordered", busyHome(NOW), settings = reordered())

    /** 「トークン」と「最近の操作」を先頭に動かした並び（端末に置いたもの）。 */
    private fun reordered() = MapSettings().apply {
        putString(
            TILE_ORDER_KEY,
            """["tokens","operations","busy","waiting","idle","sent","sessions","notifications","tokenBreakdown","tokenHeatmap","machines","memory"]""",
        )
    }

    private fun handle(name: String): SemanticsMatcher = hasContentDescription("「$name」を移動")

    /** ヒートマップの [column] 週目（左から、0 から）・[row] 曜日目（日曜が 0）のマスの真ん中を押す。マスの大きさは Web と同じ式で求める。 */
    private fun ComposeUiTest.tapCell(column: Int, row: Int) {
        onNode(heatmap).performTouchInput {
            val width = this.width / density
            val inner = maxOf(40f, width - 20f)
            val cols = minOf(53, ((inner + 3f) / 14f).toInt()).coerceIn(4, 53)
            val cell = minOf((inner - (cols - 1) * 3f) / cols, 16f)
            click(Offset((20f + column * (cell + 3f) + cell / 2) * density, (18f + row * (cell + 3f) + cell / 2) * density))
        }
    }
}
