// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.plugins

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.atLeastSm
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Section
import gasho.core.designsystem.component.SmallButton
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.WrapAlign
import gasho.core.designsystem.component.WrapBetween
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.tabularNums
import gasho.core.protocol.CatalogPlugin
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.PluginDaemonState
import gasho.core.protocol.PluginInfo
import gasho.core.state.worktree.apiSupported

// Web の `apps/web/src/views/plugins.tsx` の `PluginCard`・`CatalogCard`・`DaemonStates` と、`components/ui/switch.tsx` の写し
// （Gasho.Web de26cba）。

/** 小さい縁取りのボタン（`BUTTON`: `rounded-lg border px-2.5 py-1 text-xs`）の高さ。 */
private val BUTTON_HEIGHT = 26.dp

/** 札（`CHIP`: `rounded-full border border-border px-1.5 py-px text-[11px] font-normal text-muted-foreground`）。 */
@Composable
private fun Chip(text: String, border: Color = GashoTheme.colors.border, color: Color = GashoTheme.colors.mutedForeground) {
    Box(Modifier.cssBorder(border, CircleShape).padding(horizontal = Space.s1_5, vertical = 1.dp)) {
        // 行の高さは、周りの `text-sm` の比（20 / 14）を 11px に掛けたもの。
        Text(text, style = GashoTheme.type.xs.copy(fontSize = 11.sp, lineHeight = (11f * 20f / 14f).sp), color = color, maxLines = 1)
    }
}

/** 名前の行（`flex flex-wrap items-center gap-x-2 gap-y-1 text-sm font-medium`）。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalArrangement = Arrangement.spacedBy(Space.s1),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

/** 版の文字（`text-xs font-normal text-muted-foreground tabular-nums`）。 */
@Composable
private fun Version(text: String) = Text(text, style = GashoTheme.type.xs.tabularNums, color = GashoTheme.colors.mutedForeground)

/** カードの下の 1 行（`text-xs`）。 */
@Composable
private fun Line(text: String, color: Color, modifier: Modifier = Modifier) = Text(text, modifier, style = GashoTheme.type.xs, color = color)

/**
 * 入れたプラグインのカード（Web の `PluginCard`）。名前の行（絵・名前・版・更新できる版・ジャンル・開発中・カタログに無い）、説明、
 * id と、右のボタン（更新・設定・有効のスイッチ・外す）。入らなければボタンは名前の下に送る。下に、動かせない理由・操作の失敗・
 * 注意・権限と、daemon の部分の working server ごとの状態を書く。[updating] は今「更新」か「すべて更新」がこれを更新しているか、
 * [busy] はほかの操作の答えを待っているか、[updatingAll] は「すべて更新」が動いているか。
 */
