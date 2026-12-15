// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.sidebar

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.IconButton
import gasho.core.designsystem.component.Menu
import gasho.core.designsystem.component.MenuAnchor
import gasho.core.designsystem.component.MenuCheckboxItem
import gasho.core.designsystem.component.MenuItem
import gasho.core.designsystem.component.MenuLabel
import gasho.core.designsystem.component.MenuNote
import gasho.core.designsystem.component.MenuSeparator
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.icon.Lucide

/**
 * worktree の行のメニュー（Web の `WorktreeContextMenu`）。長押しした所 [at] に開く。
 * 見出し（名前と、名前を付けていればその元）、「名前を変更…」、区切り、「削除…」（削除できなければ押せず、下に理由）。
 */
@Composable
internal fun WorktreeMenu(menu: WorktreeMenuUiState, at: Offset, onDismiss: () -> Unit, onRename: () -> Unit, onRemove: () -> Unit) {
    Menu(anchor = MenuAnchor.At(at), onDismiss = onDismiss, label = menu.title) {
        MenuLabel(menu.title, detail = menu.origin)
        MenuItem("名前を変更…", onClick = onRename, icon = Lucide.Pencil)
        MenuSeparator(inset = true)
        MenuItem("削除…", onClick = onRemove, icon = Lucide.Trash, enabled = menu.removeProblem == null, destructive = true)
        menu.removeProblem?.let { MenuNote(it) }
    }
}

/**
 * 絞り込みのボタンとメニュー（Web の `components/repo-filter.tsx` の `RepoFilter`）。ボタンの下に、右端をそろえて開く。
 * チェックを変えてもメニューは閉じない。「リポジトリを登録・解除…」は、メニューを閉じてからダイアログを開く。
 * 絞り込んでいるあいだは、ボタンの絵を白くする。
 */
@Composable
internal fun RepoFilterButton(filter: RepoFilterUiState, actions: SidebarActions) {
    var open by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val tw = GashoTheme.tailwind
    Box(Modifier.onGloballyPositioned { bounds = it.boundsInRoot() }) {
        IconButton(
            icon = Lucide.ListFilter,
            label = filter.label,
            onClick = { open = true },
            tint = if (filter.narrowing) tw.white else tw.neutral500,
        )
    }
    if (!open) return
    Menu(anchor = MenuAnchor.Below(bounds, alignEnd = true), onDismiss = { open = false }, label = "リポジトリで絞り込む") {
        MenuLabel("リポジトリで絞り込む")
        MenuCheckboxItem(checked = !filter.narrowing, onCheckedChange = { actions.onPickRepos(emptyList()) }) {
            Text("すべて", style = GashoTheme.type.sm, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        for (choice in filter.choices) {
            MenuCheckboxItem(checked = choice.picked, onCheckedChange = { on -> actions.onPickRepos(filter.toggled(choice.key, on)) }) {
                val muted = GashoTheme.colors.mutedForeground
                val text = buildAnnotatedString {
                    append(choice.name)
                    if (choice.machine != null) {
                        withStyle(SpanStyle(fontSize = 12.sp, color = muted)) { append(" · ${choice.machine}") }
                    }
                }
                Text(text, style = GashoTheme.type.sm, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        MenuSeparator()
        MenuLabel("表示")
        MenuCheckboxItem(checked = filter.nested, onCheckedChange = actions.onNest) {
            Text("worktree を入れ子にする", style = GashoTheme.type.sm, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        MenuSeparator()
        MenuItem(
            "リポジトリを登録・解除…",
            icon = Lucide.FolderGit2,
            onClick = {
                open = false
                actions.onRegisterRepos()
            },
        )
    }
}
