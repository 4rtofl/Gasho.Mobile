package gasho.feature.files

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.ConfirmDialog
import gasho.core.designsystem.component.ErrorText
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.PanelButton
import gasho.core.designsystem.component.PanelButtonLook
import gasho.core.designsystem.component.SidePanel
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.breakAnywhere
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.tabularNums
import gasho.core.protocol.CommandResult
import gasho.core.state.files.FileDraft
import gasho.core.state.files.isDirty
import gasho.core.state.format.clockTime
import gasho.core.ui.LocalClock
import gasho.core.ui.LocalTimeZone
import kotlinx.coroutines.launch

/** ファイルのパネルの操作。 */
class FileActions(
    /** セッションに戻る。 */
    val onClose: () -> Unit,
    /** フォルダーを開く（今の場所のフォルダーを押したとき）。 */
    val onOpenFolder: (path: String) -> Unit,
    val onReload: () -> Unit,
    /** このファイルの下書きを置く。null なら捨てる。 */
    val onDraft: (FileDraft?) -> Unit,
    /** [content] を書く。[baseHash] があれば、その版の上にだけ書く。 */
    val onSave: suspend (content: String, baseHash: String?) -> CommandResult,
    val onWrap: (Boolean) -> Unit,
    val onSource: (Boolean) -> Unit,
)

/** 聞いていること（Web の `window.confirm`）。 */
private enum class Asking(val message: String) {
    Close("保存していない変更を捨てて、編集をやめますか？"),
    Reload("編集した内容を捨てて、いまのファイルを読み込み直しますか？"),
}

