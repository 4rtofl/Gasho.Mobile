// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusEnterExitScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.semibold

/**
 * ダイアログ（Web の `components/dialog-styles.ts` の `DIALOG_OVERLAY`・`DIALOG_PANEL`）。画面を暗くしてぼかし
 * （`bg-black/50 backdrop-blur-[2px]`）、真ん中に `rounded-2xl border bg-surface p-5` の枠を出し、[title] を
 * `text-base font-semibold tracking-tight` で書く。枠の幅は 448dp か、画面の幅から 32dp を引いた幅の狭い方。
 * 画面より高くなるとき（キーボードが出たときなど）は、枠の中をスクロールする。キーボードの分は上げる。
 *
 * [canDismiss] のあいだ、戻る操作と（[dismissOnOutside] なら）枠の外を押すことで [onDismissRequest] を呼ぶ。
 * 答えを待っているあいだは false にする（Web は、待っているあいだダイアログを閉じない）。確かめるダイアログ
 * （Web の AlertDialog）は、外を押しても閉じない。
 *
 * [maxWidth] で枠の幅の上限を変えられる。[header] を渡すと、[title] の行の代わりにそれを描く（[title] は読み上げで枠の名前に使う）。
 *
 * 開くと、フォーカスを枠に移す（Radix の Dialog が中へフォーカスを移すのと同じく、後ろの画面の入力欄に字が入らず、キーボードも
 * 閉じる）。Tab で最後の欄から先へ進むと最初の欄へ、Shift+Tab で最初の欄から戻ると最後の欄へ移す（Radix の `FocusScope` の
 * `loop`）。矢印でも枠の外へは出さない。
 * 中の欄にフォーカスを移すときは、[content] の中で求める（[content] は [LayerHost] があとで組み立てるので、外で求めると欄がまだ無い）。
 */
@Composable
fun Dialog(
    title: String,
    onDismissRequest: () -> Unit,
    canDismiss: Boolean = true,
    dismissOnOutside: Boolean = true,
    maxWidth: Dp = 448.dp,
    header: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val appear = remember { Animatable(0f) }
    val panelFocus = remember { FocusRequester() }
    val contentFocus = remember { FocusRequester() }
    Layer(blurBelow = { appear.value }) {
        CloseOnBack(enabled = canDismiss, onClose = onDismissRequest)
        LaunchedEffect(Unit) { panelFocus.requestFocus() }
        LaunchedEffect(Unit) { appear.animateTo(1f, tween(150)) }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = appear.value }
                .background(Color.Black.copy(alpha = 0.5f))
                .pointerInput(canDismiss, dismissOnOutside) {
                    detectTapGestures { if (canDismiss && dismissOnOutside) onDismissRequest() }
                }
                .windowInsetsPadding(WindowInsets.safeDrawing.union(WindowInsets.ime))
                .padding(Space.s4),
            contentAlignment = Alignment.Center,
        ) {
            val shape = RoundedCornerShape(Radius.xxl)
            Column(
                Modifier
                    .graphicsLayer {
                        // `zoom-in-95`
                        val scale = 0.95f + 0.05f * appear.value
                        scaleX = scale
                        scaleY = scale
                    }
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .shadow(24.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                    .background(GashoTheme.colors.surface, shape)
                    .cssBorder(GashoTheme.colors.border, shape)
                    // 枠の中を押しても閉じない。
                    .pointerInput(Unit) { detectTapGestures { } }
                    .focusRequester(panelFocus)
                    .focusProperties { onExit = { keepInside(contentFocus) } }
                    .focusable()
                    .verticalScroll(rememberScrollState())
                    .padding(Space.s5)
                    .semantics { paneTitle = title },
            ) {
                // 中の欄をまとめる（枠の中で、最初と最後の欄を探す）。最初の欄から Shift+Tab で枠へ戻るときも、最後の欄へ移す。
                Column(Modifier.fillMaxWidth().focusRequester(contentFocus).focusProperties { onExit = { keepInside(contentFocus) } }.focusGroup()) {
                    if (header != null) {
                        header()
                    } else {
                        Text(
                            title,
                            style = GashoTheme.type.base.semibold.copy(letterSpacing = (-0.025).em),
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    content()
                }
            }
        }
    }
}

/**
 * ダイアログの外へフォーカスを出さない。Tab（Next）は [content] の最初の欄（いちばん左上）へ、Shift+Tab（Previous）は最後の欄
 * （いちばん右下）へ移し、欄が無ければ動かさない。ダイアログの欄は上から並ぶので、Tab の順の最初と最後になる（`requestFocus` は
 * 上下左右の向きでしか中へ入れない）。矢印でも動かさない。ほかの所からフォーカスを求めたときと、外したときは止めない。
 */
private fun FocusEnterExitScope.keepInside(content: FocusRequester) {
    when (requestedFocusDirection) {
        FocusDirection.Next -> if (!content.requestFocus(FocusDirection.Down)) cancelFocusChange()
        FocusDirection.Previous -> if (!content.requestFocus(FocusDirection.Up)) cancelFocusChange()
        in ARROWS -> cancelFocusChange()
    }
}

private val ARROWS = setOf(FocusDirection.Up, FocusDirection.Down, FocusDirection.Left, FocusDirection.Right)

/**
 * ダイアログの下のボタンの並び（`mt-5 flex justify-end gap-2`）。[leading] は左に寄せて置く（Web の `mr-auto`。
 * 「名前を消す」など）。
 */
@Composable
fun DialogButtons(leading: (@Composable RowScope.() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = Space.s5),
        horizontalArrangement = Arrangement.spacedBy(Space.s2, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Box(Modifier.weight(1f))
        }
        content()
    }
}