@Composable
internal fun PluginCard(
    p: InstalledPlugin,
    machines: List<MachineInfo>,
    updating: Boolean,
    busy: Boolean,
    updatingAll: Boolean,
    error: String?,
    failure: String?,
    onUpdate: () -> Unit,
    onSettings: () -> Unit,
    onEnable: (Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    val info = p.info
    val m = info.manifest
    val waiting = updating || busy
    Section {
        // スイッチとボタンは右上に置き、スマホだけ、入らなければ文の下へ送る（`flex-wrap sm:flex-nowrap`、左は `sm:flex-1`）。
        WrapBetween(gapX = Space.s3, gapY = Space.s3, align = WrapAlign.Top, firstBasis = if (atLeastSm()) 0.dp else null, first = {
            Column {
                NameRow {
                    Icon(if (m.theme != null) Lucide.Palette else Lucide.Puzzle, contentDescription = null, size = 16.dp, tint = colors.mutedForeground)
                    Text(m.name, style = GashoTheme.type.sm.medium)
                    if (m.version.isNotEmpty()) Version(m.version)
                    p.update?.let { u ->
                        Text(
                            if (p.canUpdate) "（${u.version} に更新できる）" else "（${u.version} は API ${u.api} が要る）",
                            style = GashoTheme.type.xs,
                            color = if (p.canUpdate) tw.sky300 else colors.mutedForeground,
                        )
                    }
                    // カタログが載せていないジャンルのテーマも、テーマと言う。
                    if (p.genre != null) Chip(p.genre) else if (m.theme != null) Chip("テーマ")
                    if (info.dev) Chip("開発中", border = tw.sky500.copy(alpha = 0.4f), color = tw.sky300)
                    if (p.missing) Chip("GashoPlugins の一覧にない", border = tw.amber500.copy(alpha = 0.3f), color = tw.amber400)
                }
                m.description?.let { Line(it, colors.mutedForeground, Modifier.padding(top = Space.s1)) }
                Text(info.id, Modifier.padding(top = Space.s1), style = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono, fontSize = 11.sp), color = colors.mutedForeground)
            }
        }) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
                if (p.canUpdate) {
                    SmallButton(
                        if (updating) "更新しています…" else "更新",
                        if (updating) Lucide.LoaderCircle else Lucide.CircleArrowUp,
                        enabled = !waiting && !updatingAll,
                        spinning = updating,
                        height = BUTTON_HEIGHT,
                        onClick = onUpdate,
                    )
                }
                if (!m.settings.isNullOrEmpty() && info.enabled) SmallButton("設定", Lucide.Settings2, height = BUTTON_HEIGHT, onClick = onSettings)
                Switch(info.enabled, enabled = !waiting, label = "${m.name} を有効にする", onChange = onEnable)
                RemoveButton("${m.name} を外す", enabled = !waiting, onClick = onRemove)
            }
        }
        info.error?.let { Line(it, tw.red400) }
        error?.let { Line(it, tw.red400) }
        if (p.canUpdate) failure?.let { Line(it, tw.red400) }
        p.note?.let { Line(it, tw.amber400) }
        permissionsText(m.permissions)?.let { Line(it, colors.mutedForeground) }
        // 無効なら、どの working server でも動かさない（どれも、そうと言うだけになる）。
        if (m.daemon != null && info.enabled) DaemonStates(info, machines)
    }
}

/** カタログにあって入れていないプラグインのカード（Web の `CatalogCard`）。「追加」で、聞いてから入れる。 */
@Composable
internal fun CatalogCard(plugin: CatalogPlugin, genre: String?, pluginApi: String, onAdd: () -> Unit) {
    val colors = GashoTheme.colors
    val problem = if (apiSupported(plugin.api, pluginApi)) null else needsApi(plugin.api)
    val shape = RoundedCornerShape(Radius.xxl)
    // 左は `flex-1`（幅 0 から広げる）なので、「追加」はいつも右に置く。
    WrapBetween(
        gapX = Space.s3,
        gapY = Space.s3,
        align = WrapAlign.Top,
        modifier = Modifier.background(colors.surface.copy(alpha = 0.4f), shape).cssBorder(colors.border, shape).padding(Space.s4),
        firstBasis = 0.dp,
        first = {
            Column {
                NameRow {
                    Icon(Lucide.Puzzle, contentDescription = null, size = 16.dp, tint = colors.mutedForeground)
                    Text(plugin.name, style = GashoTheme.type.sm.medium)
                    Version(plugin.version)
                    genre?.let { Chip(it) }
                }
                plugin.description?.let { Line(it, colors.mutedForeground, Modifier.padding(top = Space.s1)) }
                permissionsText(plugin.permissions)?.let { Line(it, colors.mutedForeground, Modifier.padding(top = Space.s1)) }
                problem?.let { Line(it, GashoTheme.tailwind.amber400, Modifier.padding(top = Space.s1)) }
            }
        },
    ) {
        SmallButton("追加", Lucide.Plus, enabled = problem == null, height = BUTTON_HEIGHT, onClick = onAdd)
    }
}

