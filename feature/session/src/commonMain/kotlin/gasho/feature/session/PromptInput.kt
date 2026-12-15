// SPDX-FileCopyrightText: 2026 4rtofl
// SPDX-FileCopyrightText: 2026 Suraj Maurya
//
// SPDX-License-Identifier: MIT
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.PromptGlowColors
import gasho.core.designsystem.atLeastSm
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Layer
import gasho.core.designsystem.component.Popover
import gasho.core.designsystem.component.PopoverAlign
import gasho.core.designsystem.component.PopoverLook
import gasho.core.designsystem.component.PopoverSide
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.icon.PromptIcons
import gasho.core.designsystem.markdown.EditorLookStyle
import gasho.core.designsystem.markdown.MarkdownEditorLooks
import gasho.core.designsystem.markdown.drawEditorBackgrounds
import gasho.core.designsystem.medium
import gasho.core.designsystem.ring
import gasho.core.designsystem.semibold
import gasho.core.designsystem.tabularNums
import gasho.core.protocol.SkillInfo
import gasho.core.state.composer.Attachment
import gasho.core.state.composer.MAX_FILES
import gasho.core.state.composer.PromptModel
import gasho.core.state.emptyShellInput
import gasho.core.state.isShellInput
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Web の `components/ui/prompt-input.tsx` の写し（EasyUI の PromptInput を Gasho に合わせたもの、Gasho.Web de26cba）。スマホの
// Web と同じく、Enter は改行で、送るのはボタン（キーボードを付けたときは ⌘ / Ctrl ＋ Enter）。

/** 入力欄の文字（`text-[16px] leading-6 sm:text-[15px]`。iOS の Safari が欄を拡大しないよう、スマホの Web は 16px）。 */
@Composable
private fun boxText() = GashoTheme.type.base.copy(fontSize = if (atLeastSm()) 15.sp else 16.sp, lineHeight = 24.sp)

/** 入力欄が伸びる高さの上限（`maxHeight = 224`）。超えたらスクロールする。 */
private val MAX_HEIGHT = 224.dp

/** 選んだ添付の種類（`kindOf`）。絵を変える。 */
private fun kindIcon(name: String, type: String): ImageVector {
    val n = name.lowercase()
    return when {
        type.startsWith("image/") -> PromptIcons.File
        type == "application/pdf" || n.endsWith(".pdf") -> PromptIcons.Pdf
        Regex("\\.(zip|tar|gz|rar|7z)$").containsMatchIn(n) -> PromptIcons.Archive
        Regex("\\.(csv|xlsx?|json|tsv)$").containsMatchIn(n) -> PromptIcons.Table
        Regex("\\.(tsx?|jsx?|py|rb|go|rs|java|c|cpp|cs|php|sh|html|css|md|txt|yml|yaml|sql)$").containsMatchIn(n) || type.startsWith("text/") -> PromptIcons.Code
        else -> PromptIcons.File
    }
}

/** ファイルの大きさ（`formatBytes`）。 */
internal fun formatBytes(n: Long): String = when {
    n < 1024 -> "$n B"
    n < 1024 * 1024 -> fixed(n / 1024.0, if (n < 10240) 1 else 0) + " KB"
    else -> fixed(n / 1024.0 / 1024.0, 1) + " MB"
}

/** JavaScript の `toFixed`（小数 [digits] 桁で四捨五入）。 */
private fun fixed(v: Double, digits: Int): String {
    if (digits == 0) return kotlin.math.round(v).toLong().toString()
    val scaled = kotlin.math.round(v * 10).toLong()
    return "${scaled / 10}.${scaled % 10}"
}

/**
 * 入力欄（`PromptInput`）。[field] は書いている文字、[attachments] は添付。送るのは [onSend]（送れたら true。送れなければ、
 * 入力欄の下に「送れませんでした。…」を 5 秒出す。書いたものは送る側が欄に戻す）。[streaming] のあいだ、欄が空なら送るボタンが
 * 止めるボタンになる（[onStop]）。[shell] なら、「!」で始まる文字をシェルのコマンドとして出す。[commands] は、「/」と名前の始めを
 * 書いているあいだ、欄の上に出す候補（[commandsNote] は候補が無いあいだに出す一言、[onCommandsOpen] は候補を開いたとき）。
 */
