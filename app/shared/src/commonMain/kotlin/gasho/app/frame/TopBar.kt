package gasho.app.frame

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Size
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.IconButton
import gasho.core.designsystem.component.LocalPanelBar
import gasho.core.designsystem.component.LogoGlyph
import gasho.core.designsystem.component.MorphingIcon
import gasho.core.designsystem.component.PanelBarContent
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.semibold
import gasho.core.protocol.Hibernation
import gasho.core.protocol.SessionStatus
import gasho.core.ui.StatusBadge

/** 上のバーの真ん中に出すもの（Web の `App.tsx` の `<header>`）。 */
internal sealed interface TopBarTitle {
    /** 🙏 と「Gasho」（ホームなど）。 */
    data object Brand : TopBarTitle

    /**
     * 開いているセッションの名前（`sessionLabel`）と状態（Web の `SessionState`）。[status] が null なら、working server が
     * オフライン。
     */
    data class Session(val label: String, val status: SessionStatus?, val hibernation: Hibernation?) : TopBarTitle

    /** パネル（ファイル・ブランチのグラフ・プラグイン）の見出し。パネルが [LocalPanelBar] に置いたものを出す。 */
    data object Panel : TopBarTitle
}

/**
 * スマホの上のバー（`h-12 border-b px-3 gap-2`）。左にドロワーを開くボタン、真ん中に [title]、
 * Gasho サーバーとの接続が切れているあいだは右に「再接続中…」（`text-xs text-red-400`）を出す。セッションの画面では
 * （[headerShown] があれば）、右端にヘッダーを出し入れするボタンを出す。並べ方は [TopBarLayout]。
 */
