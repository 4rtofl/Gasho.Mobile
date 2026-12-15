// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.sidebar

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.zIndex
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.IconButton
import gasho.core.designsystem.component.LogoGlyph
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.semibold
import gasho.core.state.route.Route

/** ドロワーの中の操作。行を開く操作は、ドロワーも閉じる（呼ぶ側が閉じる）。 */
class SidebarActions(
    /** 項目か行を押した（ドロワーを閉じて、[Route] を開く）。 */
    val onOpen: (Route) -> Unit,
    /** つまみで worktree の一番上の段の行を並べ替えた（新しい並びの id）。 */
    val onReorder: (ids: List<String>) -> Unit,
    /** 「最後に使った順に戻す」。 */
    val onRestoreOrder: () -> Unit,
    /** 入れ子の親の下を畳んだ・開いた。 */
    val onFold: (id: String, folded: Boolean) -> Unit,
    /** 絞り込むリポジトリを選んだ（空ならすべて）。 */
    val onPickRepos: (keys: List<String>) -> Unit,
    /** 「worktree を入れ子にする」を変えた。 */
    val onNest: (Boolean) -> Unit,
    /** 「リポジトリを登録・解除…」。 */
    val onRegisterRepos: () -> Unit,
    /** 「リポジトリを clone」。 */
    val onCloneRepo: () -> Unit,
    /** 行のメニューの「名前を変更…」。 */
    val onRename: (id: String) -> Unit,
    /** 行のメニューの「削除…」。 */
    val onRemove: (id: String) -> Unit,
    /** ロゴを押した（Web の `Brand` の隠し機能）。押した時刻（ミリ秒）と、ロゴの 🙏 の真ん中（画面の根からの px）と字の大きさ。 */
    val onLogoTap: (at: Long, center: Offset, size: Dp) -> Unit,
)

/** 固定の部分の下に、一覧がこれより狭くなるなら、全体を 1 つにスクロールする（Web の `LIST_MIN`、4 行ほど）。 */
private val LIST_MIN = 144.dp

/**
 * ドロワーの中身（Web の `components/ui/sidebar.tsx` の `Panel`）。上にロゴ、その下にページの項目と worktree の見出しを固定し、
 * worktree の一覧だけをスクロールする。一覧をスクロールしたら、固定の部分の下に影を付ける。[onToggle] があれば（幅の広い形）、
 * 下に「畳む」のボタンを置く。[collapsed] のあいだは、項目の絵だけを出す（ロゴは 🙏 だけ、見出しは線にする）。
 */
@Composable
fun SidebarScreen(
    ui: SidebarUiState,
    actions: SidebarActions,
    modifier: Modifier = Modifier,
    logoAway: Boolean = false,
    collapsed: Boolean = false,
    onToggle: (() -> Unit)? = null,
) = CompositionLocalProvider(LocalSidebarCollapsed provides collapsed) {
    Column(modifier.fillMaxSize()) {
        // header: `h-14 px-2`。
        Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = Space.s2), contentAlignment = Alignment.CenterStart) {
            Brand(away = logoAway, onTap = actions.onLogoTap)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val available = maxHeight
            var fixedHeight by remember { mutableIntStateOf(0) }
            val density = LocalDensity.current
            val together = with(density) { available - fixedHeight.toDp() } < LIST_MIN
            val fixed = @Composable { m: Modifier -> FixedPart(ui, actions, m.onSizeChanged { fixedHeight = it.height }) }
            if (together) {
                val scroll = rememberScrollState()
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    fixed(Modifier)
                    WorktreeList(ui, actions, scroll)
                }
            } else {
                val listScroll = rememberScrollState()
                Column(Modifier.fillMaxSize()) {
                    // 影を一覧の上に描く。
                    val tw = GashoTheme.tailwind
                    fixed(
                        Modifier.zIndex(1f).scrolledShadow(line = tw.white.copy(alpha = 0.07f), shadow = tw.black.copy(alpha = 0.25f)) {
                            listScroll.value > with(density) { 2.dp.toPx() }
                        },
                    )
                    WorktreeList(ui, actions, listScroll, Modifier.weight(1f).verticalScroll(listScroll))
                }
            }
        }
        if (onToggle != null) CollapseButton(collapsed, onToggle)
    }
}

/**
 * 下の「畳む」のボタン（`border-t border-neutral-800 p-2` の中の `h-9 gap-3 rounded-lg px-2.5 text-sm text-neutral-400`、絵は
 * PanelLeft 18px）。畳んでいるあいだは字を消し、押すと開く。Web の右の ⌘B の印は、アプリにキーボードのショートカットが無いので出さない。
 */
@Composable
private fun CollapseButton(collapsed: Boolean, onToggle: () -> Unit) {
    val tw = GashoTheme.tailwind
    val textAlpha by animateFloatAsState(if (collapsed) 0f else 1f, tween(150, easing = EaseInOut), label = "label")
    val line = tw.neutral800
    Box(
        Modifier
            .fillMaxWidth()
            .drawBehind { drawRect(line, size = Size(size.width, 1.dp.toPx())) }
            .padding(start = Space.s2, end = Space.s2, top = 1.dp + Space.s2, bottom = Space.s2),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(Radius.lg))
                .tappable(role = Role.Button, onClick = onToggle)
                .clearAndSetSemantics {
                    contentDescription = if (collapsed) "サイドバーを開く" else "サイドバーを畳む"
                    role = Role.Button
                    onClick { onToggle(); true }
                }
                .padding(horizontal = Space.s2_5),
            horizontalArrangement = Arrangement.spacedBy(Space.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                gasho.core.designsystem.component.Icon(Lucide.PanelLeft, contentDescription = null, size = 18.dp, tint = tw.neutral400)
            }
            Text("畳む", Modifier.graphicsLayer { alpha = textAlpha }, style = GashoTheme.type.sm, color = tw.neutral400, maxLines = 1)
        }
    }
}

