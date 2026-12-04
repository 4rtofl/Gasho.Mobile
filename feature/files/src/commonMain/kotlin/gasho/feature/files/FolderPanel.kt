package gasho.feature.files

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.bleedX
import gasho.core.designsystem.component.BorderedList
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.ErrorText
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.PanelButton
import gasho.core.designsystem.component.SidePanel
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.TextField
import gasho.core.designsystem.component.breakAnywhere
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.tabularNums
import gasho.core.protocol.CommandResult
import kotlinx.coroutines.launch

/** フォルダーのパネルの操作。 */
class FolderActions(
    /** セッションに戻る。 */
    val onClose: () -> Unit,
    /** フォルダーかファイルを開く（[folder] ならフォルダー）。 */
    val onOpen: (path: String, folder: Boolean) -> Unit,
    val onReload: () -> Unit,
    /** 空のファイル [path] を作り、作れたら書いて開く。 */
    val onCreate: suspend (path: String) -> CommandResult,
)

/** フォルダーのパネル（Web の `FolderPanel`）: 中のフォルダーとファイル。どれも押すと開く。 */
@Composable
fun FolderPanel(ui: FolderUiState, actions: FolderActions) {
    if (ui is FolderUiState.Missing) {
        SidePanel(title = "ファイル", onClose = actions.onClose) { MutedText(ui.text) }
        return
    }
    ui as FolderUiState.Shown
    var creating by remember { mutableStateOf(false) }
    SidePanel(
        title = "ファイル",
        subtitle = ui.place.subtitle,
        onClose = actions.onClose,
        actions = {
            PanelButton(
                "新しいファイル",
                onClick = { creating = true },
                icon = Lucide.FilePlus,
                enabled = ui.place.online && !creating,
            )
            ReloadButton(loading = ui.loading, enabled = !ui.loading && ui.place.online, onClick = actions.onReload)
        },
    ) {
        Breadcrumbs(ui.place.root, ui.path, file = null, onOpen = { actions.onOpen(it, true) })
        if (creating) NewFileForm(ui.path, onCreate = actions.onCreate, onCancel = { creating = false })
        Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
            if (!ui.place.online) MutedText("${ui.place.machineName} はオフラインです。")
            ui.error?.let { ErrorText(breakAnywhere(it)) }
            val entries = ui.entries
            if (entries == null && ui.loading) MutedText("読み込み中…")
            if (entries != null) {
                if (entries.isEmpty()) {
                    MutedText("このフォルダーは空です。")
                } else {
                    BorderedList(entries) { e -> EntryRow(e, onOpen = { actions.onOpen(e.path, e.icon == EntryIcon.Folder || e.icon == EntryIcon.FolderLink) }) }
                }
            }
            if (ui.truncated && entries != null) SmallMuted("名前の順に、最初の ${entries.size} 件を表示しています。")
            ui.loadedAt?.let { SmallMuted(it) }
        }
    }
}

/** パネルの再読み込みのボタン（`RefreshCw`。読み込んでいるあいだは回す）。 */
@Composable
internal fun ReloadButton(loading: Boolean, enabled: Boolean, onClick: () -> Unit) {
    PanelButton(null, onClick = onClick, icon = Lucide.RefreshCw, spinning = loading, label = "再読み込み", enabled = enabled)
}

@Composable
internal fun MutedText(text: String) {
    Text(text, style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground)
}

@Composable
internal fun SmallMuted(text: String) {
    Text(text, style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground)
}

