package gasho.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.icon.lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.ring

// Web の `components/ui/data-table.tsx` の、640px より狭いときの形（行をカードにして重ね、並べ替えは選ぶ欄で選ぶ）の写し
// （Gasho.Web de26cba）。アプリはスマホの形だけを作る（docs/screens.md）ので、表の形・行を選ぶ欄・「さらに N 件を表示」
// （使う端末の画面は全部を出す）は写さない。

/**
 * 表の列（Web の `DataTableColumn`）。[value] は並べ替えと検索に使う値（Web の `accessor`）で、数は数として、ほかは文字として
 * 比べる。欄には [cell] を描き、無ければ [text] を欄の文字の型で書く。[primary] の列はカードの題にする（無ければ最初の列）。
 */
class DataTableColumn<T>(
    val key: String,
    val header: String,
    val value: (T) -> Any?,
    val sortable: Boolean = true,
    val primary: Boolean = false,
    val text: ((T) -> String)? = null,
    val cell: (@Composable (T) -> Unit)? = null,
)

/** 並べ替え（Web の `SortState`）。 */
data class DataTableSort(val key: String, val ascending: Boolean)

/** 欄の文字（Web で、カードが中の文字に継がせる大きさと色。行の高さはページの既定の 1.5 倍）。 */
object DataTableText {
    /** カードの題（`text-[14px] font-medium text-neutral-100`）。 */
    val primary: TextStyle @Composable get() = style(14f).medium.copy(color = GashoTheme.tailwind.neutral100)

    /** 題でない欄（`text-[13.5px] text-neutral-200`）。 */
    val cell: TextStyle @Composable get() = style(13.5f).copy(color = GashoTheme.tailwind.neutral200)

    /** 欄の名前（`text-[11.5px] text-neutral-500`）。 */
    internal val label: TextStyle @Composable get() = style(11.5f).copy(color = GashoTheme.tailwind.neutral500)

    @Composable
    private fun style(size: Float) = GashoTheme.type.sm.copy(fontSize = size.sp, lineHeight = (size * 1.5f).sp)
}

/**
 * 行を並べる表（Web の `DataTable` の、スマホの幅の形）。上に検索の欄（[searchPlaceholder]）、その下に並べ替えを選ぶ欄と、
 * 向きを変えるボタン、その下に行ごとのカード（題と、ほかの列を 2 列に並べたもの）。検索は、どれかの列の [DataTableColumn.value]
 * を文字にしたものに、打った文字が（大文字と小文字を区別せずに）入っている行を残す。並べ替えは [defaultSort] から始め、空の値は
 * 向きによらず最後に置く。どの行も無ければ [emptyState] を出す。[label] は読み上げの名前（Web の `ariaLabel`）。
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
    Column(modifier.fillMaxWidth().semantics { contentDescription = label }) {
        // 検索の欄の右には、Web では件数（スマホの幅では出さない）が gap-3 を空けて並ぶ。
        Box(Modifier.fillMaxWidth().height(44.dp).padding(end = Space.s3), contentAlignment = Alignment.CenterStart) {
            SearchField(search, searchPlaceholder, Modifier.widthIn(max = 320.dp).fillMaxWidth())
        }
        Spacer(Modifier.height(Space.s3))
        SortBar(columns, sort, onSort = { sort = it }, Modifier.padding(start = Space.s1, end = Space.s1, bottom = Space.s3))
        if (shown.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Space.s6, vertical = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.s3),
            ) { emptyState() }
            return@Column
        }
        Column(verticalArrangement = Arrangement.spacedBy(Space.s2_5)) {
            for (row in shown) {
                key(rowKey(row)) { Card(row, primary, columns.filter { it !== primary }) }
            }
        }
    }
}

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
private fun <T> CellContent(row: T, column: DataTableColumn<T>, style: TextStyle) {
    val cell = column.cell
    if (cell != null) {
        cell(row)
        return
    }
    val text = column.text?.invoke(row) ?: column.value(row)?.toString()
    // 値の無い欄は「—」を薄く書く（Web の `text-neutral-400`）。
    if (text == null) Text("—", style = style, color = GashoTheme.tailwind.neutral400) else Text(text, style = style, color = style.color)
}

/** 検索の欄（`h-10 rounded-xl bg-white/[0.05] pl-9 pr-3 text-[16px]`、左に虫眼鏡、フォーカスで `ring-2 ring-white/25`）。 */
@Composable
private fun SearchField(state: TextFieldState, placeholder: String, modifier: Modifier) {
    val tw = GashoTheme.tailwind
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(Radius.xl)
    val style = GashoTheme.type.base.copy(fontSize = 16.sp, color = tw.neutral100)
    BasicTextField(
        state = state,
        modifier = modifier
            .height(40.dp)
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
