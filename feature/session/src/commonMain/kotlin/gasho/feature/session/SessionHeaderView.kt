// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Popover
import gasho.core.designsystem.component.PopoverAlign
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.isDesktop
import gasho.core.designsystem.medium
import gasho.core.designsystem.semibold
import gasho.core.designsystem.tight
import gasho.core.protocol.SessionRepo
import gasho.core.state.route.SessionPanel
import gasho.core.ui.AgentMark
import gasho.core.ui.BackLink
import gasho.core.ui.SessionState

// Web の `views/session.tsx` の `SessionView` のヘッダーと `components/repo-picker.tsx` の写し（Gasho.Web de26cba）。

/**
 * セッションのヘッダー（`space-y-2 border-b border-border px-4 py-3`）: ホームへ戻る所、どの working server のどのフォルダーか、
 * そのあとに確認待ち・リポジトリ・ブランチ・ファイル・PR・最終更新・費用を折り返して並べる。スマホでは、名前と状態は上のバーに出す。
 * 幅の広い形（`md:`）では上のバーが無いので、名前（`text-lg font-semibold tracking-tight`）を場所の上に、状態を右に出し、
 * 左右を 24dp 空ける（`md:px-6`）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SessionHeaderView(header: SessionHeader, onHome: () -> Unit, onOpenPanel: (SessionPanel) -> Unit) {
    val colors = GashoTheme.colors
    val muted = colors.mutedForeground
    val xs = GashoTheme.type.xs
    val uri = LocalUriHandler.current
    val desktop = isDesktop()
    val inset = if (desktop) 24.dp else 16.dp
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val px = 1.dp.toPx()
                drawRect(colors.border, Offset(0f, size.height - px), Size(size.width, px))
            }
            .padding(start = inset, end = inset, top = 12.dp, bottom = 13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // まわりの文字は 16px・行の高さ 24px。下の 8px は `space-y-2` の空きが行に入るので、上だけ空く（Web の見本で測った）。
        BackLink(onHome, Modifier.padding(top = 3.dp))
        val where = @Composable {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                header.agent?.let { AgentMark(it) }
                Text(header.where, style = xs, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (desktop) {
            // `flex items-start justify-between gap-3`
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        header.title,
                        Modifier.semantics { heading() },
                        style = GashoTheme.type.lg.semibold.tight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    where()
                }
                SessionState(header.status, header.hibernation)
            }
        } else {
            where()
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            header.waiting?.let { Text(it, style = xs, color = GashoTheme.tailwind.amber400) }
            when (val repo = header.repo) {
                is HeaderRepo.Several -> {
                    RepoPicker(repo.repos)
                    WithIcon(Lucide.GitBranch) {
                        Text("ブランチ…", Modifier.tappable { onOpenPanel(SessionPanel.Graph()) }, style = xs, color = muted)
                    }
                }
                is HeaderRepo.Link -> Text(repo.text, Modifier.tappable { uri.openUri(repo.url) }, style = xs, color = muted)
                is HeaderRepo.Plain -> Text(repo.text, style = xs, color = muted)
            }
            header.branch?.let { branch ->
                WithIcon(Lucide.GitBranch) {
                    Text(branch, Modifier.tappable { onOpenPanel(SessionPanel.Graph(header.onlyRepo)) }, style = xs, color = muted)
                    header.branchUrl?.let { url ->
                        Box(
                            Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .tappable { uri.openUri(url) }
                                .semantics { contentDescription = "$branch を GitHub で開く" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Lucide.ExternalLink, contentDescription = null, size = 12.dp, tint = muted)
                        }
                    }
                }
            }
            if (header.files) {
                WithIcon(Lucide.FolderOpen, Modifier.tappable { onOpenPanel(SessionPanel.Files()) }) {
                    Text("ファイル", style = xs, color = muted)
                }
            }
            for (p in header.prLinks) {
                WithIcon(Lucide.GitPullRequest, Modifier.tappable { uri.openUri(p.url) }) {
                    Text("#${p.number}", style = xs, color = muted)
                }
            }
            Text(header.lastActivity, style = xs, color = muted)
            header.cost?.let { Text(it, style = xs, color = muted) }
        }
    }
}

/** 14dp の絵と、その右の文字（`inline-flex items-center gap-1`）。 */
@Composable
private fun WithIcon(icon: ImageVector, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, size = 14.dp, tint = GashoTheme.colors.mutedForeground)
        content()
    }
}

/** 「複数のリポジトリ…」: 押すと、セッションのフォルダーの中のリポジトリの一覧を出す。選ぶと GitHub で開く。 */
@Composable
private fun RepoPicker(repos: List<SessionRepo>) {
    var open by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val colors = GashoTheme.colors
    val uri = LocalUriHandler.current
    Text(
        "複数のリポジトリ…",
        Modifier.onGloballyPositioned { bounds = it.boundsInRoot() }.tappable { open = true },
        style = GashoTheme.type.xs,
        color = if (open) colors.foreground else colors.mutedForeground,
    )
    if (!open) return
    Popover(anchor = bounds, onDismiss = { open = false }, align = PopoverAlign.Start, contentPadding = PaddingValues(6.dp), label = "リポジトリ") {
        Text(
            "リポジトリ（${repos.size}）",
            Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 6.dp),
            style = GashoTheme.type.xs,
            color = colors.mutedForeground,
        )
        Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
            for (r in repos) {
                val github = r.github
                val detail = listOfNotNull(github?.let { "${it.owner}/${it.name}" }, r.branch).joinToString(" · ")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .then(
                            if (github != null) {
                                Modifier.tappable {
                                    open = false
                                    uri.openUri(github.url)
                                }
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            r.path,
                            style = GashoTheme.type.sm.medium,
                            color = if (github != null) colors.foreground else colors.mutedForeground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (detail.isNotEmpty()) Text(detail, style = GashoTheme.type.xs, color = colors.mutedForeground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (github != null) {
                        Icon(Lucide.ExternalLink, contentDescription = null, size = 14.dp, tint = colors.mutedForeground)
                    } else {
                        Text("GitHub なし", style = GashoTheme.type.xs, color = colors.mutedForeground)
                    }
                }
            }
        }
    }
}
