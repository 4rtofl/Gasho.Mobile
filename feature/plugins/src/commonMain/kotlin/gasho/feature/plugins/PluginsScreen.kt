// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.plugins

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import gasho.core.client.SentResult
import gasho.core.designsystem.pageContent
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Section
import gasho.core.designsystem.component.SmallButton
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.designsystem.semibold
import gasho.core.designsystem.tabularNums
import gasho.core.designsystem.tight
import gasho.core.protocol.CatalogPlugin
import gasho.core.protocol.PluginCatalog
import gasho.core.protocol.PluginCommand
import gasho.core.protocol.PluginInfo
import gasho.core.state.SERVER_TIMEOUT
import gasho.core.state.format.relativeTime
import gasho.core.ui.ConfirmUpdateAll
import gasho.core.ui.ConfirmUpdateAllItem
import gasho.core.ui.LocalTimeZone
import gasho.core.ui.UpdateAllButton
import gasho.core.ui.UpdateAllItem
import gasho.core.ui.rememberNow
import gasho.core.ui.rememberUpdateAll
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

// Web の `apps/web/src/views/plugins.tsx` の写し（Gasho.Web de26cba）。Gasho サーバーに入れたプラグイン（有効と無効のスイッチ、
// daemon の部分の working server ごとの状態、使えない理由）と、GashoPlugins のカタログのプラグイン（ジャンルごと）を出し、
// 追加・更新・外す。変えると、すぐに効く。

/** プラグインの画面の操作。 */
class PluginsActions(
    /** プラグインの操作を送り、[Duration] まで答えを待つ。 */
    val send: suspend (PluginCommand, Duration) -> SentResult,
    /** カタログを読み直してもらう。[refresh] でなければ、10 分より古いときだけ読む。 */
    val requestCatalog: (refresh: Boolean) -> Unit,
    /** プラグインの設定を、端末のブラウザーで Web の設定の画面に開く（アプリはプラグインの設定の部品を出さない）。 */
    val openSettings: (plugin: String) -> Unit,
)

/** 追加と更新は、先にプラグインのファイルを取ってくる（Gasho サーバーは 2 分であきらめる）。 */
private val INSTALL_WAIT = 150_000.milliseconds

