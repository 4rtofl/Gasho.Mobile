// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.repos

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.webSpring
import gasho.core.state.worktree.jsTrim
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Web の `components/ui/combobox-list.tsx` の写し（Gasho.Web de26cba）。絞り込む欄の下に、選べるものの一覧を出す。光る行は、
// 選んでいる行へばねで動く（動きを減らす設定なら跳ぶ）。打った語と一致した所に下線を引く。

/** 一覧の 1 行。[aside] は右に添える短い文。 */
internal data class ComboboxOption(val value: String, val label: String, val description: String? = null, val aside: String? = null)

/** 光る行のばね（Web の `spring`: stiffness 520、damping 40、mass 0.6）。 */
private val GLIDE = webSpring<Float>(stiffness = 520f, damping = 40f, mass = 0.6f)

private fun filterOptions(options: List<ComboboxOption>, q: String): List<ComboboxOption> =
    if (q.isEmpty()) options else options.filter { o -> listOfNotNull(o.label, o.description).any { q in it.lowercase() } }

/**
 * 絞り込む欄と一覧（`overflow-hidden rounded-xl border border-border bg-background`）。行を押すと [onPick] を呼ぶ。キーボードの
 * 「完了」と Enter は、光っている行を選ぶ。つないだキーボードの ↑↓ は光る行を 1 つずつ動かし（端からは反対の端へ）、Home・End は
 * 最初と最後の行へ動かし、動かした行が一覧の外なら見える所までスクロールする。[busy] のあいだはどれも選べず、その値の行には
 * 回る輪を、ほかの行は半分の濃さで出す。[label] は読み上げの名前。
 */
