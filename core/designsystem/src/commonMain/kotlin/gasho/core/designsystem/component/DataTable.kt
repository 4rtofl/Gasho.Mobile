// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.atLeastSm
import gasho.core.designsystem.bleedX
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.icon.lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.ring
import gasho.core.designsystem.tabularNums

// Web の `components/ui/data-table.tsx` の写し（Gasho.Web de26cba）。表の幅が 640dp 未満なら行をカードにして重ね、並べ替えは
// 選ぶ欄で選ぶ。640dp 以上なら列の見出しで並べ替える表にする。使う端末の画面が使わない、行を選ぶ欄・「さらに N 件を表示」（全部を
// 出す）・行を押したときの動きは写さない。

/**
 * 表の列（Web の `DataTableColumn`）。[value] は並べ替えと検索に使う値（Web の `accessor`）で、数は数として、ほかは文字として
 * 比べる。欄には [cell] を描き、無ければ [text] を欄の文字の型で書く。[primary] の列はカードの題にする（無ければ最初の列）。
 * 表の形では、[width] の幅（無ければ、[primary] の列は残りの幅の 1.8、ほかは 1 の割合）に置き、[alignEnd] なら右に寄せる。
 */
class DataTableColumn<T>(
    val key: String,
    val header: String,
    val value: (T) -> Any?,
    val sortable: Boolean = true,
    val primary: Boolean = false,
    val text: ((T) -> String)? = null,
    val width: DataTableWidth? = null,
    val alignEnd: Boolean = false,
    val cell: (@Composable (T) -> Unit)? = null,
)

/** 表の形での列の幅（Web の `width` の CSS grid の列: `"140px"` は [Fixed]、`"minmax(0, 2fr)"` は [Share]）。 */
sealed interface DataTableWidth {
    data class Fixed(val width: Dp) : DataTableWidth

    /** 決まった幅の列の残りを、[share] の割合で分ける。 */
    data class Share(val share: Float) : DataTableWidth
}

/** 並べ替え（Web の `SortState`）。 */
data class DataTableSort(val key: String, val ascending: Boolean)

/** 欄の文字（Web で、カードと表の欄が中の文字に継がせる大きさと色。行の高さはページの既定の 1.5 倍）。 */
object DataTableText {
    /** カードの題（`text-[14px] font-medium text-neutral-100`）。表では `text-[13.5px]`。 */
    val primary: TextStyle @Composable get() = style(if (LocalTableForm.current) 13.5f else 14f).medium.copy(color = GashoTheme.tailwind.neutral100)

    /** 題でない欄（`text-[13.5px] text-neutral-200`）。表では `text-neutral-300`。 */
    val cell: TextStyle @Composable get() = style(13.5f).copy(color = if (LocalTableForm.current) GashoTheme.tailwind.neutral300 else GashoTheme.tailwind.neutral200)

    /** 欄の名前（`text-[11.5px] text-neutral-500`）。 */
    internal val label: TextStyle @Composable get() = style(11.5f).copy(color = GashoTheme.tailwind.neutral500)

    @Composable
    private fun style(size: Float) = GashoTheme.type.sm.copy(fontSize = size.sp, lineHeight = (size * 1.5f).sp)
}

/** 表の形で描いているか（Web の `cards` の逆）。欄の文字の大きさと色を変える。 */
private val LocalTableForm = staticCompositionLocalOf { false }

/** これより狭ければ、行をカードにする（Web の `cardBreakpoint`）。 */
private val CARD_BREAKPOINT = 640.dp

/** 表の形の、見出しと行を入れて中でスクロールする所の高さの上限（Web の `maxHeight`）。 */
private val TABLE_MAX_HEIGHT = 520.dp

/**
 * 行を並べる表（Web の `DataTable`）。上に検索の欄（[searchPlaceholder]）と、窓の幅が 640dp 以上なら右に件数。その下は、表の幅が
 * 640dp 未満なら、並べ替えを選ぶ欄と向きを変えるボタンと、行ごとのカード（題と、ほかの列を 2 列に並べたもの）。640dp 以上なら、
 * 列の見出しを押して並べ替える表（押すたびに昇順・降順・既定の順）。検索は、どれかの列の [DataTableColumn.value] を文字にしたもの
 * に、打った文字が（大文字と小文字を区別せずに）入っている行を残す。並べ替えは [defaultSort] から始め、空の値は向きによらず最後に
 * 置く。どの行も無ければ [emptyState] を出す。[label] は読み上げの名前（Web の `ariaLabel`）。
 */