@Composable
fun PluginsScreen(ui: PluginsUiState, actions: PluginsActions) {
    val colors = GashoTheme.colors
    var adding by remember { mutableStateOf<CatalogPlugin?>(null) }
    var removing by remember { mutableStateOf<PluginInfo?>(null) }
    var askingAll by remember { mutableStateOf(false) }
    // 開いたとき（開いているあいだにつながったときも）、10 分より古ければカタログを読み直す。
    LaunchedEffect(ui.connected) { if (ui.connected) actions.requestCatalog(false) }
    val all = rememberUpdateAll { item ->
        val version = ui.installed.firstOrNull { it.info.id == item.id }?.update?.version
        val r = actions.send(PluginCommand.PluginUpdate(item.id), INSTALL_WAIT)
        if (r.ok) null else "${version?.let { "$it に" } ?: ""}更新できませんでした。${r.error ?: ""}"
    }
    val catalog = ui.catalog

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).pageContent(768.dp), verticalArrangement = Arrangement.spacedBy(Space.s6)) {
        HeaderRow(gap = Space.s3, left = {
            Column {
                Text("プラグイン", Modifier.semantics { heading() }, style = GashoTheme.type.xl.semibold.tight)
                CatalogStatus(catalog)
            }
        }) {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.s2, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(Space.s2),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                // ボタンは文字の幅より狭くしない（[HeaderRow]）。
                UpdateAllButton(ui.updatable.size, all.progress, enabled = ui.connected, onClick = { askingAll = true }, modifier = Modifier.width(IntrinsicSize.Max))
                // 「すべて更新」と同じく、つながっていないと頼みを送れない（つなぎ直すと、読み直さずに読む）。
                if (catalog != null) {
                    val loading = catalog.loading == true
                    Box(Modifier.width(IntrinsicSize.Max)) {
                        SmallButton("再読み込み", Lucide.RefreshCw, enabled = !loading && ui.connected, spinning = loading, height = 26.dp) {
                            actions.requestCatalog(true)
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
            Heading("入れたもの")
            when {
                // 最初の snapshot の前は、何が入っているかまだ分からない。
                !ui.synced -> Note("読み込み中…")
                ui.installed.isEmpty() -> Note("まだプラグインは入っていません。")
                else -> Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
                    for (p in ui.installed) {
                        key(p.info.id) {
                            InstalledCard(p, ui, actions, all.progress?.item?.id == p.info.id, all.progress != null, all.failures[p.info.id], onUpdated = { all.forget(p.info.id) }) {
                                removing = p.info
                            }
                        }
                    }
                }
            }
        }

        if (catalog != null) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
                Heading("GashoPlugins にあるもの")
                val groups = ui.groups
                when {
                    ui.available.isEmpty() -> Note(
                        when {
                            (catalog.checkedAt ?: 0L) != 0L -> "ほかに入れられるプラグインはありません。"
                            catalog.loading == true -> "一覧を読んでいます…"
                            else -> "一覧をまだ読めていません。"
                        },
                    )
                    groups != null -> Column(verticalArrangement = Arrangement.spacedBy(Space.s5)) {
                        for (g in groups) {
                            Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
                                Text(g.genre?.name ?: "ジャンルなし", Modifier.semantics { heading() }, style = GashoTheme.type.xs.medium, color = colors.mutedForeground)
                                Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
                                    for (p in g.plugins) key(p.id) { CatalogCard(p, g.genre?.name, ui.pluginApi) { adding = p } }
                                }
                            }
                        }
                    }
                    else -> Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
                        for (p in ui.available) key(p.id) { CatalogCard(p, null, ui.pluginApi) { adding = p } }
                    }
                }
            }
        }

        Text(
            buildAnnotatedString {
                append("作っているプラグインは、Gasho サーバーで ")
                withStyle(SpanStyle(fontFamily = GashoTheme.type.mono, fontSize = 0.92.em)) { append("npm run hub:plugin -- add --link <dist フォルダー>") }
                append(" を実行して入れます。ビルドするたびに、画面と gasho-daemon が新しいバージョンに入れ替わります。")
            },
            style = GashoTheme.type.xs,
            color = colors.mutedForeground,
        )
    }

    adding?.let { p ->
        key(p.id) { AddDialog(p, add = { actions.send(PluginCommand.PluginInstall(p.id), INSTALL_WAIT) }, onClose = { adding = null }) }
    }
    removing?.let { info ->
        key(info.id) { RemoveDialog(info, remove = { actions.send(PluginCommand.PluginRemove(info.id), SERVER_TIMEOUT) }, onClose = { removing = null }) }
    }
    if (askingAll) {
        val items = ui.updatable
        ConfirmUpdateAll(
            title = "${items.size} 個のプラグインを更新しますか？",
            items = items.map { p ->
                ConfirmUpdateAllItem(
                    p.info.id,
                    label = { UpdateLabel(p) },
                    detail = permissionsText(p.update?.permissions)?.let { text -> { Text(text, style = GashoTheme.type.xs, color = colors.mutedForeground) } },
                )
            },
            notes = listOf(
                "1つずつ順に、GashoPlugins の新しいバージョンを取ってきて入れ替えます。入れ替えると、開いている画面と gasho-daemon で、すぐに新しいバージョンが動きます。",
                "うまくいかなかったプラグインはそのままにして、残りを続けます。",
                "この画面を離れると、そのとき更新しているプラグインのあとは更新しません。",
            ),
            onClose = { askingAll = false },
            onConfirm = { all.run(items.map { UpdateAllItem(it.info.id, it.info.manifest.name) }) },
        )
    }
}

/** 入れたプラグインのカードと、そのカードの操作の途中と失敗（Web の `PluginCard` の `busy`・`error`）。 */
@Composable
private fun InstalledCard(
    p: InstalledPlugin,
    ui: PluginsUiState,
    actions: PluginsActions,
    updatingAll: Boolean,
    allRunning: Boolean,
    failure: String?,
    onUpdated: () -> Unit,
    onRemove: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    // 答えを待っている操作（"change" か "update"）。
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    fun run(command: PluginCommand, update: Boolean) {
        if (update) onUpdated()
        scope.launch {
            busy = if (update) "update" else "change"
            error = null
            val r = actions.send(command, if (update) INSTALL_WAIT else SERVER_TIMEOUT)
            busy = null
            if (!r.ok) error = r.error ?: if (update) "更新できませんでした。" else "変えられませんでした。"
        }
    }
    val id = p.info.id
    PluginCard(
        p,
        ui.machines,
        // 「すべて更新」が更新しているあいだは、自分の「更新」を押したときと同じ。
        updating = busy == "update" || updatingAll,
        busy = busy == "change",
        updatingAll = allRunning,
        error = error,
        failure = failure,
        onUpdate = { run(PluginCommand.PluginUpdate(id), update = true) },
        onSettings = { actions.openSettings(id) },
        onEnable = { run(PluginCommand.PluginEnable(id, it), update = false) },
        onRemove = onRemove,
    )
}

