// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.state.route.Route

/** 操作の種類の絵（Web の `OPERATION_ICONS`）。 */
private fun operationIcon(event: String): ImageVector = when (event) {
    "Gasho:session.launch" -> Lucide.Rocket
    "Gasho:session.input" -> Lucide.Send
    "Gasho:session.interrupt" -> Lucide.Square
    "Gasho:session.stopTask" -> Lucide.CircleStop
    "Gasho:session.rename" -> Lucide.Pencil
    "Gasho:session.fork" -> Lucide.GitFork
    "Gasho:session.remove" -> Lucide.Trash
    "Gasho:session.end" -> Lucide.Power
    "Gasho:permission.answer" -> Lucide.ShieldCheck
    "Gasho:folder.create" -> Lucide.FolderPlus
    "Gasho:repo.clone" -> Lucide.FolderDown
    "Gasho:repo.register" -> Lucide.FolderGit2
    "Gasho:repo.unregister" -> Lucide.FolderMinus
    "Gasho:file.write" -> Lucide.FilePen
    "Gasho:worktree.remove" -> Lucide.FolderX
    "Gasho:daemon.update" -> Lucide.CircleArrowUp
    "Gasho:terminal.open", "Gasho:terminal.close", "Gasho:terminal.end" -> Lucide.SquareTerminal
    else -> if (event.startsWith("Gasho:plugin.")) Lucide.Puzzle else Lucide.Send
}

/**
 * 最近 Gasho に頼んだ操作（Web の `Operations`）: 新しい順に、絵と、何をしたか、その下にセッション（か working server）と時刻。
 * セッションがあれば、押すとそのセッションを開く。
 */
@Composable
internal fun Operations(lines: List<OperationLine>, onOpen: (Route) -> Unit) {
    if (lines.isEmpty()) {
        Text("まだ操作はありません。", style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s0_5)) {
        for (line in lines) {
            val open = line.open
            val row = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.lg))
                .let { if (open != null) it.tappable { onOpen(open) } else it.semantics(mergeDescendants = true) { } }
                .padding(horizontal = Space.s2, vertical = Space.s1_5)
            Row(row, horizontalArrangement = Arrangement.spacedBy(Space.s2_5), verticalAlignment = Alignment.Top) {
                Icon(
                    operationIcon(line.event),
                    contentDescription = null,
                    size = Space.s3_5,
                    tint = GashoTheme.tailwind.neutral500,
                    modifier = Modifier.padding(top = Space.s0_5),
                )
                Column(Modifier.weight(1f)) {
                    Text(line.text, style = GashoTheme.type.sm, color = GashoTheme.colors.foreground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${line.where} · ${line.time}",
                        style = GashoTheme.type.xs,
                        color = GashoTheme.colors.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