@Composable
internal fun PromptInput(
    field: TextFieldState,
    attachments: List<Attachment>,
    onRemoveAttachment: (Attachment) -> Unit,
    onPickFiles: ((photos: Boolean) -> Unit)?,
    onSend: suspend () -> Boolean,
    streaming: Boolean,
    onStop: () -> Unit,
    models: List<PromptModel>,
    model: String,
    onModelChange: (String) -> Unit,
    placeholder: String,
    maxLength: Int,
    /** 欄の下に、字数の行を出す（Web の `showCount`。幅の広い形）。出さないときは、上限の近くで欄の中に出す。 */
    showCount: Boolean,
    disabled: Boolean,
    shell: Boolean,
    commands: List<SkillInfo>?,
    commandsNote: String?,
    onCommandsOpen: (() -> Unit)?,
    history: List<String>,
    flash: FlashError,
    actions: @Composable RowScope.() -> Unit,
) {
    val tw = GashoTheme.tailwind
    val colors = GashoTheme.colors
    val reduce = GashoTheme.reduceMotion
    val scope = rememberCoroutineScope()
    val text = field.text.toString()
    // 送るのは前後の空白を除いた文字: " !ls" もシェルのコマンド。
    val shellMode = shell && isShellInput(text.trimStart())
    var focused by remember { mutableStateOf(false) }

    // 「/」の候補。Esc で閉じたら、「/」の後ろが変わるまで閉じたまま。
    val slash = if (commands != null && !disabled) slashQuery(text) else null
    var closedAt by remember { mutableStateOf<String?>(null) }
    if (slash == null && closedAt != null) closedAt = null
    val slashOpen = slash != null && slash != closedAt
    val matches = remember(commands, slash, slashOpen) { if (slashOpen && commands != null) matchSlash(commands, slash!!) else emptyList() }
    // ↑↓（か指）で選ぶまで、どの行も選ばない。文字が変われば選んだものを外す。
    var picked by remember { mutableIntStateOf(-1) }
    var pickedFor by remember { mutableStateOf(slash) }
    if (pickedFor != slash) {
        pickedFor = slash
        picked = -1
    }
    val slashActive = minOf(picked, matches.size - 1)
    val slashShown = slashOpen && focused && (matches.isNotEmpty() || commandsNote != null)
    val opened by rememberUpdatedState(onCommandsOpen)
    LaunchedEffect(slashOpen) { if (slashOpen) opened?.invoke() }
    val putCommand = { name: String -> field.setTextAndPlaceCursorAtEnd("/$name ") }

    val sendable = { t: String, files: Int, asShell: Boolean ->
        !disabled && (if (asShell) !emptyShellInput(t.trim()) else t.trim().isNotEmpty() || files > 0) && t.length <= maxLength
    }
    val canSend = sendable(text, attachments.size, shellMode)
    val submit = submit@{
        val t = field.text.toString()
        val asShell = shell && isShellInput(t.trimStart())
        if (!sendable(t, attachments.size, asShell)) return@submit
        if (asShell && attachments.isNotEmpty()) {
            flash.show("シェルのコマンドには、ファイルを添付できません。添付を外してください。")
            return@submit
        }
        flash.clear()
        scope.launch { if (!onSend()) flash.show("送れませんでした。入力は欄に戻しました。") }
        Unit
    }
    val stopShown = streaming && text.isBlank() && attachments.isEmpty()
    val sendReady = stopShown || canSend

    // ↑↓ で送った文字を呼び戻す（キーボードを付けたとき）。
    var historyAt by remember { mutableIntStateOf(-1) }
    var beforeHistory by remember { mutableStateOf("") }
    val keys = Modifier.onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val plain = !e.isShiftPressed && !e.isMetaPressed && !e.isCtrlPressed
        if (slashShown && slash != null) {
            val n = matches.size
            if (e.key == Key.Escape) {
                closedAt = slash
                if (n > 0) return@onPreviewKeyEvent true
            }
            if (n > 0 && plain && (e.key == Key.DirectionDown || e.key == Key.DirectionUp)) {
                val down = e.key == Key.DirectionDown
                picked = if (slashActive < 0) (if (down) 0 else n - 1) else (slashActive + (if (down) 1 else -1) + n) % n
                return@onPreviewKeyEvent true
            }
            val hit = when (e.key) {
                Key.Tab -> matches.getOrNull(maxOf(slashActive, 0))
                Key.Enter -> matches.getOrNull(slashActive)
                else -> null
            }
            if (hit != null && plain) {
                putCommand(hit.command.name)
                return@onPreviewKeyEvent true
            }
        }
        if (e.key == Key.Escape && streaming) {
            onStop()
            return@onPreviewKeyEvent true
        }
        if (e.key == Key.Enter && (e.isMetaPressed || e.isCtrlPressed)) {
            submit()
            return@onPreviewKeyEvent true
        }
        val sel = field.selection
        val typed = field.text.toString()
        if (e.key == Key.DirectionUp && history.isNotEmpty() && sel.collapsed && sel.start == 0 && !e.isShiftPressed) {
            if (historyAt == -1) beforeHistory = typed
            val next = minOf(historyAt + 1, history.size - 1)
            if (next != historyAt || typed != history[next]) {
                historyAt = next
                field.edit {
                    replace(0, length, history[next])
                    selection = TextRange(0)
                }
                return@onPreviewKeyEvent true
            }
        } else if (e.key == Key.DirectionDown && historyAt >= 0 && sel.start == typed.length && !e.isShiftPressed) {
            historyAt -= 1
            field.setTextAndPlaceCursorAtEnd(if (historyAt < 0) beforeHistory else history[historyAt])
            return@onPreviewKeyEvent true
        }
        false
    }

    var box by remember { mutableStateOf(Rect.Zero) }
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().onGloballyPositioned { box = it.boundsInRoot() }) {
            Glow(streaming && !reduce)
            if (slashShown) {
                SlashMenu(
                    anchor = box,
                    matches = matches,
                    active = slashActive,
                    typed = slash?.length ?: 0,
                    note = commandsNote,
                    onPick = putCommand,
                )
            }
            val shape = RoundedCornerShape(24.dp)
            // Web の箱は `ring-1`（フォーカスとシェルで色が変わる）を付けているが、style の boxShadow が上書きして、線は
            // 出ていない。見えているとおり、線を描かない。
            Column(
                Modifier
                    .fillMaxWidth()
                    .alpha(if (disabled) 0.6f else 1f)
                    .clip(shape)
                    .background(colors.surface)
                    .padding(8.dp),
            ) {
                if (attachments.isNotEmpty()) Chips(attachments, onRemoveAttachment)
                Editor(field, placeholder, disabled, shellMode, keys, onFocus = { focused = it; if (!it) historyAt = -1 })
                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Tools(Modifier.weight(1f)) {
                        if (shellMode) ShellChip()
                        if (onPickFiles != null) AttachButton(!disabled && !shellMode && attachments.size < MAX_FILES, onPickFiles)
                        if (models.isNotEmpty()) ModelPicker(models, model, onModelChange, !disabled)
                        actions()
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!showCount && text.length > maxLength * 0.85) {
                            Text(
                                "${text.length}/$maxLength",
                                style = GashoTheme.type.xs.copy(fontSize = 11.5.sp).tabularNums,
                                color = if (text.length > maxLength) tw.rose500 else tw.neutral500,
                            )
                        }
                        SendButton(streaming, stopShown, sendReady, shellMode, onStop, submit)
                    }
                }
            }
        }
        // スマホの Web は、字数とキーの案内の行を出さない: 送れなかったときだけ出す。幅の広い形では、左に送れなかったときの一言、右に字数を
        // 出す。キーの案内は、指で触る端末では出さない（Web の `[@media(pointer:coarse)]:hidden`）。
        val message = flash.message
        if (showCount || message != null) {
            val lineStyle = GashoTheme.type.xs.copy(fontSize = 12.sp)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 24.dp).padding(start = 12.dp, end = 12.dp, top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(message.orEmpty(), Modifier.weight(1f), style = lineStyle, color = tw.rose500, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (showCount) {
                    Text("${text.length}/$maxLength", style = lineStyle.tabularNums, color = if (text.length > maxLength) tw.rose500 else tw.neutral500)
                }
            }
        }
    }
}