@Composable
fun <T> DataTable(
    rows: List<T>,
    columns: List<DataTableColumn<T>>,
    rowKey: (T) -> Any,
    label: String,
    emptyState: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    defaultSort: DataTableSort? = null,
    searchPlaceholder: String = "検索…",
) {
    val search = rememberTextFieldState()
    var sort by remember { mutableStateOf(defaultSort) }
    val query = search.text.toString().trim().lowercase()
    val shown = remember(rows, columns, query, sort) { processRows(rows, columns, query, sort) }
    val primary = columns.firstOrNull { it.primary } ?: columns.first()
    BoxWithConstraints(modifier.fillMaxWidth().semantics { contentDescription = label }) {
        val table = maxWidth >= CARD_BREAKPOINT
        CompositionLocalProvider(LocalTableForm provides table) {
            Column(Modifier.fillMaxWidth()) {
                Toolbar(search, searchPlaceholder, shown.size)
                Spacer(Modifier.height(Space.s3))
                if (table) {
                    Table(shown, columns, primary, rowKey, sort, onSort = { sort = it }, emptyState)
                    return@Column
                }
                SortBar(columns, sort, onSort = { sort = it }, Modifier.padding(start = Space.s1, end = Space.s1, bottom = Space.s3))
                if (shown.isEmpty()) {
                    Empty(emptyState)
                    return@Column
                }
                Column(verticalArrangement = Arrangement.spacedBy(Space.s2_5)) {
                    for (row in shown) {
                        key(rowKey(row)) { Card(row, primary, columns.filter { it !== primary }) }
                    }
                }
            }
        }
    }
}

/** 検索の欄と、窓の幅が 640dp 以上なら右に件数（`text-[12.5px] tabular-nums text-neutral-500 hidden sm:block`）。 */
@Composable
private fun Toolbar(search: TextFieldState, placeholder: String, count: Int) {
    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        // 件数を出さないときも、右の空の欄とのあいだの gap-3 は残る。
        Box(Modifier.weight(1f).padding(end = Space.s3), contentAlignment = Alignment.CenterStart) {
            SearchField(search, placeholder, Modifier.widthIn(max = 320.dp).fillMaxWidth())
        }
        if (atLeastSm()) {
            Text("$count 件", style = GashoTheme.type.xs.copy(fontSize = 12.5.sp).tabularNums, color = GashoTheme.tailwind.neutral500, maxLines = 1)
        }
    }
}

/** どの行も無いとき（`flex flex-col items-center gap-3 px-6 py-14`）。 */
@Composable
private fun Empty(emptyState: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Space.s6, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s3),
    ) { emptyState() }
}

/**
 * 表の形（`overflow-hidden rounded-2xl bg-background`）。Web の `ring-1` は、同じ要素の style の `boxShadow`（暗い画面では見えない
 * 影）が上書きして描かれないので、周りの線は描かない。見出しの行（`h-11 text-[12px] font-medium`、
 * 下に線）は上に留め、行（`min-h-[60px]`、最後の行のほかは下に線）は、見出しと合わせて [TABLE_MAX_HEIGHT] を超えたら中でスクロールする。
 */