@Composable
private fun EntryRow(e: EntryUi, onOpen: () -> Unit) {
    val colors = GashoTheme.colors
    val icon: ImageVector = when (e.icon) {
        EntryIcon.Folder -> Lucide.Folder
        EntryIcon.FolderLink -> Lucide.FolderSymlink
        EntryIcon.File -> Lucide.FileText
        EntryIcon.FileLink -> Lucide.FileSymlink
        EntryIcon.Image -> Lucide.FileImage
        EntryIcon.Other -> Lucide.FileQuestionMark
    }
    val folder = e.icon == EntryIcon.Folder || e.icon == EntryIcon.FolderLink
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (e.why != null) Modifier.alpha(0.6f) else Modifier.tappable(role = Role.Button, onClick = onOpen))
            .padding(horizontal = Space.s3, vertical = Space.s2),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, size = 16.dp, tint = if (folder) GashoTheme.tailwind.sky400 else colors.mutedForeground)
        Text(e.name, Modifier.weight(1f), style = GashoTheme.type.sm, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (e.unsaved) Text("未保存", style = GashoTheme.type.xs, color = GashoTheme.tailwind.amber400, maxLines = 1)
        val side = e.why ?: e.size?.let { size -> e.time?.let { "$size · $it" } ?: size }
        if (side != null) Text(side, style = GashoTheme.type.xs.tabularNums, color = colors.mutedForeground, maxLines = 1)
    }
}

/** 今の場所: セッションのフォルダーと、途中のフォルダー（押すと開く）、ファイル（[file]）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Breadcrumbs(root: String, path: String, file: String?, onOpen: (String) -> Unit) {
    val colors = GashoTheme.colors
    val steps = pathSteps(path)
    val style = GashoTheme.type.sm
    @Composable
    fun step(name: String, here: Boolean, onClick: () -> Unit, icon: Boolean = false) {
        Row(
            Modifier
                .clip(RoundedCornerShape(4.dp))
                .then(if (here) Modifier else Modifier.tappable(onClick = onClick))
                .padding(horizontal = Space.s1, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.s1_5),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon) Icon(Lucide.FolderOpen, contentDescription = null, size = 14.dp, tint = if (here) colors.foreground else colors.mutedForeground)
            Text(breakAnywhere(name), style = if (here) style.medium else style, color = if (here) colors.foreground else colors.mutedForeground)
        }
    }

    @Composable
    fun sep() = Icon(Lucide.ChevronRight, contentDescription = null, size = 14.dp, tint = colors.mutedForeground)
    FlowRow(
        Modifier.padding(bottom = Space.s3).bleedX(Space.s1),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        step(root, here = steps.isEmpty() && file == null, onClick = { onOpen("") }, icon = true)
        steps.forEachIndexed { i, (name, p) ->
            sep()
            step(name, here = i == steps.lastIndex && file == null, onClick = { onOpen(p) })
        }
        if (file != null) {
            sep()
            step(file, here = true, onClick = {})
        }
    }
}

/** 出しているフォルダーに空のファイルを作り、エディターで開く（エディターの「新しいファイル」と同じ）。 */
@Composable
private fun NewFileForm(dir: String, onCreate: suspend (String) -> CommandResult, onCancel: () -> Unit) {
    val name = rememberTextFieldState()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    // ボタンで開いたので、すぐ打てるようにする。
    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(name) { snapshotFlow { name.text.toString() }.collect { error = null } }
    val submit = submit@{
        if (busy) return@submit
        val typed = name.text.toString()
        newFileNameProblem(typed)?.let {
            error = it
            return@submit
        }
        busy = true
        error = null
        scope.launch {
            val r = onCreate(joinPath(dir, typed))
            busy = false
            if (!r.ok) error = r.error ?: "作れませんでした。"
        }
        Unit
    }
    val shape = RoundedCornerShape(Radius.xl)
    Column(
        Modifier.padding(bottom = Space.s3).fillMaxWidth().cssBorder(GashoTheme.colors.border, shape).padding(Space.s3),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
            val label = "新しいファイルの名前（このフォルダーに作ります）"
            Text(label, style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground)
            TextField(
                name,
                label = label,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                // スマホでは 16px（iOS が欄を拡大しない大きさ）。
                style = GashoTheme.type.base,
                placeholder = "memo.md",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                onKeyboardAction = { submit() },
                enabled = !busy,
            )
        }
        error?.let { ErrorText(it) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s2, Alignment.End)) {
            Button("キャンセル", onClick = onCancel, kind = ButtonKind.Secondary, enabled = !busy)
            Button(if (busy) "作っています…" else "作る", onClick = { submit() }, enabled = !busy && name.text.isNotBlank())
        }
    }
}