/**
 * 入れ切りのスイッチ（Web の `Switch`: `h-5 w-9 rounded-full`。入れると `bg-primary` に `bg-primary-foreground` のつまみ、切ると
 * `bg-input` に `bg-foreground` のつまみ。押せないときは半分の濃さ）。[label] は何を入れるか（読み上げ）。
 */
@Composable
internal fun Switch(checked: Boolean, enabled: Boolean, label: String, onChange: (Boolean) -> Unit) {
    val colors = GashoTheme.colors
    val x by animateDpAsState(if (checked) 17.dp else 3.dp, label = "switch")
    Box(
        Modifier
            .width(36.dp)
            .height(20.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(CircleShape)
            .background(if (checked) colors.primary else colors.input)
            .tappable(enabled = enabled, role = Role.Switch) { onChange(!checked) }
            .semantics {
                contentDescription = label
                toggleableState = ToggleableState(checked)
                stateDescription = if (checked) "有効" else "無効"
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = x)
                .size(16.dp)
                .shadow(1.dp, CircleShape)
                .background(if (checked) colors.primaryForeground else colors.foreground, CircleShape),
        )
    }
}

/** 外すボタン（`REMOVE_BUTTON`: 赤いごみ箱だけ。指で押す画面では `size-9`）。 */
@Composable
private fun RemoveButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(Radius.lg))
            .tappable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Lucide.Trash, contentDescription = null, size = 16.dp, tint = GashoTheme.colors.destructive)
    }
}

/** daemon の部分の状態の言葉と色（Web の `STATE`）。 */
private class StateLook(val label: String, val color: Color, val dot: Color)

@Composable
private fun stateLook(state: PluginDaemonState): StateLook? {
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    val muted = colors.mutedForeground
    return when (state) {
        PluginDaemonState.Running -> StateLook("動いている", tw.emerald400, tw.emerald400)
        PluginDaemonState.Stopped -> StateLook("起動中", muted, muted)
        PluginDaemonState.Off -> StateLook("動かさない", muted, muted)
        PluginDaemonState.Old -> StateLook("gasho-daemon が古い", tw.amber400, tw.amber400)
        PluginDaemonState.Failed -> StateLook("失敗", tw.red400, tw.red400)
        PluginDaemonState.Offline -> StateLook("オフライン", muted, muted.copy(alpha = muted.alpha * 0.5f))
        else -> null
    }
}

/** daemon の部分の、working server ごとの状態（Web の `DaemonStates`）。有効なあいだは、どの working server でも動かす。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DaemonStates(info: PluginInfo, machines: List<MachineInfo>) {
    val colors = GashoTheme.colors
    val xs = GashoTheme.type.xs
    if (machines.isEmpty()) {
        Line("working server はまだ登録されていません。", colors.mutedForeground)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s1)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
            Text("working server", style = xs, color = colors.mutedForeground)
            FlowRow(
                Modifier.weight(1f).semantics { contentDescription = "working server ごとの状態" },
                horizontalArrangement = Arrangement.spacedBy(Space.s4),
                verticalArrangement = Arrangement.spacedBy(Space.s1),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                for (m in machines) {
                    val look = info.daemon?.get(m.id)?.let { stateLook(it.state) }
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s1_5), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(look?.dot ?: colors.mutedForeground.copy(alpha = 0.5f), CircleShape))
                        // 長い名前を短く切り、状態は 1 行のまま丸ごと出す。
                        Text(m.name, Modifier.weight(1f, fill = false), style = xs, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        look?.let { Text(it.label, style = xs, color = it.color, maxLines = 1) }
                    }
                }
            }
        }
        for (m in machines) {
            val error = info.daemon?.get(m.id)?.error?.takeIf { it.isNotEmpty() } ?: continue
            Text("${m.name}：$error", Modifier.fillMaxWidth(), style = xs, color = GashoTheme.tailwind.red400)
        }
    }
}
