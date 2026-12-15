// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space

/**
 * 1 行の入力欄（Web の `rounded-lg border border-border bg-background px-3 py-2 outline-none focus:border-border-hover`）。
 * 空のあいだは [placeholder] を、文字の色の半分の濃さで出す（Tailwind の `::placeholder` の既定）。
 * [label] は読み上げの名前（Web で入力欄を包む `<label>` の文）。打った文字は [inputTransformation] で変えられる。
 * [placeholderColor] で薄い字の色を変えられる。押せないとき（[enabled] が false）は、欄を 60% の濃さにする（`disabled:opacity-60`）。
 */
@Composable
fun TextField(
    state: TextFieldState,
    label: String?,
    modifier: Modifier = Modifier,
    style: TextStyle = GashoTheme.type.sm,
    placeholder: String? = null,
    inputTransformation: InputTransformation? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    placeholderColor: Color = GashoTheme.colors.foreground.copy(alpha = 0.5f),
    enabled: Boolean = true,
) {
    val colors = GashoTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(Radius.lg)
    BasicTextField(
        state = state,
        modifier = (if (label != null) modifier.semantics { contentDescription = label } else modifier).alpha(if (enabled) 1f else 0.6f),
        enabled = enabled,
        inputTransformation = inputTransformation,
        textStyle = style.copy(color = colors.foreground),
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = interaction,
        cursorBrush = SolidColor(colors.foreground),
        decorator = { field ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background, shape)
                    .cssBorder(if (focused) colors.borderHover else colors.border, shape)
                    .padding(horizontal = Space.s3, vertical = Space.s2),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (state.text.isEmpty() && placeholder != null) {
                    Text(placeholder, style = style, color = placeholderColor, maxLines = 1)
                }
                field()
            }
        },
    )
}

/**
 * 等幅の字の 1 行の入力欄（パスやリポジトリ。Web の `font-mono` と、自動の訂正と大文字にしない `spellCheck={false}`
 * `autoCapitalize="none"` `autoCorrect="off"`）。キーボードの「完了」で [onDone] を呼ぶ。
 */
@Composable
fun MonoTextField(
    state: TextFieldState,
    label: String,
    placeholder: String?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    TextField(
        state = state,
        label = label,
        modifier = modifier.fillMaxWidth(),
        style = GashoTheme.type.sm.copy(fontFamily = GashoTheme.type.mono),
        placeholder = placeholder,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        onKeyboardAction = { onDone() },
        enabled = enabled,
    )
}
