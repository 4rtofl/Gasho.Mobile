// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.NonSkippableComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.bleedX
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.semibold

// Web の `components/side-panel.tsx` の写し（Gasho.Web de26cba）。スマホでは、パネルはセッションの画面の代わりに出し、
// 見出し（戻るボタン・題・ボタン）を上のバーに出す（Web の `PanelBarContext`。バーを 2 段にしない）。幅の広い形では、
// セッションの横に出し（[LocalPanelDocked]）、見出しをパネルの中に出す。

/** パネルの見出し: 題と、その下の小さい文字（場所）、上のバーの右に並べるボタン、戻るボタンの名前と押したとき。 */
class PanelHeading(
    val title: String,
    val subtitle: String?,
    val backLabel: String,
    val onClose: () -> Unit,
    val actions: (@Composable RowScope.() -> Unit)?,
)

/** 上のバーの、パネルの見出しを出す所（Web の `PanelBarContext`）。アプリの枠が 1 つ持ち、[SidePanel] が見出しを置く。 */
@Stable
class PanelBar {
    private var owner: Any? = null

    /** 出しているパネルの見出し。パネルを出していなければ null。 */
    var heading: PanelHeading? by mutableStateOf(null)
        private set

    internal fun show(by: Any, shown: PanelHeading) {
        owner = by
        heading = shown
    }

    internal fun hide(by: Any) {
        if (owner !== by) return
        owner = null
        heading = null
    }
}

/** [SidePanel] が見出しを置く上のバー。アプリの枠が渡す。 */
val LocalPanelBar = staticCompositionLocalOf<PanelBar> { error("パネルの見出しを出す上のバーがありません") }

/** パネルをセッションの横に出しているか（Web の `docked`。幅の広い形）。アプリの枠が渡す。 */
val LocalPanelDocked = staticCompositionLocalOf { false }

/**
 * セッションのパネル（ブランチのグラフ・ファイル）の枠。見出しを上のバー（[LocalPanelBar]）に置き、中身を縦にスクロールして
 * 描く（`px-4 py-4`）。呼び出し元が描き直すたびに見出しを置き直す（ボタンの中身だけが変わったときも、上のバーを描き直す）。
 * セッションの横に出しているとき（[LocalPanelDocked]）は、見出しを中身の上に描き、右上の閉じるボタンと Esc で閉じる。
 */
@NonSkippableComposable
@Composable
fun SidePanel(
    title: String,
    onClose: () -> Unit,
    subtitle: String? = null,
    backLabel: String = "セッションに戻る",
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalPanelDocked.current) {
        Column(
            Modifier.fillMaxSize().onKeyEvent { e ->
                // 中の欄で押した Esc も、ここまで上がってくる（Web の `closesPanel`）。
                (e.type == KeyEventType.KeyDown && e.key == Key.Escape).also { if (it) onClose() }
            },
        ) {
            DockedHeading(title, subtitle, actions, onClose)
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(Space.s4), content = content)
        }
        return
    }
    val bar = LocalPanelBar.current
    val owner = remember { Any() }
    val heading = PanelHeading(title, subtitle, backLabel, onClose, actions)
    SideEffect { bar.show(owner, heading) }
    DisposableEffect(bar) { onDispose { bar.hide(owner) } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Space.s4), content = content)
}

/**
 * セッションの横に出したパネルの見出し（`border-b border-border px-4 py-3`、中は `flex items-start gap-2`）。題（`text-base
 * font-semibold tracking-tight`）とその下の場所（`text-xs text-muted-foreground`）、ボタン（`gap-1.5`）、閉じるボタン（`-mr-1
 * size-7 text-muted-foreground`、`X` 16dp）。
 */