@Composable
private fun <T> Table(
    rows: List<T>,
    columns: List<DataTableColumn<T>>,
    primary: DataTableColumn<T>,
    rowKey: (T) -> Any,
    sort: DataTableSort?,
    onSort: (DataTableSort?) -> Unit,
    emptyState: @Composable () -> Unit,
) {
    val tw = GashoTheme.tailwind
    val shape = RoundedCornerShape(Radius.xxl)
    val line = tw.white.copy(alpha = 0.07f)
    Column(Modifier.fillMaxWidth().background(GashoTheme.colors.background, shape).clip(shape)) {
        Row(Modifier.fillMaxWidth().lineBelow(line), verticalAlignment = Alignment.CenterVertically) {
            for (c in columns) HeaderCell(c, primary, sort, onSort)
        }
        Column(Modifier.fillMaxWidth().heightIn(max = TABLE_MAX_HEIGHT - HEADER_HEIGHT).verticalScroll(rememberScrollState())) {
            if (rows.isEmpty()) Empty(emptyState)
            rows.forEachIndexed { i, row ->
                key(rowKey(row)) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 60.dp).then(if (i < rows.lastIndex) Modifier.lineBelow(line) else Modifier),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (c in columns) {
                            Box(
                                track(c, primary).padding(horizontal = Space.s3, vertical = Space.s3_5),
                                contentAlignment = if (c.alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
                            ) {
                                CellContent(row, c, if (c === primary) DataTableText.primary else DataTableText.cell, if (c.alignEnd) TextAlign.End else null)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 見出しの行の高さ（`h-11` と、下の線の 1px）。 */
private val HEADER_HEIGHT = 45.dp

/**
 * 列の見出し（`flex h-11 items-center px-3`）。並べ替えられる列は、押すと昇順・降順・既定の順の順に変える（`-mx-2 h-8 gap-1.5
 * rounded-lg px-2`。並べ替えている列は `text-neutral-100`、ほかは `text-neutral-500`）。右に寄せる列は、向きの絵を字の左に置く。
 */
@Composable
private fun <T> RowScope.HeaderCell(c: DataTableColumn<T>, primary: DataTableColumn<T>, sort: DataTableSort?, onSort: (DataTableSort?) -> Unit) {
    val tw = GashoTheme.tailwind
    val style = GashoTheme.type.xs.copy(fontSize = 12.sp).medium
    Box(
        track(c, primary).height(44.dp).padding(horizontal = Space.s3),
        contentAlignment = if (c.alignEnd) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        if (!c.sortable) {
            if (c.header.isNotEmpty()) Text(c.header, style = style, color = tw.neutral500, maxLines = 1, overflow = TextOverflow.Ellipsis)
            return@Box
        }
        val ascending = sort?.takeIf { it.key == c.key }?.ascending
        val color = if (ascending != null) tw.neutral100 else tw.neutral500
        Row(
            Modifier
                .bleedX(Space.s2)
                .height(32.dp)
                .clip(RoundedCornerShape(Radius.lg))
                .semantics(mergeDescendants = true) {
                    stateDescription = when (ascending) { true -> "昇順"; false -> "降順"; null -> "並べ替えていない" }
                }
                .tappable(role = Role.Button, widenTouch = false) { onSort(nextHeaderSort(sort, c.key)) }
                .padding(horizontal = Space.s2),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (c.alignEnd) SortIcon(ascending, color)
            Text(c.header, Modifier.weight(1f, fill = false), style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!c.alignEnd) SortIcon(ascending, color)
        }
    }
}

/** 列 [key] の見出しを押したあとの並べ替え（Web の `clickHeader`）。ほかの列なら昇順、昇順なら降順、降順なら既定の順。 */
internal fun nextHeaderSort(sort: DataTableSort?, key: String): DataTableSort? = when {
    sort?.key != key -> DataTableSort(key, ascending = true)
    sort.ascending -> DataTableSort(key, ascending = false)
    else -> null
}

/** 表の形での列の幅（[DataTableColumn.width]）。 */
private fun <T> RowScope.track(c: DataTableColumn<T>, primary: DataTableColumn<T>): Modifier = when (val w = c.width) {
    is DataTableWidth.Fixed -> Modifier.width(w.width)
    is DataTableWidth.Share -> Modifier.weight(w.share)
    null -> Modifier.weight(if (c === primary) 1.8f else 1f)
}

/** 下に 1px の線を引く（`border-b`）。線の分だけ中身を上げる。 */
private fun Modifier.lineBelow(color: Color): Modifier = drawBehind {
    val y = size.height - 0.5.dp.toPx()
    drawLine(color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
}.padding(bottom = 1.dp)

@Composable
private fun <T> Card(row: T, primary: DataTableColumn<T>, rest: List<DataTableColumn<T>>) {
    val tw = GashoTheme.tailwind
    val shape = RoundedCornerShape(Radius.xxl)
    Column(
        Modifier
            .fillMaxWidth()
            .ring(tw.white.copy(alpha = 0.07f), Radius.xxl)
            .background(GashoTheme.colors.background, shape)
            .padding(Space.s4),
    ) {
        Box(Modifier.fillMaxWidth()) { CellContent(row, primary, DataTableText.primary) }
        if (rest.isEmpty()) return@Column
        Spacer(Modifier.height(Space.s3_5))
        Column(verticalArrangement = Arrangement.spacedBy(Space.s3_5)) {
            for (pair in rest.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s4)) {
                    for (c in pair) {
                        Column(Modifier.weight(1f)) {
                            // 名前の無い列（Web の空の `<p className="mb-1">`）も、名前の下の余白は残る。
                            if (c.header.isEmpty()) Spacer(Modifier.height(Space.s1)) else Text(c.header, Modifier.padding(bottom = Space.s1), style = DataTableText.label, color = DataTableText.label.color)
                            CellContent(row, c, DataTableText.cell)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun <T> CellContent(row: T, column: DataTableColumn<T>, style: TextStyle, textAlign: TextAlign? = null) {
    val cell = column.cell
    if (cell != null) {
        cell(row)
        return
    }
    val text = column.text?.invoke(row) ?: column.value(row)?.toString()
    // 値の無い欄は「—」を薄く書く（Web の `text-neutral-400`）。
    if (text == null) Text("—", style = style, color = GashoTheme.tailwind.neutral400, textAlign = textAlign) else Text(text, style = style, color = style.color, textAlign = textAlign)
}

/** 検索の欄（`h-10 rounded-xl bg-white/[0.05] pl-9 pr-3 text-[16px] sm:h-9 sm:text-[13.5px]`、左に虫眼鏡、フォーカスで `ring-2 ring-white/25`）。 */
@Composable
private fun SearchField(state: TextFieldState, placeholder: String, modifier: Modifier) {
    val tw = GashoTheme.tailwind
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(Radius.xl)
    val sm = atLeastSm()
    val style = GashoTheme.type.base.copy(fontSize = if (sm) 13.5.sp else 16.sp, color = tw.neutral100)
    BasicTextField(
        state = state,
        modifier = modifier
            .height(if (sm) 36.dp else 40.dp)
            .then(if (focused) Modifier.ring(tw.white.copy(alpha = 0.25f), Radius.xl, 2.dp) else Modifier)
            .background(tw.white.copy(alpha = 0.05f), shape)
            .semantics { contentDescription = "行を検索" },
        textStyle = style,
        lineLimits = TextFieldLineLimits.SingleLine,
        interactionSource = interaction,
        cursorBrush = SolidColor(tw.neutral100),
        decorator = { field ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                Icon(SearchIcon, contentDescription = null, modifier = Modifier.padding(start = Space.s3), size = 16.dp, tint = tw.neutral400)
                Box(Modifier.fillMaxWidth().padding(start = 36.dp, end = Space.s3), contentAlignment = Alignment.CenterStart) {
                    if (state.text.isEmpty()) Text(placeholder, style = style, color = tw.neutral400, maxLines = 1)
                    field()
                }
            }
        },
    )
}

/** Web の検索の欄の虫眼鏡（lucide の search より小さい円と短い柄。太さ 1.8）。 */
private val SearchIcon: ImageVector by lazy {
    lucide("DataTableSearch", strokeWidth = 1.8f) {
        path("M17.5 11a6.5 6.5 0 1 1 -13 0a6.5 6.5 0 1 1 13 0z")
        path("m16 16 4 4")
    }
}

/**
 * 並べ替えを選ぶ欄（`h-10 rounded-xl bg-white/[0.05] pl-3 pr-8 text-[16px]`。「並べ替え：既定の順」と、並べ替えられる列）と、
 * 向きを変えるボタン（`h-10 w-10`。並べ替えていなければ押せない）。列を選び直しても、向きはそのまま（初めは降順）。
 */
@Composable
private fun <T> SortBar(columns: List<DataTableColumn<T>>, sort: DataTableSort?, onSort: (DataTableSort?) -> Unit, modifier: Modifier) {
    val tw = GashoTheme.tailwind
    val shape = RoundedCornerShape(Radius.xl)
    var open by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val sortable = columns.filter { it.sortable }
    val shown = sortable.firstOrNull { it.key == sort?.key }?.let { "並べ替え：${it.header}" } ?: "並べ替え：既定の順"
    val style = GashoTheme.type.base.copy(fontSize = 16.sp)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .padding(start = Space.s1)
                .weight(1f)
                .height(40.dp)
                .onGloballyPositioned { bounds = it.boundsInRoot() }
                .background(tw.white.copy(alpha = 0.05f), shape)
                .semantics(mergeDescendants = true) {
                    contentDescription = "並べ替え"
                    stateDescription = shown
                }
                .tappable(role = Role.DropdownList, widenTouch = false) { open = true },
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(shown, Modifier.padding(start = Space.s3, end = Space.s8), style = style, color = tw.neutral100, maxLines = 1, overflow = TextOverflow.Clip)
            Icon(
                Lucide.ChevronDown,
                contentDescription = null,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = Space.s3),
                size = 14.dp,
                tint = tw.neutral500,
            )
        }
        val ascending = sort?.ascending
        Box(
            Modifier
                .size(40.dp)
                .alpha(if (sort == null) 0.4f else 1f)
                .background(tw.white.copy(alpha = 0.05f), shape)
                .semantics { contentDescription = if (ascending == true) "降順に切り替える" else "昇順に切り替える" }
                .tappable(enabled = sort != null, role = Role.Button) { sort?.let { onSort(it.copy(ascending = !it.ascending)) } },
            contentAlignment = Alignment.Center,
        ) {
            SortIcon(ascending, tw.neutral300)
        }
    }
    if (open) {
        val width = with(LocalDensity.current) { bounds.width.toDp() }
        Menu(anchor = MenuAnchor.Below(bounds, alignEnd = false), onDismiss = { open = false }, label = "並べ替え", width = width) {
            MenuChoiceItem("並べ替え：既定の順", selected = sort == null, onClick = {
                open = false
                onSort(null)
            })
            for (c in sortable) {
                MenuChoiceItem("並べ替え：${c.header}", selected = sort?.key == c.key, onClick = {
                    open = false
                    onSort(DataTableSort(c.key, ascending = sort?.ascending ?: false))
                })
            }
        }
    }
}

/** 並べ替えの向きの絵（12×14 の中の上と下の山。向いている方を濃く、並べ替えていなければ両方を薄く）。 */
@Composable
private fun SortIcon(ascending: Boolean?, color: Color) {
    val up = when (ascending) { true -> 1f; false -> 0.2f; null -> 0.4f }
    val down = when (ascending) { false -> 1f; true -> 0.2f; null -> 0.4f }
    Canvas(Modifier.size(12.dp)) {
        // 12×14 の絵を、12dp の四角に縦が収まるように縮めて真ん中に置く。
        val s = size.height / 14f
        val dx = (size.width - 12f * s) / 2f
        fun p(x: Float, y: Float) = Offset(dx + x * s, y * s)
        val stroke = Stroke(width = 1.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun chevron(a: Offset, b: Offset, c: Offset, alpha: Float) {
            val path = Path().apply {
                moveTo(a.x, a.y)
                lineTo(b.x, b.y)
                lineTo(c.x, c.y)
            }
            drawPath(path, color.copy(alpha = color.alpha * alpha), style = stroke)
        }
        chevron(p(3f, 5.2f), p(6f, 2.2f), p(9f, 5.2f), up)
        chevron(p(3f, 8.8f), p(6f, 11.8f), p(9f, 8.8f), down)
    }
}

/** 検索と並べ替えをした行（Web の `processed`）。 */
internal fun <T> processRows(rows: List<T>, columns: List<DataTableColumn<T>>, query: String, sort: DataTableSort?): List<T> {
    val found = if (query.isEmpty()) {
        rows
    } else {
        rows.filter { r -> columns.any { c -> c.value(r)?.toString()?.lowercase()?.contains(query) == true } }
    }
    val column = sort?.let { s -> columns.firstOrNull { it.key == s.key } } ?: return found
    val sign = if (sort.ascending) 1 else -1
    return found.withIndex().sortedWith { p, q ->
        val pv = column.value(p.value)
        val qv = column.value(q.value)
        when {
            // 空の値は、向きによらず最後。
            pv == null || qv == null -> if (pv == null && qv == null) p.index - q.index else if (pv == null) 1 else -1
            else -> compareCells(pv, qv) * sign
        }.takeIf { it != 0 } ?: (p.index - q.index)
    }.map { it.value }
}

/** 数は数として、ほかは文字として（数字の並びは数として、大文字と小文字を区別せずに）比べる（Web の `compareValues`）。 */
internal fun compareCells(a: Any, b: Any): Int {
    val x = if (a is Boolean) (if (a) 1 else 0) else a
    val y = if (b is Boolean) (if (b) 1 else 0) else b
    if (x is Number && y is Number) return x.toDouble().compareTo(y.toDouble())
    return naturalCompare(x.toString(), y.toString())
}

/** 「item 2」を「item 10」より前にする比べ方（`localeCompare` の `numeric: true, sensitivity: "base"`）。 */
internal fun naturalCompare(a: String, b: String): Int {
    var i = 0
    var j = 0
    while (i < a.length && j < b.length) {
        if (a[i].isDigit() && b[j].isDigit()) {
            val si = i
            val sj = j
            while (i < a.length && a[i].isDigit()) i++
            while (j < b.length && b[j].isDigit()) j++
            val x = a.substring(si, i).trimStart('0')
            val y = b.substring(sj, j).trimStart('0')
            if (x.length != y.length) return x.length.compareTo(y.length)
            val d = x.compareTo(y)
            if (d != 0) return d
        } else {
            val d = a[i].lowercaseChar().compareTo(b[j].lowercaseChar())
            if (d != 0) return d
            i++
            j++
        }
    }
    return (a.length - i).compareTo(b.length - j)
}