@Composable
internal fun TopBar(
    title: TopBarTitle,
    connected: Boolean,
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier,
    headerShown: Boolean? = null,
    onToggleHeader: () -> Unit = {},
) {
    val border = GashoTheme.colors.border
    Layout(
        content = {
            // SidebarTrigger: `size-9 rounded-lg text-neutral-400`、`PanelLeft` 18px。
            IconButton(
                icon = Lucide.PanelLeft,
                label = "サイドバーを開く",
                onClick = onOpenDrawer,
                tint = GashoTheme.tailwind.neutral400,
                modifier = Modifier.layoutId(TopBarPart.Trigger),
                size = 36.dp,
                iconSize = 18.dp,
            )
            when (title) {
                TopBarTitle.Brand -> Row(horizontalArrangement = Arrangement.spacedBy(Space.s1_5), verticalAlignment = Alignment.CenterVertically) {
                    LogoGlyph(16.sp)
                    Text("Gasho", style = GashoTheme.type.base.semibold)
                }
                is TopBarTitle.Session -> {
                    Text(
                        title.label,
                        style = GashoTheme.type.sm.semibold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.layoutId(TopBarPart.Title).semantics { heading() },
                    )
                    val status = title.status
                    if (status != null) {
                        StatusBadge(status, title.hibernation)
                    } else {
                        Text("オフライン", style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground, maxLines = 1)
                    }
                }
                TopBarTitle.Panel -> {
                    val heading = LocalPanelBar.current.heading
                    if (heading != null) PanelBarContent(heading, Modifier.layoutId(TopBarPart.Fill)) else Box(Modifier.layoutId(TopBarPart.Fill))
                }
            }
            if (!connected) {
                Text("再接続中…", Modifier.layoutId(TopBarPart.Right), style = GashoTheme.type.xs, color = GashoTheme.tailwind.red400, maxLines = 1)
            }
            if (headerShown != null) {
                HeaderToggle(headerShown, onToggleHeader, Modifier.layoutId(if (connected) TopBarPart.RightEdge else TopBarPart.Edge))
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .height(Size.topBar)
            .drawBehind {
                val y = size.height - 0.5.dp.toPx()
                drawLine(border, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            // 下の 1dp は縁の線（CSS の border は箱の内側に入る）。
            .padding(start = Space.s3, end = Space.s3, bottom = 1.dp),
        measurePolicy = TopBarLayout,
    )
}

/** 上のバーの中で、並べ方が決まっているもの（ほかは元の幅のまま並べる）。 */
private enum class TopBarPart {
    /** ドロワーを開くボタン。Web では `shrink-0` が無く、名前と一緒に縮む。 */
    Trigger,

    /** セッションの名前（`min-w-0 truncate`）。 */
    Title,

    /** 余った幅を全部使う（`flex-1 min-w-0`。パネルの見出し）。 */
    Fill,

    /** 余った幅を左に空ける（`ml-auto`。「再接続中…」）。 */
    Right,

    /** ヘッダーを出し入れするボタン（`-mr-1` で右へ 4dp はみ出す）。 */
    Edge,

    /** [Edge] と同じで、余った幅を左に空ける（つながっているあいだの `ml-auto`）。 */
    RightEdge,
}

/**
 * Web の `<header>` の flex と同じ並べ方。入りきらないときは、ドロワーを開くボタン（元の幅 36dp、アイコンの 18dp までは
 * 縮む）と名前を、元の幅の比で縮める。長い名前のセッションで、ボタンの左右の空きが詰まるのは Web と同じ。
 */
private val TopBarLayout = MeasurePolicy { measurables, constraints ->
    val gap = Space.s2.roundToPx()
    val edgeOut = 4.dp.roundToPx()
    val minTrigger = 18.dp.roundToPx()
    val height = constraints.maxHeight
    val avail = constraints.maxWidth
    fun part(m: Measurable) = m.layoutId as? TopBarPart
    val loose = Constraints(maxHeight = height)
    val fixed = measurables.associateWith { m ->
        when (part(m)) {
            TopBarPart.Trigger, TopBarPart.Title, TopBarPart.Fill -> null
            else -> m.measure(loose)
        }
    }
    val trigger = measurables.first { part(it) == TopBarPart.Trigger }
    val title = measurables.firstOrNull { part(it) == TopBarPart.Title }
    val triggerBase = trigger.maxIntrinsicWidth(height)
    val titleBase = title?.maxIntrinsicWidth(height) ?: 0
    val margin = if (measurables.any { part(it) == TopBarPart.Edge || part(it) == TopBarPart.RightEdge }) edgeOut else 0
    val used = triggerBase + titleBase + fixed.values.sumOf { it?.width ?: 0 } + gap * (measurables.size - 1) - margin
    val over = (used - avail).coerceAtLeast(0)
    val triggerW = if (over == 0) triggerBase else (triggerBase - over * triggerBase / (triggerBase + titleBase)).coerceAtLeast(minTrigger)
    val titleW = (titleBase - (over - (triggerBase - triggerW))).coerceAtLeast(0)
    val free = (avail - (used - over)).coerceAtLeast(0)
    val placeables = measurables.map { m ->
        when (part(m)) {
            TopBarPart.Trigger -> m.measure(Constraints(minWidth = triggerW, maxWidth = triggerW, maxHeight = height))
            TopBarPart.Title -> m.measure(Constraints(maxWidth = titleW, maxHeight = height))
            TopBarPart.Fill -> m.measure(Constraints(minWidth = free, maxWidth = free, maxHeight = height))
            else -> fixed.getValue(m)!!
        }
    }
    // 余った幅は、`flex-1` があればそこが使い、無ければ最初の `ml-auto` の左に空ける。
    val autoAt = if (measurables.any { part(it) == TopBarPart.Fill }) -1 else measurables.indexOfFirst { part(it) == TopBarPart.Right || part(it) == TopBarPart.RightEdge }
    layout(avail, height) {
        var x = 0
        placeables.forEachIndexed { i, p ->
            if (i == autoAt) x += free
            p.place(x, (height - p.height) / 2)
            x += p.width + gap
        }
    }
}

/**
 * セッションの画面のヘッダーを出し入れする（Web の `components/session-header-toggle.tsx`: `size-8 rounded-lg
 * text-muted-foreground`、右へ 4dp はみ出す `-mr-1`）。出しているあいだは `PanelTopClose`、隠しているあいだは `PanelTopOpen`。
 */
@Composable
private fun HeaderToggle(shown: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val label = if (shown) "ヘッダーを隠す" else "ヘッダーを表示"
    Box(
        modifier
            .size(32.dp)
            .clip(RoundedCornerShape(Radius.lg))
            .tappable(onClick = onToggle)
            .semantics {
                contentDescription = label
                stateDescription = if (shown) "表示中" else "非表示"
            },
        contentAlignment = Alignment.Center,
    ) {
        MorphingIcon(Lucide.PanelTopClose, Lucide.PanelTopOpen, active = !shown, tint = GashoTheme.colors.mutedForeground)
    }
}
