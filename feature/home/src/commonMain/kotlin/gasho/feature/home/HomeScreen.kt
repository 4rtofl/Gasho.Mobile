// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.atLeastSm
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.isDesktop
import gasho.core.designsystem.semibold
import gasho.core.designsystem.tight
import gasho.core.state.format.compactNumber
import gasho.core.state.route.Route
import gasho.core.state.worktree.arrangeTiles
import gasho.core.state.worktree.sameOrder

/** ホームの操作。 */
class HomeActions(
    /** セッションの画面を開く。 */
    val onOpen: (Route) -> Unit,
    /** 通知を既読にする（[NotificationCard.id]）。 */
    val onMarkRead: (String) -> Unit,
    /** タイルを並べた順を端末に置く。null なら消す（既定の並びに戻す）。 */
    val onTileOrder: (List<String>?) -> Unit,
    /** セッションのカードの「画面」の帯の、許す・やめさせる（Beta 機能 senju）。 */
    val screens: ScreenGrantActions = ScreenGrantActions.None,
)

/** ホームの幅の上限（`max-w-7xl`）。 */
private val MaxWidth = 1280.dp

/**
 * ホーム（Web の `views/home.tsx` の `HomeView`）。見出しの行の下に、タイルの格子を置く。タイルは既定で [TILE_IDS] の順に並び、
 * つまみで並べ替えた順 [tileOrder]（端末に置いたもの。null なら既定の順）があればその順にする。列の数はホームの幅で決まり
 * （393dp なら 2 列）、数のタイルは 1 列、ほかは 2 列を取る。「新しいセッション」「セッションを起動する」を押すと、見出しの行と
 * タイルのあいだに新しいセッションの欄（[launchPanel]。閉じるときに渡した関数を呼ぶ）を出し、そのあいだ「新しいセッション」を隠す。
 */
@Composable
fun HomeScreen(
    ui: HomeUiState,
    actions: HomeActions,
    tileOrder: List<String>?,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
    launchPanel: @Composable (onClose: () -> Unit) -> Unit = {},
) {
    val touches = remember { HomeTouches() }
    var launching by rememberSaveable { mutableStateOf(false) }
    val onLaunch = { launching = true }
    CompositionLocalProvider(LocalHomeTouches provides touches) {
        BoxWithConstraints(modifier.fillMaxSize().reportTouches(touches)) {
            // Web の `md:p-6`・`sm:gap-4`・`sm:text-[30px]`（窓の幅で変わる値）。
            val padding = if (isDesktop()) Space.s6 else Space.s4
            val wide = atLeastSm()
            val inner = minOf(maxWidth, MaxWidth) - padding * 2
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = MaxWidth).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                    Header(
                        ui.summary,
                        onLaunch = onLaunch.takeUnless { launching },
                        onResetOrder = if (tileOrder != null) ({ actions.onTileOrder(null) }) else null,
                    )
                    if (launching) launchPanel { launching = false }
                    Tiles(ui, actions, onLaunch, tileOrder, scrollState, columns = tileColumns(inner), gap = if (wide) Space.s4 else Space.s3, large = wide)
                }
            }
        }
    }
}

/**
 * 見出しの行（`flex flex-wrap items-end justify-between gap-3`）: 左に「ホーム」と台数・セッションの数、右に、タイルを並べ替えて
 * いれば「並びを元に戻す」（[onResetOrder]）と、「新しいセッション」（[onLaunch]。新しいセッションの欄を開いているあいだは null）。
 * 横に入らなければ、ボタンを下の行の左に置く。
 */
@Composable
private fun Header(summary: String, onLaunch: (() -> Unit)?, onResetOrder: (() -> Unit)?) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = SpaceBetweenWithGap(Space.s3),
        verticalArrangement = Arrangement.spacedBy(Space.s3),
        itemVerticalAlignment = Alignment.Bottom,
    ) {
        Column {
            Text(
                "ホーム",
                modifier = Modifier.semantics { heading() },
                style = GashoTheme.type.xl.semibold.tight,
                color = GashoTheme.colors.foreground,
            )
            Text(summary, style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground)
        }
        if (onResetOrder != null || onLaunch != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
                if (onResetOrder != null) HomeButton("並びを元に戻す", Lucide.RotateCcw, onResetOrder, HomeButtonLook.Plain)
                if (onLaunch != null) HomeButton("新しいセッション", Lucide.Plus, onLaunch, HomeButtonLook.Primary)
            }
        }
    }
}

/** 子の間を少なくとも [gap] 空け、余りは子の間に分ける（`justify-between` と `gap`）。1 つだけなら左に置く。 */
internal class SpaceBetweenWithGap(private val gap: Dp) : Arrangement.Horizontal {
    override val spacing: Dp get() = gap

    override fun Density.arrange(totalSize: Int, sizes: IntArray, layoutDirection: LayoutDirection, outPositions: IntArray) {
        with(Arrangement.SpaceBetween) { arrange(totalSize, sizes, layoutDirection, outPositions) }
    }
}

