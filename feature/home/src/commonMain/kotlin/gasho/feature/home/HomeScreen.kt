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
import androidx.compose.runtime.remember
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
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.semibold
import gasho.core.designsystem.tight
import gasho.core.state.format.compactNumber
import gasho.core.state.route.Route

/** ホームの操作。 */
class HomeActions(
    /** セッションの画面を開く。 */
    val onOpen: (Route) -> Unit,
    /** 「新しいセッション」「セッションを起動する」。開く起動のフォームは回 8 で作る（docs/screens.md）。 */
    val onLaunch: () -> Unit,
    /** 通知を既読にする（[NotificationCard.id]）。 */
    val onMarkRead: (String) -> Unit,
)

/** ホームの幅の上限（`max-w-7xl`）。 */
private val MaxWidth = 1280.dp

/**
 * ホーム（Web の `views/home.tsx` の `HomeView`）。見出しの行の下に、タイルの格子を置く。タイルは、作業中・確認待ち・待機中・
 * 送った指示の数、セッション、通知、トークン、トークンの内訳、ヒートマップ、最近の操作、working server、メモリの順。列の数はホームの幅で決まり（393dp なら 2 列）、
 * 数のタイルは 1 列、ほかは 2 列を取る。
 */
@Composable
fun HomeScreen(ui: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier, scrollState: ScrollState = rememberScrollState()) {
    val touches = remember { HomeTouches() }
    CompositionLocalProvider(LocalHomeTouches provides touches) {
        BoxWithConstraints(modifier.fillMaxSize().reportTouches(touches)) {
            // Web の `md:p-6`・`sm:gap-4`・`sm:text-[30px]`（画面の幅で変わる値）。アプリでは、ホームの幅を画面の幅とする。
            val padding = if (maxWidth >= 768.dp) Space.s6 else Space.s4
            val wide = maxWidth >= 640.dp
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
                    Header(ui.summary, actions.onLaunch)
                    Tiles(ui, actions, columns = tileColumns(inner), gap = if (wide) Space.s4 else Space.s3, large = wide)
                }
            }
        }
    }
}

/**
 * 見出しの行（`flex flex-wrap items-end justify-between gap-3`）: 左に「ホーム」と台数・セッションの数、右に「新しいセッション」。
 * 横に入らなければ、ボタンを下の行の左に置く。
 */
@Composable
private fun Header(summary: String, onLaunch: () -> Unit) {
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
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
            HomeButton("新しいセッション", Lucide.Plus, onLaunch, primary = true)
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

/** 格子に置くタイル。 */
private class HomeTileSpec(val size: TileSize, val tall: Boolean = false, val content: @Composable () -> Unit)

@Composable
private fun Tiles(ui: HomeUiState, actions: HomeActions, columns: Int, gap: Dp, large: Boolean) {
    val chart = GashoTheme.chart
    val tiles = listOf(
        // メーターは、その状態のセッションの割合（Gasho のほかの所の状態の点と同じ色）。
        HomeTileSpec(TileSize.Stat) {
            StatCard(
                "作業中", Lucide.Zap, ui.busy.count.toDouble(), ui.busy.names,
                meter = StatMeter(ui.busy.total, chart.amber), large = large,
            )
        },
        // Web は数を橙にするつもりで書いているが、CSS の並びで白が勝って白く出る。見本に合わせて白にする（NIGHT-LOG の回 3）。
        HomeTileSpec(TileSize.Stat) {
            StatCard(
                "確認待ち", Lucide.Hand, ui.waiting.count.toDouble(), ui.waiting.names,
                meter = StatMeter(ui.waiting.total, chart.amber), large = large,
            )
        },
        HomeTileSpec(TileSize.Stat) {
            StatCard(
                "待機中", Lucide.Moon, ui.idle.count.toDouble(), ui.idle.names,
                meter = StatMeter(ui.idle.total, chart.emerald), large = large,
            )
        },
        HomeTileSpec(TileSize.Stat) {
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
        HomeTileSpec(TileSize.Large) {
            Tile("セッション", Lucide.Layers) { Sessions(ui.sessions, actions.onOpen, actions.onLaunch) }
        },
        HomeTileSpec(TileSize.Small, tall = true) {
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
        HomeTileSpec(TileSize.Small) {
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
        HomeTileSpec(TileSize.Medium) { Tile("トークンの内訳（過去24時間）", Lucide.Cpu) { TokenBreakdown(ui.tokens) } },
        HomeTileSpec(TileSize.Large) { Tile("トークンのヒートマップ", Lucide.CalendarDays) { TokenHeatmap(ui.heatmap) } },
        HomeTileSpec(TileSize.Medium) { Tile("最近の操作", Lucide.CircleDot) { Operations(ui.operations, actions.onOpen) } },
        HomeTileSpec(TileSize.Small) { Tile("working server", Lucide.Server) { Machines(ui.machines) } },
        HomeTileSpec(TileSize.Small) { Tile("メモリ", Lucide.MemoryStick) { MemoryMeters(ui.memory) } },
    )
    BentoGrid(tiles.map { tileSpan(it.size, it.tall, columns) }, columns, gap) {
        for (t in tiles) BentoItem { t.content() }
    }
}
