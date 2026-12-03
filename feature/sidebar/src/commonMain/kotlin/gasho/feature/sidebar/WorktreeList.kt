package gasho.feature.sidebar

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.ReorderScope
import gasho.core.designsystem.component.ReorderableColumn
import gasho.core.designsystem.component.StatusDot
import gasho.core.designsystem.component.UnreadBell
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.state.worktree.DotColor
import gasho.core.state.worktree.StatusDotLook

/**
 * worktree の一覧（`px-2 pt-0.5 pb-2 space-y-0.5`）。一番上の段の行は、右のつまみで並べ替えられる（入れ子の子は親と一緒に動く）。
 * 行を押すとその画面を開き、長押しで行のメニューを、押した所に開く。
 */
@Composable
internal fun WorktreeList(ui: SidebarUiState, actions: SidebarActions, scrollState: ScrollState, modifier: Modifier = Modifier) {
    var menu by remember { mutableStateOf<Pair<WorktreeRow, Offset>?>(null) }
    val openMenu = { row: WorktreeRow, at: Offset -> menu = row to at }
    ReorderableColumn(
        items = ui.worktrees.rows,
        key = { it.id },
        label = { it.title },
        onReorder = actions.onReorder,
        gap = Space.s0_5,
        scrollState = scrollState,
        modifier = modifier.fillMaxWidth().padding(start = Space.s2, end = Space.s2, top = Space.s0_5, bottom = Space.s2),
    ) { row, lifted ->
        RootRow(row, lifted, ui.activeId, actions, openMenu)
    }
    menu?.let { (row, at) ->
        WorktreeMenu(
            menu = row.menu,
            at = at,
            onDismiss = { menu = null },
            onRename = {
                menu = null
                actions.onRename(row.id)
            },
            onRemove = {
                menu = null
                actions.onRemove(row.id)
            },
        )
    }
}

/**
 * 一番上の段の行と、その下の入れ子（Web の `renderItem` の sort のある形）。動かしているあいだは、行と入れ子をまとめて浮かせる
 * （`bg-neutral-900 shadow-lg ring-1 ring-white/10`）。
 */
@Composable
private fun ReorderScope.RootRow(
    row: WorktreeRow,
    lifted: Boolean,
    activeId: String?,
    actions: SidebarActions,
    openMenu: (WorktreeRow, Offset) -> Unit,
) {
    val shape = RoundedCornerShape(Radius.lg)
    val look = if (lifted) {
        Modifier
            .shadow(10.dp, shape)
            .background(GashoTheme.tailwind.neutral900, shape)
            .border(1.dp, GashoTheme.tailwind.white.copy(alpha = 0.1f), shape)
    } else {
        Modifier
    }
    Column(look) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RowWithFold(row, activeId, actions, openMenu, Modifier.weight(1f), moveActions(row.id))
            // つまみ（`h-9 w-7`、GripVertical 16px）。押して動かすと並べ替える。読み上げでは行の「上に移す」「下に移す」を使う。
            Box(
                Modifier.size(width = 28.dp, height = 36.dp).dragHandle(row.id).clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Lucide.GripVertical, contentDescription = null, size = 16.dp, tint = GashoTheme.tailwind.neutral500)
            }
        }
        Nested(row, activeId, actions, openMenu)
    }
}

/** 入れ子の子（`ml-[19px] mt-0.5 border-l border-neutral-800 pl-1 space-y-0.5`）。子の子も同じに入れる。 */
@Composable
private fun Nested(row: WorktreeRow, activeId: String?, actions: SidebarActions, openMenu: (WorktreeRow, Offset) -> Unit) {
    val nest = row.nest ?: return
    if (nest.rows.isEmpty()) return
    val line = GashoTheme.tailwind.neutral800
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 19.dp, top = Space.s0_5)
            .drawBehind { drawRect(line, size = androidx.compose.ui.geometry.Size(1.dp.toPx(), size.height)) }
            .padding(start = 1.dp + Space.s1)
            .semantics { contentDescription = "「${row.title}」の下" },
        verticalArrangement = Arrangement.spacedBy(Space.s0_5),
    ) {
        for (child in nest.rows) {
            RowWithFold(child, activeId, actions, openMenu, Modifier.fillMaxWidth())
            Nested(child, activeId, actions, openMenu)
        }
    }
}

/** 行と、子があれば左の「畳む」ボタン（`absolute -left-1 h-6 w-4`、ChevronRight 12px、開いていれば 90 度回す）。 */
@Composable
private fun RowWithFold(
    row: WorktreeRow,
    activeId: String?,
    actions: SidebarActions,
    openMenu: (WorktreeRow, Offset) -> Unit,
    modifier: Modifier,
    moveActions: List<androidx.compose.ui.semantics.CustomAccessibilityAction> = emptyList(),
) {
    Box(modifier) {
        SidebarItem(
            title = row.title,
            description = row.description,
            badge = row.badge,
            active = activeId == row.id,
            icon = { Dot(row.dot) },
            onClick = { actions.onOpen(row.open) },
            onLongClick = { at -> openMenu(row, at) },
            actions = moveActions,
        )
        val nest = row.nest
        if (nest != null) {
            // 開くと 90 度回す（`transition-transform duration-200`）。
            val angle by animateFloatAsState(if (nest.folded) 0f else 90f, tween(200, easing = FastOutSlowInEasing), label = "fold")
            val label = "「${row.title}」の下を${if (nest.folded) "開く" else "畳む"}"
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (-4).dp)
                    .size(width = 16.dp, height = 24.dp)
                    // すぐ右に行の点があるので、押せる範囲は横に広げない。
                    .tappable(widenTouch = false) { actions.onFold(row.id, !nest.folded) }
                    .semantics {
                        contentDescription = label
                        stateDescription = if (nest.folded) "畳んでいます" else "開いています"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Lucide.ChevronRight,
                    contentDescription = null,
                    size = 12.dp,
                    tint = GashoTheme.tailwind.neutral500,
                    modifier = Modifier.rotate(angle),
                )
            }
        }
    }
}

/** 行の点（Web の `StatusDot`）。 */
@Composable
internal fun Dot(look: StatusDotLook) {
    when (look) {
        StatusDotLook.Bell -> UnreadBell()
        is StatusDotLook.Circle -> StatusDot(look.color?.let { dotColor(it) }, look.ping)
    }
}

/** 点の色の名前（`core/state`）を、同じ名前の Tailwind の色にする。 */
@Composable
private fun dotColor(color: DotColor): Color {
    val tw = GashoTheme.tailwind
    return when (color) {
        DotColor.Amber500 -> tw.amber500
        DotColor.Emerald500 -> tw.emerald500
        DotColor.Neutral500 -> tw.neutral500
        DotColor.Neutral700 -> tw.neutral700
    }
}