/** ロゴの 🙏 の字の大きさ（`text-lg`）。 */
private val LOGO_SIZE = 18.sp

/**
 * ロゴ（Web の `Brand`: `h-9 gap-2 px-2.5 text-base font-semibold tracking-tight`、🙏 は `size-5` の中に `text-lg`）。押すと [onTap] に、
 * 押して離した時刻と 🙏 の場所を渡す。[away] のあいだは、🙏 が合掌の画面へ移っているので、ここの 🙏 を消す。
 */
@Composable
private fun Brand(away: Boolean, onTap: (at: Long, center: Offset, size: Dp) -> Unit) {
    val tap by rememberUpdatedState(onTap)
    var glyph by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Row(
        Modifier
            .fillMaxWidth()
            .height(36.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    val up = waitForUpOrCancellation() ?: return@awaitEachGesture
                    val at = glyph?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    tap(up.uptimeMillis, at.localToRoot(at.size.center.toOffset()), LOGO_SIZE.toDp())
                }
            }
            .padding(horizontal = Space.s2_5),
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(20.dp).onGloballyPositioned { glyph = it }.graphicsLayer { alpha = if (away) 0f else 1f },
            contentAlignment = Alignment.Center,
        ) { LogoGlyph(LOGO_SIZE) }
        // 畳んだサイドバーは、ロゴの 🙏 だけを出す。
        if (!LocalSidebarCollapsed.current) Text("Gasho", style = GashoTheme.type.base.semibold.copy(letterSpacing = (-0.025).em), maxLines = 1)
    }
}

/** 固定の部分（`px-2 pt-2 space-y-1`）: ページの項目と、worktree の見出し。 */
@Composable
private fun FixedPart(ui: SidebarUiState, actions: SidebarActions, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().background(GashoTheme.tailwind.neutral950).padding(start = Space.s2, end = Space.s2, top = Space.s2),
        verticalArrangement = Arrangement.spacedBy(Space.s1),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s0_5)) {
            for (item in ui.pages) {
                SidebarItem(
                    title = item.page.label,
                    icon = { Icon(item.page) },
                    active = ui.activeId == item.page.id,
                    badge = item.badge,
                    onClick = { actions.onOpen(item.page.route) },
                )
            }
        }
        WorktreeHeading(ui.worktrees, actions)
    }
}

@Composable
private fun Icon(page: SidebarPage) {
    val icon = when (page) {
        SidebarPage.Home -> Lucide.House
        SidebarPage.Devices -> Lucide.KeyRound
        SidebarPage.Plugins -> Lucide.Puzzle
        SidebarPage.Settings -> Lucide.Settings
    }
    gasho.core.designsystem.component.Icon(icon, contentDescription = null, size = 18.dp, tint = LocalItemColor.current)
}

/**
 * worktree の見出し（`flex items-center gap-1 pb-1 pl-2.5 pr-1 pt-4`、字は `text-xs text-neutral-500`）と、右の
 * 絞り込み・clone・「最後に使った順に戻す」のボタン（`SECTION_BUTTON`）。
 */
@Composable
private fun WorktreeHeading(section: WorktreeSection, actions: SidebarActions) {
    if (LocalSidebarCollapsed.current) {
        // 畳んだサイドバーは、見出しの代わりに線を引く（`mx-2.5 my-2 h-px bg-neutral-800`）。
        Box(Modifier.padding(horizontal = Space.s2_5, vertical = Space.s2).fillMaxWidth().height(1.dp).background(GashoTheme.tailwind.neutral800))
        return
    }
    val muted = GashoTheme.tailwind.neutral500
    Row(
        Modifier.fillMaxWidth().padding(start = Space.s2_5, end = Space.s1, top = Space.s4, bottom = Space.s1),
        horizontalArrangement = Arrangement.spacedBy(Space.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(section.title, style = GashoTheme.type.xs, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        RepoFilterButton(section.filter, actions)
        IconButton(icon = Lucide.BookOpen, label = "リポジトリを clone", onClick = actions.onCloneRepo, tint = muted)
        if (section.canRestoreOrder) {
            IconButton(icon = Lucide.ListRestart, label = "最後に使った順に戻す", onClick = actions.onRestoreOrder, tint = muted)
        }
    }
}

/**
 * 一覧の部分をスクロールして、固定の部分の下に行が入ったとき（[scrolled]）、固定の部分の下に線と影を付ける
 * （`shadow-[0_1px_0_rgba(255,255,255,0.07),0_8px_16px_-12px_rgba(0,0,0,0.25)]`）。
 */
private fun Modifier.scrolledShadow(line: Color, shadow: Color, scrolled: () -> Boolean): Modifier = drawWithContent {
    drawContent()
    if (!scrolled()) return@drawWithContent
    drawRect(line, topLeft = Offset(0f, size.height), size = Size(size.width, 1.dp.toPx()))
    val height = 8.dp.toPx()
    drawRect(
        Brush.verticalGradient(listOf(shadow, shadow.copy(alpha = 0f)), startY = size.height, endY = size.height + height),
        topLeft = Offset(0f, size.height),
        size = Size(size.width, height),
    )
}