/**
 * ファイルのパネル（Web の `FilePanel`）: 行番号の付いた文字（Markdown と SVG は表示したものでも）、画像、出さないわけ。
 * 文字のファイルは「編集」でエディターで開く。書いたものはアプリを開いているあいだ残り（core/state の `FileDrafts`）、
 * 読んだ版の上にだけ保存する（そのあいだに Claude が書いたものを消さないため）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilePanel(ui: FileUiState, actions: FileActions) {
    if (ui is FileUiState.Missing) {
        SidePanel(title = ui.title, onClose = actions.onClose) { MutedText(ui.text) }
        return
    }
    ui as FileUiState.Shown
    val scope = rememberCoroutineScope()
    val clock = LocalClock.current
    val zone = LocalTimeZone.current
    val draft = ui.draft
    val dirty = ui.dirty
    val text = ui.file?.text
    val online = ui.place.online
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // 最後の保存を断られた: 読んだあとでファイルが変わっていた。
    var conflict by remember { mutableStateOf(false) }
    var savedAt by remember { mutableStateOf<Long?>(null) }
    var asking by remember { mutableStateOf<Asking?>(null) }
    val latest by rememberUpdatedState(draft)

    // 変えずに離れたら、エディターを閉じる（戻るとファイルを出す）。保存していない変更は、あとのために残す。
    DisposableEffect(ui.path) { onDispose { if (!latest.isDirty) actions.onDraft(null) } }

    fun reset() {
        error = null
        conflict = false
        savedAt = null
    }

    fun edit() {
        val t = text ?: return
        val e = toEditable(t)
        actions.onDraft(FileDraft(value = e.value, original = e.value, baseHash = ui.file?.hash, eol = e.eol, bom = e.bom))
        reset()
    }

    /** 書き始めた版の上に保存する。[overwrite] なら、今のファイルが何であっても書く。 */
    fun save(overwrite: Boolean = false) {
        val d = latest ?: return
        if (saving) return
        saving = true
        error = null
        scope.launch {
            val r = actions.onSave(fromEditable(d.value, d.eol, d.bom), if (overwrite) null else d.baseHash)
            if (r.ok) {
                // 保存しているあいだに打ったものは、まだ保存していない。
                latest?.let { actions.onDraft(it.copy(original = d.value, baseHash = r.written?.hash)) }
                conflict = false
                savedAt = clock.now().toEpochMilliseconds()
            } else {
                conflict = r.conflict == true
                error = if (r.conflict == true) null else r.error ?: "保存できませんでした。"
            }
            saving = false
        }
    }

    fun close() {
        actions.onDraft(null)
        reset()
    }

    fun discardAndReload() {
        actions.onDraft(null)
        reset()
        actions.onReload()
    }

    SidePanel(
        title = ui.name,
        subtitle = ui.place.subtitle,
        onClose = actions.onClose,
        actions = {
            if (draft != null) {
                PanelButton(if (dirty) "やめる" else "閉じる", onClick = { if (dirty) asking = Asking.Close else close() }, enabled = !saving)
                PanelButton(if (saving) "保存中…" else "保存", onClick = { save() }, enabled = !saving && dirty && online, look = PanelButtonLook.Primary)
            } else {
                if (text != null) PanelButton("編集", onClick = ::edit, icon = Lucide.Pencil, enabled = online && ui.file.writable)
                ReloadButton(loading = ui.loading, enabled = !ui.loading && online, onClick = actions.onReload)
            }
        },
    ) {
        Column(
            Modifier.onPreviewKeyEvent { e ->
                val saveKey = draft != null && (e.isMetaPressed || e.isCtrlPressed) && !e.isAltPressed && e.key == Key.S
                if (saveKey && e.type == KeyEventType.KeyDown && dirty && online) save()
                saveKey
            },
        ) {
            Breadcrumbs(ui.place.root, parentPath(ui.path), file = ui.name, onOpen = actions.onOpenFolder)
            val file = ui.file
            if (file != null) {
                FlowRow(
                    Modifier.fillMaxWidth().padding(bottom = Space.s3),
                    horizontalArrangement = Arrangement.spacedBy(Space.s3),
                    verticalArrangement = Arrangement.spacedBy(Space.s2),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    val muted = GashoTheme.colors.mutedForeground
                    val xs = GashoTheme.type.xs
                    ui.size?.let { Text(it, style = xs.tabularNums, color = muted) }
                    ui.updated?.let { Text(it, style = xs, color = muted) }
                    ui.lines?.let { Text(it, style = xs.tabularNums, color = muted) }
                    if (ui.crlf) Text("CRLF", style = xs, color = muted)
                    if (!file.writable) Text("読み取り専用", style = xs, color = GashoTheme.tailwind.amber400)
                    if (dirty) Text("未保存の変更があります", style = xs, color = GashoTheme.tailwind.amber400)
                    if (text != null) {
                        // 右へ寄せる（`ml-auto`）。入らなければ、縮めずに次の行の右へ（FlowRow は、幅を分ける部品が入るかを
                        // 一番狭い幅で決めるので、中の幅をボタンの字を折り返さない幅にする）。
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                            Row(Modifier.width(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(Space.s1_5), verticalAlignment = Alignment.CenterVertically) {
                                if (ui.shows != null && draft == null) ViewToggle(ui.source, actions.onSource)
                                PanelButton(
                                    "折り返す",
                                    onClick = { actions.onWrap(!ui.wrap) },
                                    icon = Lucide.TextWrap,
                                    look = if (ui.wrap) PanelButtonLook.Pressed else PanelButtonLook.Plain,
                                    modifier = Modifier.semantics { stateDescription = if (ui.wrap) "オン" else "オフ" },
                                )
                            }
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
                if (!online) MutedText("${ui.place.machineName} はオフラインです。")
                ui.error?.let { ErrorText(breakAnywhere(it)) }
                if (file == null && draft == null && ui.loading) MutedText("読み込み中…")
                if (draft != null && (conflict || ui.stale)) {
                    ConflictNotice(refused = conflict, saving = saving, onOverwrite = { save(overwrite = true) }, onReload = { if (dirty) asking = Asking.Reload else discardAndReload() })
                }
                if (draft != null) error?.let { ErrorText(breakAnywhere(it)) }
                val at = savedAt
                if (draft != null && at != null && !dirty && error == null) {
                    Text("保存しました（${clockTime(at, zone)}）", style = GashoTheme.type.xs, color = GashoTheme.tailwind.emerald400)
                }
                if (draft != null) {
                    Editor(draft.value, ui.wrap, onChange = { value -> latest?.let { if (it.value != value) actions.onDraft(it.copy(value = value)) } })
                } else if (file != null) {
                    FileView(file, ui.name, ui.wrap, ui.source, ui.shows)
                }
            }
        }
    }

    asking?.let { a ->
        ConfirmDialog(
            a.message,
            onConfirm = {
                asking = null
                if (a == Asking.Close) close() else discardAndReload()
            },
            onDismiss = { asking = null },
        )
    }
}

/** 保存を断られたか、読み直したファイルが書き始めた版と違う（`ConflictNotice`）。 */
@Composable
private fun ConflictNotice(refused: Boolean, saving: Boolean, onOverwrite: () -> Unit, onReload: () -> Unit) {
    val shape = RoundedCornerShape(Radius.xl)
    Column(
        Modifier
            .fillMaxWidth()
            .background(GashoTheme.tailwind.amber500.copy(alpha = 0.1f), shape)
            .cssBorder(GashoTheme.tailwind.amber500.copy(alpha = 0.4f), shape)
            .padding(horizontal = Space.s3, vertical = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Assertive },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val head = if (refused) {
            "保存しませんでした。このファイルは、編集を始めたあとで変更されています（Claude が書き換えたのかもしれません）。"
        } else {
            "このファイルは、編集を始めたあとで変更されています（Claude が書き換えたのかもしれません）。"
        }
        Text("${head}上書きして保存すると、その変更は消えます。", style = GashoTheme.type.sm, color = GashoTheme.tailwind.amber200)
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalArrangement = Arrangement.spacedBy(Space.s2)) {
            PanelButton("上書きして保存", onClick = onOverwrite, enabled = !saving)
            PanelButton("編集を捨てて読み込み直す", onClick = onReload, enabled = !saving)
        }
    }
}

/** Markdown と SVG を、表示したものか文字で出す（`ViewToggle`: `rounded-lg border` の中の 2 つのボタン）。 */
@Composable
private fun ViewToggle(source: Boolean, onChange: (Boolean) -> Unit) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Row(Modifier.cssBorder(colors.border, shape).clip(shape)) {
        @Composable
        fun item(label: String, icon: ImageVector, on: Boolean, divider: Boolean, choose: () -> Unit) {
            val line = colors.border
            Row(
                Modifier
                    .then(if (on) Modifier.background(colors.surfaceRaised) else Modifier)
                    // 2 つ目の左の線（`border-l border-border`）。
                    .drawBehind { if (divider) drawLine(line, Offset(0.5.dp.toPx(), 0f), Offset(0.5.dp.toPx(), size.height), 1.dp.toPx()) }
                    .tappable(onClick = choose)
                    .semantics { stateDescription = if (on) "選択中" else "" }
                    .padding(horizontal = Space.s2, vertical = Space.s1),
                horizontalArrangement = Arrangement.spacedBy(Space.s1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tint = if (on) colors.foreground else colors.mutedForeground
                Icon(icon, contentDescription = null, size = 14.dp, tint = tint)
                Text(label, style = GashoTheme.type.xs, color = tint)
            }
        }
        item("表示", Lucide.Eye, on = !source, divider = false) { onChange(false) }
        item("テキスト", Lucide.Code, on = source, divider = true) { onChange(true) }
    }
}
