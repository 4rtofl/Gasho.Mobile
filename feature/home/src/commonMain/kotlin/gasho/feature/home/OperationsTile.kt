// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

/** 画面の操作の 1 回ずつの絵（Web の `OPERATION_ICONS` の `Gasho:screen.*`）。 */
private fun screenIcon(event: String): ImageVector? = when (event) {
    "Gasho:screen.screenshot" -> Lucide.Camera
    "Gasho:screen.zoom" -> Lucide.ZoomIn
    "Gasho:screen.click" -> Lucide.MousePointerClick
    "Gasho:screen.type_text" -> Lucide.Keyboard
    "Gasho:screen.key" -> Lucide.Command
    "Gasho:screen.scroll" -> Lucide.Mouse
    "Gasho:screen.move" -> Lucide.MousePointer2
    "Gasho:screen.drag" -> Lucide.HandGrab
    "Gasho:screen.devices" -> Lucide.MonitorSmartphone
    "Gasho:screen.wait" -> Lucide.Hourglass
    SCREEN_GROUP -> Lucide.Monitor
    else -> null
}

/** まとめた行を開いたときの、中の 1 回ずつの高さの上限（Web の `max-h-72`）。これより多いときは、中だけをスクロールする。 */
private val STEPS_MAX_HEIGHT = 288.dp

/**
 * 最近 Gasho に頼んだ操作（Web の `Operations`）: 新しい順に、絵と、何をしたか、その下にセッション（か working server）と時刻。
 * セッションがあれば、押すとそのセッションを開く。続けて呼んだ画面の操作をまとめた行は、押すと中の 1 回ずつを開け閉めし、右に矢印を出す。
 */
@Composable
internal fun Operations(lines: List<OperationLine>, onOpen: (Route) -> Unit) {
    if (lines.isEmpty()) {
        Text("まだ操作はありません。", style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground)
        return
    }
    // まとめた行の key は、いちばん古い 1 回で決まるので、新しい呼び出しが来ても開いたまま。
    var opened by remember { mutableStateOf(emptySet<String>()) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s0_5)) {
        for (line in lines) {
            if (line.steps.isEmpty()) {
                OperationRow(line, onOpen)
                continue
            }
            val open = line.key in opened
            GroupRow(line, open) { opened = if (open) opened - line.key else opened + line.key }
            if (open) Steps(line.steps, onOpen)
        }
    }
}

/** 1 回ずつの行（Web の `<li>` の 1 件）。セッションがあれば、押すとそれを開く。 */
@Composable
private fun OperationRow(line: OperationLine, onOpen: (Route) -> Unit) {
    val session = line.open
    val row = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(Radius.lg))
        .let { if (session != null) it.tappable { onOpen(session) } else it.semantics(mergeDescendants = true) { } }
        .padding(horizontal = Space.s2, vertical = Space.s1_5)
    Row(row, horizontalArrangement = Arrangement.spacedBy(Space.s2_5), verticalAlignment = Alignment.Top) {
        OperationIcon(line.event)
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

/**
 * 続けて呼んだ画面の操作をまとめた行（Web の `aria-expanded` のボタン）。押すと開け閉めし（セッションは開かない）、右端の矢印は、
 * 閉じているときは右、開いているときは下を向く。読み上げでは、開いているか閉じているかを言う。
 */
@Composable
private fun GroupRow(line: OperationLine, open: Boolean, onToggle: () -> Unit) {
    val row = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(Radius.lg))
        .tappable(onClick = onToggle)
        .semantics {
            stateDescription = if (open) "開いている" else "閉じている"
            if (open) collapse { onToggle(); true } else expand { onToggle(); true }
        }
        .padding(horizontal = Space.s2, vertical = Space.s1_5)
    Row(row, horizontalArrangement = Arrangement.spacedBy(Space.s2_5), verticalAlignment = Alignment.Top) {
        OperationIcon(line.event)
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
        Icon(
            Lucide.ChevronDown,
            contentDescription = null,
            size = Space.s3_5,
            tint = GashoTheme.tailwind.neutral500,
            modifier = Modifier.padding(top = Space.s0_5).rotate(if (open) 0f else -90f),
        )
    }
}

/**
 * まとめた行を開いた中（Web の `ml-6 max-h-72 overflow-y-auto border-l pl-1`）: 新しい順に、絵・要約（切らずに折り返す）・時刻。
 * 少し字下げして左に縦の線を引き、[STEPS_MAX_HEIGHT] を超えたら中でスクロールする。セッションがあれば、押すとそれを開く。
 */
@Composable
private fun Steps(steps: List<OperationLine>, onOpen: (Route) -> Unit) {
    val line = GashoTheme.tailwind.white.copy(alpha = 0.06f)
    Column(
        Modifier
            .padding(start = Space.s6)
            .heightIn(max = STEPS_MAX_HEIGHT)
            .drawBehind { drawRect(line, size = Size(1.dp.toPx(), size.height)) }
            .verticalScroll(rememberScrollState())
            .padding(start = Space.s1),
    ) {
        for (step in steps) {
            val session = step.open
            val row = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.lg))
                .let { if (session != null) it.tappable { onOpen(session) } else it.semantics(mergeDescendants = true) { } }
                .padding(horizontal = Space.s2, vertical = Space.s1)
            Row(row, horizontalArrangement = Arrangement.spacedBy(Space.s2_5), verticalAlignment = Alignment.Top) {
                OperationIcon(step.event)
                Column(Modifier.weight(1f)) {
                    // 末尾の「→ 済み」「→ 断られた（止まっている）」が見えるように、切らずに折り返す。
                    Text(step.text, style = GashoTheme.type.sm, color = GashoTheme.colors.foreground)
                    Text(step.time, style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun OperationIcon(event: String) = Icon(
    screenIcon(event) ?: operationIcon(event),
    contentDescription = null,
    size = Space.s3_5,
    tint = GashoTheme.tailwind.neutral500,
    modifier = Modifier.padding(top = Space.s0_5),
)