/** タイルの id の既定の並び（Web の `TILE_NAMES` のキー）。端末に置く並びは、この id で書く。 */
internal val TILE_IDS = listOf(
    "busy", "waiting", "idle", "sent", "sessions", "notifications",
    "tokens", "tokenBreakdown", "tokenHeatmap", "operations", "machines", "memory",
)

@Composable
private fun Tiles(ui: HomeUiState, actions: HomeActions, onLaunch: () -> Unit, tileOrder: List<String>?, scrollState: ScrollState, columns: Int, gap: Dp, large: Boolean) {
    val chart = GashoTheme.chart
    fun tile(id: String, name: String, size: TileSize, tall: Boolean = false, content: @Composable () -> Unit) =
        BentoTile(id, name, tileSpan(size, tall, columns), content)
    val byId = listOf(
        // メーターは、その状態のセッションの割合（Gasho のほかの所の状態の点と同じ色）。
        tile("busy", "作業中", TileSize.Stat) {
            StatCard(
                "作業中", Lucide.Zap, ui.busy.count.toDouble(), ui.busy.names,
                meter = StatMeter(ui.busy.total, chart.amber), large = large,
            )
        },
        // Web は数を橙にするつもりで書いているが、CSS の並びで白が勝って白く出る。見本に合わせて白にする（NIGHT-LOG の回 3）。
        tile("waiting", "確認待ち", TileSize.Stat) {
            StatCard(
                "確認待ち", Lucide.Hand, ui.waiting.count.toDouble(), ui.waiting.names,
                meter = StatMeter(ui.waiting.total, chart.amber), large = large,
            )
        },
        tile("idle", "待機中", TileSize.Stat) {
            StatCard(
                "待機中", Lucide.Moon, ui.idle.count.toDouble(), ui.idle.names,
                meter = StatMeter(ui.idle.total, chart.emerald), large = large,
            )
        },
        tile("sent", "送った指示", TileSize.Stat) {
            StatCard(
                "送った指示", Lucide.Send, ui.sent.total.toDouble(), "過去24時間",
                trend = ui.sent.trend.map { it.toDouble() },
                trendLabels = ui.sent.labels,
                previous = ui.sent.previous?.toDouble(),
                deltaLabel = "前の24時間と比べて",
                goodWhen = GoodWhen.Neither,
                color = chart.blue,
                large = large,
            )
        },
        tile("sessions", "セッション", TileSize.Large) {
            Tile("セッション", Lucide.Layers) { Sessions(ui.sessions, actions.onOpen, onLaunch, ui.senju, actions.screens) }
        },
        tile("notifications", "通知", TileSize.Small, tall = true) {
            Tile(null, null) {
                NotificationStack(
                    ui.notifications,
                    onDismiss = actions.onMarkRead,
                    onSelect = {
                        actions.onMarkRead(it.id)
                        actions.onOpen(it.open)
                    },
                )
            }
        },
        tile("tokens", "トークン", TileSize.Small) {
            StatCard(
                "トークン", Lucide.Cpu, ui.tokens.total.toDouble(), "過去24時間（サブエージェントを含む）",
                trend = ui.tokens.trend.map { it.toDouble() },
                trendLabels = ui.tokens.labels,
                previous = ui.tokens.previous?.toDouble(),
                deltaLabel = "前の24時間と比べて",
                goodWhen = GoodWhen.Neither,
                format = ::compactNumber,
                color = chart.blue,
                large = large,
            )
        },
        tile("tokenBreakdown", "トークンの内訳", TileSize.Medium) {
            Tile("トークンの内訳（過去24時間）", Lucide.Cpu) { TokenBreakdown(ui.tokens) }
        },
        tile("tokenHeatmap", "トークンのヒートマップ", TileSize.Large) {
            Tile("トークンのヒートマップ", Lucide.CalendarDays) { TokenHeatmap(ui.heatmap) }
        },
        tile("operations", "最近の操作", TileSize.Medium) {
            Tile("最近の操作", Lucide.CircleDot) { Operations(ui.operations, actions.onOpen) }
        },
        tile("machines", "working server", TileSize.Small) { Tile("working server", Lucide.Server) { Machines(ui.machines) } },
        tile("memory", "メモリ", TileSize.Small) { Tile("メモリ", Lucide.MemoryStick) { MemoryMeters(ui.memory) } },
    ).associateBy { it.id }
    val tiles = remember(tileOrder) { arrangeTiles(TILE_IDS, tileOrder) }.mapNotNull { byId[it] }
    BentoGrid(
        tiles,
        columns,
        gap,
        // 既定の並びに戻したら、何も置かない（あとで Gasho が足すタイルが、決まった場所に入る）。
        onReorder = { ids -> actions.onTileOrder(if (sameOrder(ids, TILE_IDS)) null else ids) },
        scrollState = scrollState,
    ) { tile, lifted -> BentoItem(tile, lifted) }
}
