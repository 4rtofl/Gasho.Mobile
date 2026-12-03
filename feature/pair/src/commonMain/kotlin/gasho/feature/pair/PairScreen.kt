package gasho.feature.pair

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.allCaps
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import gasho.core.client.GashoServer
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.BulletItem
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.TextField
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.relaxed
import gasho.core.designsystem.semibold
import kotlinx.coroutines.launch

/**
 * 登録の画面（Web の `views/pair.tsx`）。Gasho サーバーの URL・登録コード・端末の名前を入れて送る。
 * [onPair] は登録できなければ画面に出す言葉を返す（`AppStore.pair`）。登録できたら、アプリの状態が変わってこの画面は消える。
 */
@Composable
fun PairScreen(
    uiState: PairUiState,
    onPair: suspend (server: GashoServer, code: String, name: String) -> String?,
    modifier: Modifier = Modifier,
) {
    val server = rememberTextFieldState(uiState.server)
    val code = rememberTextFieldState()
    val name = rememberTextFieldState(uiState.name)
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    PairContent(
        server = server,
        code = code,
        name = name,
        busy = busy,
        error = error,
        onSubmit = submit@{
            if (!canSubmit(server.text, code.text, name.text, busy)) return@submit
            val target = GashoServer.parse(server.text.toString())
            if (target == null) {
                error = PairText.BAD_SERVER
                return@submit
            }
            busy = true
            error = null
            scope.launch {
                try {
                    error = onPair(target, code.text.toString(), name.text.toString().trim())
                } finally {
                    busy = false
                }
            }
        },
        modifier = modifier,
    )
}

/** 入力欄と、送っている間か、出しているエラーを受け取って描く。画面のテストは、送っている間やエラーをここに渡して描く。 */
@Composable
internal fun PairContent(
    server: TextFieldState,
    code: TextFieldState,
    name: TextFieldState,
    busy: Boolean,
    error: String?,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = GashoTheme.colors
    val type = GashoTheme.type
    // `flex min-h-dvh items-center justify-center p-4`: 画面より高くなったら（キーボードが出たときなど）スクロールする。
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .heightIn(min = maxHeight)
                .padding(Space.s4),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val shape = RoundedCornerShape(Radius.xxl)
            // `w-full max-w-sm space-y-5 rounded-2xl border border-border bg-surface/60 p-6`
            Column(
                modifier = Modifier
                    .widthIn(max = 384.dp)
                    .fillMaxWidth()
                    .background(colors.surface.copy(alpha = 0.6f), shape)
                    .border(1.dp, colors.border, shape)
                    .padding(Space.s6),
                verticalArrangement = Arrangement.spacedBy(Space.s5),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.s1)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                        Icon(Lucide.KeyRound, contentDescription = null, size = 20.dp)
                        Text(PairText.TITLE, style = type.lg.semibold)
                    }
                    Text(PairText.DESCRIPTION, style = type.sm, color = colors.mutedForeground)
                }
                Field(PairText.SERVER) {
                    TextField(
                        state = server,
                        label = PairText.SERVER,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = PairText.SERVER_PLACEHOLDER,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Next,
                        ),
                    )
                }
                Field(PairText.CODE) {
                    // `font-mono text-lg tracking-widest`。Web と同じく、打った文字を大文字にする。
                    TextField(
                        state = code,
                        label = PairText.CODE,
                        modifier = Modifier.fillMaxWidth(),
                        style = type.lg.copy(fontFamily = type.mono, letterSpacing = 0.1.em),
                        placeholder = PairText.CODE_PLACEHOLDER,
                        inputTransformation = InputTransformation.allCaps(Locale.current),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Next,
                        ),
                    )
                }
                Field(PairText.NAME) {
                    TextField(
                        state = name,
                        label = PairText.NAME,
                        modifier = Modifier.fillMaxWidth(),
                        inputTransformation = NameLimit,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        onKeyboardAction = { onSubmit() },
                    )
                }
                if (error != null) {
                    Text(error, style = type.sm, color = GashoTheme.tailwind.red400)
                }
                Button(
                    text = if (busy) PairText.SUBMITTING else PairText.SUBMIT,
                    onClick = onSubmit,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = canSubmit(server.text, code.text, name.text, busy),
                )
                Help()
            }
        }
    }
}

/** 端末の名前を [PairText.NAME_MAX] 文字までにする。Web の `maxLength` と同じく、貼り付けた文字が長ければ超えた分を切る。 */
private val NameLimit = InputTransformation {
    if (length > PairText.NAME_MAX) replace(PairText.NAME_MAX, length, "")
}

/** `block space-y-1.5`: 小さい見出しと入力欄。 */
@Composable
private fun Field(label: String, input: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
        Text(label, style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground)
        input()
    }
}

/** 登録コードの出し方（`space-y-1 text-xs leading-relaxed text-muted-foreground`）。 */
@Composable
private fun Help() {
    val colors = GashoTheme.colors
    val style: TextStyle = GashoTheme.type.xs.relaxed
    val hubCommand = buildAnnotatedString {
        append(PairText.HELP_HUB_BEFORE)
        // `font-mono text-foreground/80`
        withStyle(SpanStyle(fontFamily = GashoTheme.type.mono, color = colors.foreground.copy(alpha = 0.8f))) {
            append(PairText.HELP_HUB_COMMAND)
        }
        append(PairText.HELP_HUB_AFTER)
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s1)) {
        Text(PairText.HELP, style = style, color = colors.mutedForeground)
        BulletItem(style = style, color = colors.mutedForeground) {
            Text(hubCommand, style = style, color = colors.mutedForeground)
        }
        BulletItem(style = style, color = colors.mutedForeground) {
            Text(PairText.HELP_DEVICES, style = style, color = colors.mutedForeground)
        }
    }
}