@Composable
private fun DockedHeading(title: String, subtitle: String?, actions: (@Composable RowScope.() -> Unit)?, onClose: () -> Unit) {
    val colors = GashoTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val px = 1.dp.toPx()
                drawRect(colors.border, Offset(0f, size.height - px), Size(size.width, px))
            }
            .padding(start = Space.s4, end = Space.s4 - 4.dp, top = Space.s3, bottom = Space.s3 + 1.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                Modifier.semantics { heading() },
                style = GashoTheme.type.base.semibold.copy(letterSpacing = (-0.025).em),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle?.let { Text(it, style = GashoTheme.type.xs, color = colors.mutedForeground, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        if (actions != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s1_5), verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        IconButton(Lucide.X, label = "閉じる", onClick = onClose, tint = colors.mutedForeground, size = 28.dp, iconSize = 16.dp)
    }
}

/**
 * 上のバーに出す、パネルの見出し（`flex min-w-0 flex-1 items-center gap-2`）。戻るボタン（`-ml-1 size-8 rounded-lg
 * text-muted-foreground`、`ArrowLeft` 16dp）、題（`text-sm leading-tight font-semibold`）とその下の場所（`text-[11px]
 * leading-tight text-muted-foreground`）、ボタン（`gap-1.5`）。題は 64dp までは残し（`min-w-16`）、入らないボタンは横に
 * スクロールする。
 */
@Composable
fun PanelBarContent(heading: PanelHeading, modifier: Modifier = Modifier) {
    val muted = GashoTheme.colors.mutedForeground
    val actions = heading.actions
    Layout(
        content = {
            IconButton(Lucide.ArrowLeft, label = heading.backLabel, onClick = heading.onClose, tint = muted, size = 32.dp, iconSize = 16.dp)
            Column {
                Text(
                    heading.title,
                    Modifier.semantics { heading() },
                    style = GashoTheme.type.sm.semibold.copy(lineHeight = 1.25.em),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                heading.subtitle?.let {
                    Text(it, style = GashoTheme.type.xs.copy(fontSize = 11.sp, lineHeight = 1.25.em), color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (actions != null) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(Space.s1_5),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val gap = Space.s2.roundToPx()
        val pull = 4.dp.roundToPx()
        val minTitle = 64.dp.roundToPx()
        val width = constraints.maxWidth
        val loose = Constraints(maxHeight = constraints.maxHeight)
        val back = measurables[0].measure(loose)
        val backW = back.width - pull
        val room = (width - backW - gap).coerceAtLeast(0)
        val actionsP = measurables.getOrNull(2)?.let { m ->
            val most = (room - gap - minTitle).coerceAtLeast(0)
            m.measure(Constraints(maxWidth = minOf(m.maxIntrinsicWidth(constraints.maxHeight), most), maxHeight = constraints.maxHeight))
        }
        val titleW = (room - (actionsP?.let { it.width + gap } ?: 0)).coerceAtLeast(0)
        val title = measurables[1].measure(Constraints(minWidth = titleW, maxWidth = titleW, maxHeight = constraints.maxHeight))
        val height = constraints.maxHeight
        layout(width, height) {
            back.place(-pull, (height - back.height) / 2)
            title.place(backW + gap, (height - title.height) / 2)
            actionsP?.place(backW + gap + titleW + gap, (height - actionsP.height) / 2)
        }
    }
}

/** [PanelButton] の見た目。 */
enum class PanelButtonLook {
    /** `border border-border`。 */
    Plain,

    /** 押してある（`aria-pressed`。`border-border-hover bg-surface-raised text-foreground`）。 */
    Pressed,

    /** 保存する（`border-transparent bg-primary font-medium text-primary-foreground`）。 */
    Primary,
}

/**
 * パネルの見出しの、枠の付いた小さいボタン（Web の `PANEL_BUTTON`: `inline-flex items-center gap-1.5 rounded-lg border
 * border-border px-2.5 py-1 text-xs disabled:opacity-50`）。[icon] は 14dp で、[text] の前（[iconAfter] なら後）に描く。
 * [spinning] のあいだは絵を回す（`animate-spin`。読み込み中）。絵だけのボタンは [label] を読み上げる。
 */
@Composable
fun PanelButton(
    text: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconAfter: Boolean = false,
    spinning: Boolean = false,
    label: String? = null,
    enabled: Boolean = true,
    look: PanelButtonLook = PanelButtonLook.Plain,
) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    val content = if (look == PanelButtonLook.Primary) colors.primaryForeground else colors.foreground
    val face = when (look) {
        PanelButtonLook.Plain -> Modifier.cssBorder(colors.border, shape)
        PanelButtonLook.Pressed -> Modifier.background(colors.surfaceRaised, shape).cssBorder(colors.borderHover, shape)
        PanelButtonLook.Primary -> Modifier.background(colors.primary, shape).cssBorder(colors.primary.copy(alpha = 0f), shape)
    }
    val style = if (look == PanelButtonLook.Primary) GashoTheme.type.xs.medium else GashoTheme.type.xs
    @Composable
    fun mark() {
        if (icon == null) return
        if (spinning) SpinningIcon(icon, size = 14.dp, tint = content) else Icon(icon, contentDescription = null, size = 14.dp, tint = content)
    }
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.5f)
            .then(face)
            .tappable(enabled = enabled, onClick = onClick)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
            .padding(horizontal = 10.dp, vertical = Space.s1),
        horizontalArrangement = Arrangement.spacedBy(Space.s1_5),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!iconAfter) mark()
        if (text != null) Text(text, style = style, color = content, maxLines = 1)
        if (iconAfter) mark()
    }
}

/**
 * セッションのフォルダーの中のリポジトリごとのタブ（Web の `RepoTabs`: `-mx-4 mb-4 flex gap-1 overflow-x-auto border-b
 * border-border px-4`）。選んだタブは `border-b-2 border-foreground text-foreground`、ほかは `text-muted-foreground`。
 */
@Composable
fun RepoTabs(repos: List<String>, selected: String, onSelect: (String) -> Unit) {
    val colors = GashoTheme.colors
    val line = colors.border
    Row(
        Modifier
            .padding(bottom = Space.s4)
            .bleedX(Space.s4)
            .drawBehind {
                val y = size.height - 0.5.dp.toPx()
                drawLine(line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Space.s4)
            .semantics { contentDescription = "リポジトリ" },
        horizontalArrangement = Arrangement.spacedBy(Space.s1),
    ) {
        for (path in repos) {
            val on = path == selected
            val under = if (on) colors.foreground else colors.foreground.copy(alpha = 0f)
            Box(
                Modifier
                    .tappable(role = Role.Tab) { onSelect(path) }
                    .semantics { this.selected = on }
                    .drawBehind {
                        val h = 2.dp.toPx()
                        drawRect(under, Offset(0f, size.height - h), Size(size.width, h))
                    }
                    .padding(horizontal = Space.s3, vertical = Space.s2),
            ) {
                Text(path, style = GashoTheme.type.sm, color = if (on) colors.foreground else colors.mutedForeground, maxLines = 1)
            }
        }
    }
}
