// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.graph

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.BorderedList
import gasho.core.designsystem.component.ErrorText
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.PanelButton
import gasho.core.designsystem.component.RepoTabs
import gasho.core.designsystem.component.SidePanel
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.tabularNums

/** ブランチのグラフのパネルの操作。 */
class GraphActions(
    /** セッションに戻る。 */
    val onClose: () -> Unit,
    val onReload: () -> Unit,
    /** タブでリポジトリを選ぶ。 */
    val onSelectRepo: (String) -> Unit,
    /** ブランチの一覧を開く・閉じる。 */
    val onBranchList: (Boolean) -> Unit,
)

/** ブランチのグラフのパネル（Web の `GraphPanel`）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GraphPanel(ui: GraphUiState, actions: GraphActions) {
    val muted = GashoTheme.colors.mutedForeground
    if (ui is GraphUiState.Missing) {
        SidePanel(title = "ブランチグラフ", onClose = actions.onClose) { Text(ui.text, style = GashoTheme.type.sm, color = muted) }
        return
    }
    ui as GraphUiState.Shown
    val uri = LocalUriHandler.current
    SidePanel(
        title = "ブランチグラフ",
        subtitle = ui.subtitle,
        onClose = actions.onClose,
        actions = {
            ui.githubUrl?.let { url -> PanelButton("GitHub", onClick = { uri.openUri(url) }, icon = Lucide.ExternalLink, iconAfter = true) }
            PanelButton(null, onClick = actions.onReload, icon = Lucide.RefreshCw, spinning = ui.loading, label = "再読み込み", enabled = !ui.loading && ui.online)
        },
    ) {
        val tabs = ui.tabs
        val selected = ui.selected
        if (tabs != null && selected != null) RepoTabs(tabs, selected, actions.onSelectRepo)
        Column(verticalArrangement = Arrangement.spacedBy(Space.s5)) {
            if (ui.loaded) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s1)) {
                    val xs = GashoTheme.type.xs
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s1), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Lucide.GitBranch, contentDescription = null, size = 14.dp, tint = muted)
                        Text(ui.head, style = xs, color = muted)
                    }
                    ui.changes?.let { Text(it, style = xs, color = muted) }
                    ui.loadedAt?.let { Text(it, style = xs, color = muted) }
                }
            }
            if (!ui.online) Text("${ui.machineName} はオフラインです。", style = GashoTheme.type.sm, color = muted)
            ui.error?.let { ErrorText(it) }
            if (!ui.loaded && ui.loading) Text("読み込み中…", style = GashoTheme.type.sm, color = muted)
            if (ui.loaded) {
                BranchList(ui.branches, ui.branchListOpen, actions.onBranchList)
                Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
                    Text("コミット", Modifier.semantics { heading() }, style = GashoTheme.type.sm.medium)
                    if (ui.commits.isEmpty()) {
                        Text("コミットはまだありません。", style = GashoTheme.type.sm, color = muted)
                    } else {
                        val shape = RoundedCornerShape(Radius.xl)
                        Box(Modifier.fillMaxWidth().cssBorder(GashoTheme.colors.border, shape).clip(shape).padding(vertical = Space.s1)) {
                            CommitGraph(ui.commits, ui.layout)
                        }
                    }
                    if (ui.truncated) Text("新しいものから ${ui.commits.size} 件を表示しています。", style = GashoTheme.type.xs, color = muted)
                }
            }
        }
    }
}

/** ローカルのブランチ（チェックアウト中を先頭に）と、追っていないリモートのブランチ（`BranchList`）。開くかは端末に残す。 */
@Composable
private fun BranchList(branches: List<BranchUi>, open: Boolean, onOpen: (Boolean) -> Unit) {
    val colors = GashoTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
        // 見出し（h3）の行は 24px（16px の字の 1.5 倍）で、ボタン（20px）はその上に寄り、下が 4px 空く。
        Row(
            Modifier
                .padding(bottom = Space.s1)
                .tappable { onOpen(!open) }
                .semantics {
                    heading()
                    stateDescription = if (open) "開いている" else "閉じている"
                },
            horizontalArrangement = Arrangement.spacedBy(Space.s1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Lucide.ChevronRight, contentDescription = null, size = 16.dp, tint = colors.mutedForeground, modifier = Modifier.rotate(if (open) 90f else 0f))
            Text("ブランチ（${branches.size}）", style = GashoTheme.type.sm.medium)
        }
        if (open) BorderedList(branches) { BranchRow(it) }
    }
}

@Composable
private fun BranchRow(b: BranchUi) {
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    val uri = LocalUriHandler.current
    val style = GashoTheme.type.xs.copy(fontSize = 13.sp)
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (b.head) Modifier.background(tw.emerald500.copy(alpha = 0.07f)) else Modifier)
            .padding(horizontal = Space.s3, vertical = Space.s2),
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (b.remote) Lucide.Cloud else Lucide.GitBranch,
            contentDescription = if (b.remote) "リモートのブランチ" else "ローカルのブランチ",
            size = 14.dp,
            tint = if (b.head) tw.emerald400 else if (b.remote) tw.sky300 else colors.mutedForeground,
        )
        // 名前とチェックアウト中の札。入らなければ名前を縮める（`min-w-0 truncate`）。右の上流と GitHub は `ml-auto`。
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
            Text(b.name, Modifier.weight(1f, fill = false), style = style.copy(fontFamily = GashoTheme.type.mono), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (b.head) {
                Text(
                    "チェックアウト中",
                    Modifier.background(tw.emerald500.copy(alpha = 0.15f), RoundedCornerShape(Radius.md)).padding(horizontal = 6.dp),
                    style = GashoTheme.type.xs.copy(fontSize = 11.sp),
                    color = tw.emerald300,
                    maxLines = 1,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalAlignment = Alignment.CenterVertically) {
            when (val u = b.upstream) {
                is Upstream.Note -> Text(u.text, style = GashoTheme.type.xs, color = colors.mutedForeground, maxLines = 1)
                is Upstream.Counts -> Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                    if (u.ahead > 0) Text("↑${u.ahead}", Modifier.semantics { contentDescription = "${u.upstream} にまだ push していないコミット ${u.ahead} 件" }, style = GashoTheme.type.xs.tabularNums, color = tw.amber300)
                    if (u.behind > 0) Text("↓${u.behind}", Modifier.semantics { contentDescription = "${u.upstream} にあって、まだ取り込んでいないコミット ${u.behind} 件" }, style = GashoTheme.type.xs.tabularNums, color = tw.sky300)
                }
                null -> Unit
            }
            b.url?.let { url ->
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(Radius.md))
                        .tappable { uri.openUri(url) }
                        .semantics { contentDescription = "${b.name} を GitHub で開く" },
                    contentAlignment = Alignment.Center,
                ) { Icon(Lucide.ExternalLink, contentDescription = null, size = 14.dp, tint = colors.mutedForeground) }
            }
        }
    }
}