@Composable
internal fun ComboboxList(
    options: List<ComboboxOption>,
    onPick: (String) -> Unit,
    busy: String?,
    searchPlaceholder: String,
    emptyText: String,
    label: String,
) {
    val colors = GashoTheme.colors
    val type = GashoTheme.type
    val query = rememberTextFieldState()
    val q = query.text.toString().jsTrim().lowercase()
    val items = remember(options, q) { filterOptions(options, q) }
    var activeAt by remember { mutableStateOf(0) }
    LaunchedEffect(query) { snapshotFlow { query.text.toString() }.collect { activeAt = 0 } }
    // 選んだ行は登録されて消えるので、光っている行の下で一覧が短くなることがある。
    val active = minOf(activeAt, items.size - 1)
    val blocked = busy != null
    fun pick(o: ComboboxOption?) {
        if (o != null && !blocked) onPick(o.value)
    }
    val scroll = rememberScrollState()
    // 行の上端（一覧の中の位置）と高さ。
    val rows = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val moved = remember { KeyMove() }
    fun moveTo(i: Int) {
        moved.pending = true
        activeAt = i
    }
    val density = LocalDensity.current
    LaunchedEffect(active, items) {
        if (!moved.pending) return@LaunchedEffect
        moved.pending = false
        val (y, h) = rows[active] ?: return@LaunchedEffect
        with(density) {
            val top = Space.s1.toPx() + y
            val margin = 4.dp.toPx()
            val view = scroll.viewportSize
            if (top < scroll.value) {
                scroll.scrollTo((top - margin).roundToInt())
            } else if (top + h > scroll.value + view) {
                scroll.scrollTo((top + h - view + margin).roundToInt())
            }
        }
    }

    val shape = RoundedCornerShape(Radius.xl)
    Column(Modifier.fillMaxWidth().background(colors.background, shape).cssBorder(colors.border, shape)) {
        Row(
            Modifier.fillMaxWidth().drawBehind {
                // `border-b border-border`
                val y = size.height - 0.5.dp.toPx()
                drawLine(colors.border, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }.padding(horizontal = Space.s3),
            horizontalArrangement = Arrangement.spacedBy(Space.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Lucide.Search, contentDescription = null, size = 16.dp, tint = colors.mutedForeground)
            BasicTextField(
                state = query,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .semantics { contentDescription = label }
                    .onPreviewKeyEvent { e ->
                        val n = items.size
                        if (e.type != KeyEventType.KeyDown || n == 0) return@onPreviewKeyEvent false
                        when (e.key) {
                            Key.DirectionDown, Key.DirectionUp -> moveTo((active + (if (e.key == Key.DirectionDown) 1 else -1) + n) % n)
                            Key.MoveHome, Key.MoveEnd -> moveTo(if (e.key == Key.MoveHome) 0 else n - 1)
                            else -> return@onPreviewKeyEvent false
                        }
                        true
                    },
                textStyle = type.sm.copy(color = colors.foreground),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                onKeyboardAction = { pick(items.getOrNull(active)) },
                lineLimits = TextFieldLineLimits.SingleLine,
                cursorBrush = SolidColor(colors.foreground),
                decorator = { field ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.text.isEmpty()) Text(searchPlaceholder, style = type.sm, color = colors.mutedForeground, maxLines = 1)
                        field()
                    }
                },
            )
        }

        // `max-h-64 overflow-y-auto`
        Box(Modifier.fillMaxWidth().heightIn(max = 256.dp).verticalScroll(scroll).padding(Space.s1)) {
            Highlight(rows[active].takeIf { items.isNotEmpty() })
            Column {
                items.forEachIndexed { i, o ->
                    key(o.value) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .onPlaced { rows[i] = it.positionInParent().y to it.size.height.toFloat() }
                                .alpha(if (blocked && busy != o.value) 0.5f else 1f)
                                .tappable(enabled = !blocked) {
                                    activeAt = i
                                    pick(o)
                                }
                                .padding(horizontal = Space.s2_5, vertical = Space.s2),
                            horizontalArrangement = Arrangement.spacedBy(Space.s2_5),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                MatchedText(o.label, q)
                                o.description?.let {
                                    Text(
                                        it,
                                        style = type.xs.copy(fontFamily = type.mono),
                                        color = colors.mutedForeground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (busy == o.value) {
                                Spinner(16.dp, colors.mutedForeground)
                            } else {
                                o.aside?.let { Text(it, style = type.xs, color = colors.mutedForeground, maxLines = 1) }
                            }
                        }
                    }
                }
                if (items.isEmpty()) {
                    Text(
                        emptyText,
                        Modifier.fillMaxWidth().padding(horizontal = Space.s3, vertical = Space.s6),
                        style = type.sm,
                        color = colors.mutedForeground,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** 光る行をキーで動かしたか（動かした行を見える所までスクロールする。描き直しには使わない）。 */
private class KeyMove {
    var pending = false
}

/** 光っている行の地（`absolute inset-x-1 rounded-lg bg-surface-raised`）。[at] は行の上端と高さ。最初は動かさずに置く。 */
@Composable
private fun Highlight(at: Pair<Float, Float>?) {
    val y = remember { Animatable(0f) }
    val h = remember { Animatable(0f) }
    var placed by remember { mutableStateOf(false) }
    val reduce = GashoTheme.reduceMotion
    LaunchedEffect(at) {
        val (top, height) = at ?: return@LaunchedEffect
        if (!placed || reduce) {
            y.snapTo(top)
            h.snapTo(height)
            placed = true
        } else {
            launch { y.animateTo(top, GLIDE) }
            h.animateTo(height, GLIDE)
        }
    }
    if (at == null || !placed) return
    val density = LocalDensity.current
    Box(
        Modifier
            .fillMaxWidth()
            .offset { IntOffset(0, y.value.roundToInt()) }
            .height(with(density) { h.value.toDp() })
            .background(GashoTheme.colors.surfaceRaised, RoundedCornerShape(Radius.lg)),
    )
}

/**
 * 行の名前（`block truncate text-sm font-medium`）。打った語 [query] と一致した所に、薄い色の下線を引く
 * （`underline decoration-muted-foreground underline-offset-[3px]`）。
 */
@Composable
private fun MatchedText(text: String, query: String) {
    val i = if (query.isEmpty()) -1 else text.lowercase().indexOf(query)
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val line = GashoTheme.colors.mutedForeground
    BasicText(
        text,
        modifier = if (i < 0) Modifier else Modifier.drawBehind {
            val l = layout ?: return@drawBehind
            val end = minOf(i + query.length, l.getLineEnd(0, visibleEnd = true))
            if (end <= i) return@drawBehind
            val y = l.getLineBaseline(0) + 3.dp.toPx()
            drawLine(line, Offset(l.getHorizontalPosition(i, true), y), Offset(l.getHorizontalPosition(end, true), y), strokeWidth = 1.dp.toPx())
        },
        style = GashoTheme.type.sm.medium.copy(color = GashoTheme.colors.foreground),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout = it },
    )
}