/** 「すべて更新」のダイアログの 1 行: 名前と「今の版 → 新しい版」。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdateLabel(p: InstalledPlugin) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
        Text(p.info.manifest.name, Modifier.alignByBaseline(), style = GashoTheme.type.sm.medium)
        val from = p.info.manifest.version.takeIf { it.isNotEmpty() }?.let { "$it → " } ?: ""
        Text("$from${p.update?.version.orEmpty()}", Modifier.alignByBaseline(), style = GashoTheme.type.xs.tabularNums, color = GashoTheme.colors.mutedForeground)
    }
}

/** 欄の題（`text-sm font-medium`）。 */
@Composable
private fun Heading(text: String) = Text(text, Modifier.semantics { heading() }, style = GashoTheme.type.sm.medium)

/** 一覧の代わりの文（`rounded-2xl border border-border bg-surface/40 p-4 text-sm text-muted-foreground`）。 */
@Composable
private fun Note(text: String) = Section { Text(text, style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground) }

/** カタログをどのリポジトリから、いつ読んだかと、読めなかった理由（Web の `CatalogStatus`）。 */
@Composable
private fun CatalogStatus(catalog: PluginCatalog?) {
    val colors = GashoTheme.colors
    val now = rememberNow()
    val zone = LocalTimeZone.current
    if (catalog == null) {
        Text("Gasho サーバーに入っているプラグインです。", style = GashoTheme.type.sm, color = colors.mutedForeground)
        return
    }
    val rel = catalog.checkedAt?.takeIf { it != 0L }?.let { relativeTime(it, now, zone) }
    val time = if (rel == "たった今") rel else "${rel}に"
    val error = catalog.error?.takeIf { it.isNotEmpty() }
    // 読めなかったあとに出しているのは、前に読んだ一覧（あれば）。
    val note = when {
        catalog.loading == true -> "（読んでいます…）"
        rel == null -> ""
        error != null -> "（${time}読んだもの）"
        else -> "（${time}確認）"
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s0_5)) {
        Text("${catalog.repo} の一覧$note", style = GashoTheme.type.sm, color = colors.mutedForeground)
        error?.let { Text("一覧を読めませんでした：$it", style = GashoTheme.type.xs, color = GashoTheme.tailwind.red400) }
    }
}

/**
 * 見出しの行（Web の `flex items-start justify-between gap-3` の、左の題と右のボタン）。入らなければ、どちらもそれぞれの幅の
 * 割合で縮める（`flex-shrink: 1`）。右は、いちばん広いボタンの幅（右の最小の幅）より狭くしない。Web はボタンも縮め、
 * 「再読み込み」を「再読み込 / み」と 2 行にする。
 */
@Composable
private fun HeaderRow(gap: Dp, left: @Composable () -> Unit, right: @Composable () -> Unit) {
    Layout(content = {
        Box { left() }
        Box { right() }
    }) { measurables, constraints ->
        val width = constraints.maxWidth
        val g = gap.roundToPx()
        val leftWanted = measurables[0].maxIntrinsicWidth(constraints.maxHeight)
        val rightWanted = measurables[1].maxIntrinsicWidth(constraints.maxHeight)
        val rightMin = measurables[1].minIntrinsicWidth(constraints.maxHeight)
        val over = leftWanted + g + rightWanted - width
        val rightWidth = if (over <= 0) rightWanted else maxOf(rightMin, rightWanted - over * rightWanted / maxOf(1, leftWanted + rightWanted))
        val r = measurables[1].measure(Constraints(maxWidth = rightWidth.coerceAtMost(width)))
        val l = measurables[0].measure(Constraints(maxWidth = (width - g - r.width).coerceAtLeast(0)))
        layout(width, maxOf(l.height, r.height)) {
            l.place(0, 0)
            r.place(width - r.width, 0)
        }
    }
}