/**
 * 題と説明と、右上の閉じるボタン（`flex items-start justify-between gap-3`。題は `text-base font-semibold tracking-tight`、
 * 説明は `text-xs text-muted-foreground`、あいだは `space-y-1`）。Web で `Dialog.Description` と閉じるボタンを持つダイアログの頭。
 */
@Composable
fun DialogHeader(title: String, description: AnnotatedString, onClose: () -> Unit, closeEnabled: Boolean = true) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s1)) {
            Text(title, Modifier.semantics { heading() }, style = GashoTheme.type.base.semibold.copy(letterSpacing = (-0.025).em))
            Text(description, style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground)
        }
        DialogCloseButton(enabled = closeEnabled, onClick = onClose)
    }
}

/** 右上の閉じるボタン（`text-muted-foreground disabled:opacity-40`、絵は `size-4`）。 */
@Composable
fun DialogCloseButton(enabled: Boolean, onClick: () -> Unit) {
    Icon(
        Lucide.X,
        contentDescription = "閉じる",
        modifier = Modifier.alpha(if (enabled) 1f else 0.4f).tappable(enabled = enabled, onClick = onClick),
        size = 16.dp,
        tint = GashoTheme.colors.mutedForeground,
    )
}

/**
 * はい・いいえを聞くダイアログ（Web の `window.confirm`。ブラウザーは [message] と「キャンセル」「OK」を出す）。[detail] は問いの
 * 下に出す説明、[confirm] は OK の代わりの言葉。外を押しても閉じない。
 */
@Composable
fun ConfirmDialog(message: String, onConfirm: () -> Unit, onDismiss: () -> Unit, detail: String? = null, confirm: String = "OK") {
    Dialog(
        title = message,
        onDismissRequest = onDismiss,
        dismissOnOutside = false,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
                Text(message, style = GashoTheme.type.sm)
                if (detail != null) Text(detail, style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground)
            }
        },
    ) {
        DialogButtons {
            Button("キャンセル", onClick = onDismiss, kind = ButtonKind.Secondary)
            Button(confirm, onClick = onConfirm)
        }
    }
}

/**
 * 文字を 1 つ聞くダイアログ（Web の `window.prompt`。ブラウザーは [message] と、[initial] を選んだ入力欄と、「キャンセル」「OK」を
 * 出す）。OK かキーボードの「完了」で、入力欄の文字をそのまま [onConfirm] に渡す。外を押しても閉じない。
 */
@Composable
fun PromptDialog(message: String, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTextFieldState(initial, TextRange(0, initial.length))
    val focus = remember { FocusRequester() }
    Dialog(title = message, onDismissRequest = onDismiss, dismissOnOutside = false, header = { Text(message, style = GashoTheme.type.sm) }) {
        LaunchedEffect(Unit) { focus.requestFocus() }
        TextField(
            state,
            label = message,
            modifier = Modifier.padding(top = Space.s3).focusRequester(focus),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            onKeyboardAction = { onConfirm(state.text.toString()) },
        )
        DialogButtons {
            Button("キャンセル", onClick = onDismiss, kind = ButtonKind.Secondary)
            Button("OK", onClick = { onConfirm(state.text.toString()) })
        }
    }
}