/** 入力欄の下に 5 秒出す一言（`flashError`）。 */
class FlashError {
    var message by mutableStateOf<String?>(null)
        private set
    private var serial by mutableIntStateOf(0)

    fun show(text: String) {
        message = text
        serial++
    }

    fun clear() {
        message = null
    }

    @Composable
    fun Expire() {
        LaunchedEffect(serial) {
            if (message == null) return@LaunchedEffect
            delay(5_000)
            message = null
        }
    }
}

/** 書く欄（Web は CodeMirror）。書いた文字の高さに合わせて伸び、[MAX_HEIGHT] を超えたらスクロールする。 */
@Composable
private fun Editor(field: TextFieldState, placeholder: String, disabled: Boolean, shellMode: Boolean, keys: Modifier, onFocus: (Boolean) -> Unit) {
    val tw = GashoTheme.tailwind
    val colors = GashoTheme.colors
    val style = boxText().let { if (shellMode) it.copy(fontFamily = GashoTheme.type.mono) else it }
    val looks = EditorLookStyle(
        mark = tw.neutral500,
        muted = colors.mutedForeground,
        code = colors.surfaceRaised,
        border = colors.border,
        mono = GashoTheme.type.mono,
        fontSize = style.fontSize,
    )
    val currentLooks by rememberUpdatedState(looks)
    val currentShell by rememberUpdatedState(shellMode)
    val transform = remember { MarkdownEditorLooks({ currentLooks }, { !currentShell }) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val scroll = rememberScrollState()
    val reduce = GashoTheme.reduceMotion
    BasicTextField(
        state = field,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (reduce) Modifier else Modifier.animateContentSize())
            .then(keys)
            .onFocusChanged { onFocus(it.isFocused) }
            .semantics { contentDescription = if (shellMode) "シェルのコマンド" else "メッセージ" },
        enabled = !disabled,
        readOnly = disabled,
        textStyle = style.copy(color = tw.neutral100),
        lineLimits = TextFieldLineLimits.MultiLine(),
        outputTransformation = transform,
        onTextLayout = { result -> layout = result() },
        cursorBrush = SolidColor(tw.neutral100),
        scrollState = scroll,
        decorator = { inner ->
            Box(Modifier.fillMaxWidth().heightIn(max = MAX_HEIGHT).padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (field.text.isEmpty()) Text(placeholder, style = style, color = tw.neutral500, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box(
                    Modifier.drawBehind {
                        val l = layout ?: return@drawBehind
                        if (!shellMode) drawEditorBackgrounds(l, l.layoutInput.text.text, looks, Offset(0f, -scroll.value.toFloat()))
                    },
                ) { inner() }
            }
        },
    )
}

/** 道具の行（`overflow-x-auto`）。入りきらなければ横にスクロールし、右の端を薄くする（`TOOLS_FADE`）。 */
@Composable
private fun Tools(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    val scroll = rememberScrollState()
    val more = scroll.canScrollForward
    val black = GashoTheme.tailwind.black
    Row(
        modifier
            .then(
                if (more) {
                    Modifier
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            val fade = 24.dp.toPx()
                            drawRect(
                                Brush.horizontalGradient(0f to black, (size.width - fade) / size.width to black, 1f to black.copy(alpha = 0f)),
                                blendMode = BlendMode.DstIn,
                            )
                        }
                } else {
                    Modifier
                },
            )
            .horizontalScroll(scroll),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** 「! シェル」の札（`h-8 rounded-lg bg-amber-500/15 px-2.5 text-[12.5px] font-medium text-amber-300`）。 */
@Composable
private fun ShellChip() {
    val tw = GashoTheme.tailwind
    Row(
        Modifier.height(32.dp).clip(RoundedCornerShape(10.dp)).background(tw.amber500.copy(alpha = 0.15f)).padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val style = GashoTheme.type.xs.copy(fontSize = 12.5.sp).medium
        Text("!", style = style.semibold.copy(fontFamily = GashoTheme.type.mono), color = tw.amber300)
        Text("シェル", style = style, color = tw.amber300)
    }
}

/** 添付のボタン（`h-10 w-10 rounded-xl`）。押すと、写真とビデオか、ファイルかを選ぶ。 */
@Composable
private fun AttachButton(enabled: Boolean, onPick: (photos: Boolean) -> Unit) {
    val tw = GashoTheme.tailwind
    var open by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    Box(
        Modifier
            // `h-10 w-10 sm:h-9 sm:w-9`
            .size(if (atLeastSm()) 36.dp else 40.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(14.dp))
            .then(if (open) Modifier.background(tw.white.copy(alpha = 0.07f)) else Modifier)
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .tappable(enabled = enabled, onClick = { open = !open }, widenTouch = false)
            .semantics { contentDescription = "ファイルを添付" },
        contentAlignment = Alignment.Center,
    ) { Icon(PromptIcons.Clip, contentDescription = null, size = 18.dp, tint = if (open) tw.neutral100 else tw.neutral500) }
    if (open) {
        Popover(
            anchor = bounds,
            onDismiss = { open = false },
            side = PopoverSide.Top,
            align = PopoverAlign.Start,
            width = 224.dp,
            contentPadding = PaddingValues(6.dp),
            label = "添付",
            look = PopoverLook.Panel,
            gap = 8.dp,
        ) {
            for ((photos, label) in listOf(true to "写真とビデオ", false to "ファイル")) {
                MenuRow(role = androidx.compose.ui.semantics.Role.Button, checked = false, onClick = {
                    open = false
                    onPick(photos)
                }) {
                    Icon(if (photos) Lucide.Image else PromptIcons.File, contentDescription = null, size = 16.dp, tint = tw.neutral400)
                    Text(label, Modifier.weight(1f), style = GashoTheme.type.sm.medium, color = tw.neutral100)
                }
            }
        }
    }
}

/** モデルを選ぶボタンと一覧（`ModelPicker`）。一覧はボタンの上に出す（下の方が広ければ下）。 */
@Composable
private fun ModelPicker(models: List<PromptModel>, value: String, onChange: (String) -> Unit, enabled: Boolean) {
    val tw = GashoTheme.tailwind
    val selected = models.indexOfFirst { it.id == value }.coerceAtLeast(0)
    val current = models.getOrNull(selected)
    var open by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    var active by remember { mutableIntStateOf(selected) }
    val turn by animateFloatAsState(if (open) 180f else 0f, tween(200))
    Row(
        Modifier
            // `h-10 sm:h-9`
            .height(if (atLeastSm()) 36.dp else 40.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(14.dp))
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .tappable(
                enabled = enabled,
                onClick = {
                    active = selected
                    open = !open
                },
                widenTouch = false,
            )
            .semantics { contentDescription = "モデル：${current?.name}（選び直す）" }
            .padding(start = 12.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // `max-w-[7rem] sm:max-w-[9.5rem]`
        Text(current?.name.orEmpty(), Modifier.widthIn(max = if (atLeastSm()) 152.dp else 112.dp), style = toolText(), color = tw.neutral500, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(PromptIcons.Chevron, contentDescription = null, modifier = Modifier.rotate(turn), size = 14.dp, tint = tw.neutral500)
    }
    if (open) {
        Popover(
            anchor = bounds,
            onDismiss = { open = false },
            side = PopoverSide.Top,
            align = PopoverAlign.Start,
            width = 320.dp,
            contentPadding = PaddingValues(6.dp),
            label = "モデル",
            look = PopoverLook.Panel,
            // EasyUI の PromptInput は、自分で画面の端から 8px 空けて置く（Radix の 12px ではない）。
            gap = 8.dp,
            edge = 8.dp,
            // Web は document の pointerdown で閉じる。
            closeOnPressStart = true,
        ) {
            models.forEachIndexed { i, m ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .then(if (i == active) Modifier.background(tw.white.copy(alpha = 0.07f)) else Modifier)
                        .tappable(
                            role = androidx.compose.ui.semantics.Role.RadioButton,
                            onClick = {
                                onChange(m.id)
                                open = false
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(m.name, Modifier.weight(1f, fill = false), style = GashoTheme.type.sm.copy(fontSize = 13.5.sp).medium, color = tw.neutral100, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            m.badge?.let { NowBadge(false, it) }
                        }
                        m.description?.let {
                            Text(it, Modifier.padding(top = 2.dp), style = GashoTheme.type.xs.copy(lineHeight = 16.5.sp), color = tw.neutral500)
                        }
                    }
                    if (i == selected) Icon(PromptIcons.Check, contentDescription = null, size = 16.dp, tint = tw.neutral100)
                }
            }
        }
    }
}

/**
 * 「/」の名前を書いているあいだ、欄の上に出すスキルの候補（`SlashMenu`）。EasyUI の Combobox のパネルで、選んだ行に印が付き、
 * 書いた文字に下線を引く。押しても入力欄のフォーカスは動かない（スマホのキーボードが残る）。
 */
@Composable
private fun SlashMenu(anchor: Rect, matches: List<SlashMatch>, active: Int, typed: Int, note: String?, onPick: (String) -> Unit) {
    // 入力欄の上の、画面の一番上の層に出す（欄の外の行を押せるように）。
    Layer {
        androidx.compose.ui.layout.Layout(
            content = { SlashPanel(anchor, matches, active, typed, note, onPick) },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val gap = 8.dp.roundToPx()
            val width = anchor.width.toInt().coerceAtLeast(0)
            val placeable = measurables.single().measure(androidx.compose.ui.unit.Constraints(minWidth = width, maxWidth = width, maxHeight = (anchor.top.toInt() - gap).coerceAtLeast(0)))
            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(anchor.left.toInt(), anchor.top.toInt() - gap - placeable.height) }
        }
    }
}

@Composable
private fun SlashPanel(anchor: Rect, matches: List<SlashMatch>, active: Int, typed: Int, note: String?, onPick: (String) -> Unit) {
    val tw = GashoTheme.tailwind
    val density = androidx.compose.ui.platform.LocalDensity.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .ring(tw.white.copy(alpha = 0.1f), 18.dp)
            .clip(shape)
            .background(GashoTheme.colors.popover)
            .heightIn(max = 256.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        if (matches.isEmpty()) {
            Text(note.orEmpty(), Modifier.padding(horizontal = 16.dp, vertical = 12.dp), style = GashoTheme.type.xs.copy(fontSize = 12.5.sp), color = tw.neutral500)
        } else {
            Column(Modifier.padding(6.dp).semantics { contentDescription = "スキル" }) {
                matches.forEachIndexed { i, (command, at) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            // `min-h-[44px] sm:min-h-[38px]`
                            .heightIn(min = if (atLeastSm()) 38.dp else 44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .then(if (i == active) Modifier.background(tw.white.copy(alpha = 0.07f)) else Modifier)
                            .tappable(onClick = { onPick(command.name) })
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val name = command.name
                        Text(
                            buildAnnotatedString {
                                append("/")
                                append(name.substring(0, at))
                                withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(name.substring(at, minOf(name.length, at + typed))) }
                                append(name.substring(minOf(name.length, at + typed)))
                            },
                            Modifier.widthIn(max = with(density) { (anchor.width * 0.6f).toDp() }),
                            style = GashoTheme.type.sm.copy(fontSize = 13.sp, fontFamily = GashoTheme.type.mono).medium,
                            color = tw.neutral100,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        command.description?.let {
                            Text(it, Modifier.weight(1f), style = GashoTheme.type.xs.copy(fontSize = 12.5.sp), color = tw.neutral500, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

/** 添付の札（`h-12 rounded-xl bg-white/[0.05] ring-1 ring-white/[0.06]`）。画像は縮めて出す。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(attachments: List<Attachment>, onRemove: (Attachment) -> Unit) {
    val tw = GashoTheme.tailwind
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 4.dp).semantics { contentDescription = "添付ファイル" },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (a in attachments) {
            androidx.compose.runtime.key(a.id) {
                val shape = RoundedCornerShape(14.dp)
                Row(
                    Modifier
                        .height(48.dp)
                        .ring(tw.white.copy(alpha = 0.06f), 14.dp)
                        .clip(shape)
                        .background(tw.white.copy(alpha = 0.05f))
                        .padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(tw.white.copy(alpha = 0.07f)), contentAlignment = Alignment.Center) {
                        if (a.type.startsWith("image/")) {
                            AsyncImage(model = a.bytes, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Icon(kindIcon(a.name, a.type), contentDescription = null, size = 18.dp, tint = tw.neutral500)
                        }
                    }
                    Column(Modifier.padding(end = 4.dp)) {
                        // `max-w-[10.5rem] sm:max-w-[13rem]`
                        Text(a.name, Modifier.widthIn(max = if (atLeastSm()) 208.dp else 168.dp), style = GashoTheme.type.xs.copy(fontSize = 12.5.sp, lineHeight = 15.sp).medium, color = tw.neutral200, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(formatBytes(a.size), style = GashoTheme.type.xs.copy(fontSize = 11.5.sp, lineHeight = 14.sp), color = tw.neutral500)
                    }
                    Box(
                        Modifier
                            // `h-9 w-9 sm:h-8 sm:w-8`
                            .size(if (atLeastSm()) 32.dp else 36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .tappable(onClick = { onRemove(a) }, widenTouch = false)
                            .semantics { contentDescription = "${a.name} を外す" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(PromptIcons.X, contentDescription = null, size = 14.dp, tint = tw.neutral500) }
                }
            }
        }
    }
}

/**
 * 送るボタンと止めるボタン（`h-10 w-10`）。止めるときは角が少し四角くなり、中の絵が矢印から四角に変わる。Claude が返事をしている
 * あいだは、ボタンの周りを輪が回る。
 */
@Composable
private fun SendButton(streaming: Boolean, stopShown: Boolean, ready: Boolean, shellMode: Boolean, onStop: () -> Unit, onSend: () -> Unit) {
    val tw = GashoTheme.tailwind
    val reduce = GashoTheme.reduceMotion
    val radius by animateDpAsState(if (stopShown) 14.dp else 20.dp)
    val ringAlpha by animateFloatAsState(if (streaming) 1f else 0f, tween(200))
    val turn = if (streaming && !reduce) {
        rememberInfiniteTransition(label = "ring").animateFloat(0f, 360f, infiniteRepeatable(tween(1_100, easing = LinearEasing)), label = "ring").value
    } else {
        0f
    }
    val label = if (stopShown) "停止" else if (shellMode) "実行" else "送信"
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        if (ringAlpha > 0f) {
            val ink = tw.neutral400
            Canvas(
                Modifier
                    .requiredSize(46.dp)
                    .graphicsLayer {
                        alpha = ringAlpha
                        val s = 0.85f + 0.15f * ringAlpha
                        scaleX = s
                        scaleY = s
                        rotationZ = turn
                        transformOrigin = TransformOrigin.Center
                    },
            ) {
                // viewBox 46、r 21、太さ 2、`strokeDasharray="34 98"`。
                val unit = size.width / 46f
                val r = 21f * unit
                val sweep = 34f / (2f * kotlin.math.PI.toFloat() * 21f) * 360f
                drawArc(
                    ink,
                    startAngle = 0f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(size.width / 2 - r, size.height / 2 - r),
                    size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                    style = Stroke(2f * unit, cap = StrokeCap.Round),
                )
            }
        }
        val shape = RoundedCornerShape(radius)
        Box(
            Modifier
                .size(40.dp)
                .clip(shape)
                .background(if (ready) tw.white else tw.white.copy(alpha = 0.08f))
                .tappable(enabled = ready, onClick = { if (stopShown) onStop() else onSend() }, widenTouch = false)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            val ink = if (ready) tw.neutral900 else tw.neutral500
            if (stopShown) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(ink))
            } else {
                Icon(PromptIcons.Up, contentDescription = null, size = 18.dp, tint = ink)
            }
        }
    }
}

/** Claude が返事をしているあいだ、入力欄の後ろで光る（`-inset-1 rounded-[28px] blur-xl`、不透明度 0.35〜0.7 を 2.4 秒で）。 */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.Glow(on: Boolean) {
    if (!on) return
    val pulse = rememberInfiniteTransition(label = "glow").animateFloat(
        0.35f,
        0.7f,
        infiniteRepeatable(tween(1_200), RepeatMode.Reverse),
        label = "glow",
    )
    Box(
        Modifier
            .matchParentSize()
            .layout { measurable, constraints ->
                // 四方に 4dp はみ出す（`-inset-1`）。
                val grow = 8.dp.roundToPx()
                val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(constraints.maxWidth + grow, constraints.maxHeight + grow))
                layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-grow / 2, -grow / 2) }
            }
            .graphicsLayer { alpha = pulse.value }
            .blur(24.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
            .drawBehind {
                drawRoundRect(
                    Brush.sweepGradient(PromptGlowColors, center),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(28.dp.toPx()),
                )
            },
    )
}
