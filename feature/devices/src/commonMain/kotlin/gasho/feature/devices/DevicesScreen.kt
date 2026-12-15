// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.devices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import gasho.core.client.HubApi
import gasho.core.client.SentResult
import gasho.core.client.apiErrorText
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Badge
import gasho.core.designsystem.component.BadgeTone
import gasho.core.designsystem.component.BulletItem
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ConfirmDialog
import gasho.core.designsystem.component.DataTable
import gasho.core.designsystem.component.DataTableColumn
import gasho.core.designsystem.component.DataTableSort
import gasho.core.designsystem.component.DataTableText
import gasho.core.designsystem.component.DataTableWidth
import gasho.core.designsystem.component.ErrorText
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.PromptDialog
import gasho.core.designsystem.component.Section
import gasho.core.designsystem.component.SectionTitle
import gasho.core.designsystem.component.SmallButton
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.WrapAlign
import gasho.core.designsystem.component.WrapBetween
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.pageContent
import gasho.core.designsystem.relaxed
import gasho.core.designsystem.semibold
import gasho.core.designsystem.tight
import gasho.core.protocol.DeviceInfo
import gasho.core.protocol.DeviceKind
import gasho.core.protocol.LatestVersions
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.PairingCode
import gasho.core.protocol.SenjuPolicy
import gasho.core.protocol.ServerInfo
import gasho.core.client.SENJU
import gasho.core.state.betaEnabled
import gasho.core.state.AppState
import gasho.core.state.format.relativeTime
import gasho.core.state.worktree.UpdateOutcome
import gasho.core.ui.LocalTimeZone
import gasho.core.ui.rememberNow
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

// Web の `apps/web/src/views/devices.tsx` の写し（Gasho.Web de26cba）。

/** 端末の画面が読む、Gasho サーバーとつないで知っていること。 */
data class DevicesUiState(
    val machines: List<MachineInfo>,
    val latest: LatestVersions?,
    val server: ServerInfo?,
    val connected: Boolean,
    /** 最初の `snapshot` が届いたか（届くまでは、working server が無いのかまだ分からない）。 */
    val synced: Boolean,
    /** 登録した Gasho サーバーのアドレス（Web の `location.origin`）。working server を登録するコマンドに入れる。 */
    val origin: String,
    /** 「Senju」の節に出す Senju。Beta 機能 senju が Off のときは null（節を出さない）。 */
    val senju: List<SenjuCardUi>? = null,
)

fun devicesUiState(state: AppState): DevicesUiState = DevicesUiState(
    machines = state.machines,
    latest = state.latest,
    server = state.server,
    connected = state.connected,
    synced = state.synced,
    origin = state.hub?.toString().orEmpty(),
    senju = if (state.betaEnabled(SENJU)) senjuCards(state.senju, state.machines) else null,
)

/** 端末の画面の操作。 */
class DevicesActions(
    /** 今の登録で呼ぶ、Gasho サーバーの `/api/…`。つながらないときと答えを読めないときは例外を出す。 */
    val api: suspend () -> HubApi,
    /** この端末の登録を取り消して、登録の画面に戻る。取り消せなければ、画面に出す言葉を返す。 */
    val unregister: suspend () -> String?,
    /** 公開されている最新の版を、Gasho サーバーに今調べてもらう。 */
    val checkLatest: () -> Unit,
    /** working server の gasho-daemon を、その版に更新する（`daemon.update`）。 */
    val updateDaemon: suspend (machine: String, version: String) -> SentResult,
    /** Gasho サーバーを、その版に更新する（`hub.update`）。 */
    val updateServer: suspend (version: String) -> SentResult,
    /** 「すべて更新」が始めた更新を、終わるまで待つ。10 分たっても終わらなければ null。 */
    val awaitDaemonUpdate: suspend (machine: String, version: String, failedBefore: Long?) -> UpdateOutcome?,
    /** Senju の端末の設定を変える（`senju.policy.set`）。 */
    val setSenjuPolicy: suspend (device: String, policy: SenjuPolicy) -> SentResult = { _, _ -> SentResult.notConnected },
)

/** 端末の種類の言葉（Web の `KIND_LABEL`）。 */
private fun kindLabel(kind: DeviceKind): String = when (kind) {
    DeviceKind.Browser -> "ブラウザ"
    DeviceKind.Machine -> "working server"
    DeviceKind.Senju -> "Senju"
    else -> kind.value
}

/**
 * 端末の画面（Web の `DevicesView`）: 登録した端末と working server の一覧、登録コード、Gasho サーバーと gasho-daemon の更新。
 * 一覧は、開いたとき、working server が増えたり減ったりしたとき、Gasho サーバーにつなぎ直したときに読む。[openUpdates] なら
 * （設定の画面の版から開いた）、更新の欄が上に来るまでスクロールする。
 */
@Composable
fun DevicesScreen(ui: DevicesUiState, actions: DevicesActions, openUpdates: Boolean = false) {
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    val now = rememberNow()
    val zone = LocalTimeZone.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    // 一度も読めていないあいだは null（読む前と、読めなかったときは「ありません」と言わない）。
    var devices by remember { mutableStateOf<List<DeviceInfo>?>(null) }
    var code by remember { mutableStateOf<PairingCode?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<DeviceInfo?>(null) }
    var revoking by remember { mutableStateOf<DeviceInfo?>(null) }
    var updatesTop by remember { mutableStateOf<Int?>(null) }

    suspend fun reload() {
        try {
            devices = actions.api().listDevices()
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = apiErrorText(e)
        }
    }

    fun act(call: suspend (HubApi) -> Unit) {
        scope.launch {
            try {
                call(actions.api())
                reload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = apiErrorText(e)
            }
        }
    }

    LaunchedEffect(ui.machines.size, ui.connected) { reload() }
    LaunchedEffect(openUpdates, updatesTop) {
        val top = updatesTop
        // 欄の上を、画面の上から 16dp（`scroll-mt-4`。ページの上の余白と同じ）に置く。
        if (openUpdates && top != null) scroll.scrollTo(top)
    }

    val online = remember(ui.machines) { ui.machines.filter { it.connected }.map { it.id }.toSet() }
    val columns = remember(now, zone, online) {
        listOf(
            DataTableColumn<DeviceInfo>("name", "名前", value = { it.name }, primary = true, width = DataTableWidth.Share(2f), cell = { d -> NameCell(d) }),
            DataTableColumn("kind", "種類", value = { kindLabel(it.kind) }, width = DataTableWidth.Fixed(140.dp), cell = { d -> KindCell(d, d.id in online) }),
            DataTableColumn(
                "createdAt",
                "登録",
                value = { it.createdAt },
                text = { relativeTime(it.createdAt, now, zone) },
                width = DataTableWidth.Fixed(110.dp),
                alignEnd = true,
            ),
            DataTableColumn(
                "lastSeenAt",
                "最後の接続",
                value = { it.lastSeenAt ?: 0L },
                text = { relativeTime(it.lastSeenAt, now, zone) },
                width = DataTableWidth.Fixed(110.dp),
                alignEnd = true,
            ),
            DataTableColumn(
                "actions",
                "",
                value = { null },
                sortable = false,
                width = DataTableWidth.Fixed(210.dp),
                alignEnd = true,
                cell = { d ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s2, Alignment.End)) {
                        TableButton("名前を変更", border = colors.border, color = colors.foreground) { renaming = d }
                        TableButton("取り消す", border = tw.red500.copy(alpha = 0.4f), color = tw.red400) { revoking = d }
                    }
                },
            ),
        )
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).pageContent(1024.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s6),
    ) {
        WrapBetween(gapX = Space.s3, gapY = Space.s3, align = WrapAlign.Bottom, first = {
            Column {
                Text("端末", Modifier.semantics { heading() }, style = GashoTheme.type.xl.semibold.tight)
                Text("Gasho サーバーに登録したブラウザと working server です。", style = GashoTheme.type.sm, color = colors.mutedForeground)
            }
        }) {
            SmallButton("更新", Lucide.RefreshCw) { scope.launch { reload() } }
        }

        Section {
            WrapBetween(gapX = Space.s3, gapY = Space.s3, align = WrapAlign.Center, first = {
                Column {
                    SectionTitle(Lucide.KeyRound, "登録コード")
                    Text("新しいブラウザや working server を登録するときに使います。10分間有効で、1回だけ使えます。", style = GashoTheme.type.xs, color = colors.mutedForeground)
                }
            }) {
                Button(
                    if (code != null) "新しいコードを発行" else "コードを発行",
                    onClick = {
                        scope.launch {
                            try {
                                code = actions.api().createPairingCode()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = apiErrorText(e)
                            }
                        }
                    },
                    height = 32.dp,
                    paddingX = Space.s3,
                )
            }
            code?.let { CodePanel(it, ui.origin) }
        }

        DaemonUpdates(ui, actions, Modifier.onPlaced { updatesTop = it.positionInParent().y.toInt() })

        ui.senju?.let { SenjuSection(it, ui.connected, actions.setSenjuPolicy) }

        error?.let { ErrorText(it) }

        val shown = devices
        if (shown != null) {
            DataTable(
                rows = shown,
                columns = columns,
                rowKey = { it.id },
                label = "登録済みの端末",
                defaultSort = DataTableSort("createdAt", ascending = true),
                emptyState = { Text("登録済みの端末はありません。", style = GashoTheme.type.sm, color = tw.neutral500) },
            )
        } else if (error == null) {
            Text("読み込み中…", style = GashoTheme.type.sm, color = tw.neutral500)
        }
    }

    renaming?.let { d ->
        PromptDialog("新しい名前", d.name, onConfirm = { typed ->
            renaming = null
            val name = typed.trim()
            if (name.isNotEmpty() && name != d.name) act { it.renameDevice(d.id, name) }
        }, onDismiss = { renaming = null })
    }
    revoking?.let { d ->
        val what = if (d.current == true) "この端末" else "「${d.name}」"
        ConfirmDialog("${what}の登録を取り消しますか？取り消すと、もう一度登録するまで使えません。", onConfirm = {
            revoking = null
            if (d.current == true) {
                scope.launch { actions.unregister()?.let { error = it } }
            } else {
                act { it.revokeDevice(d.id) }
            }
        }, onDismiss = { revoking = null })
    }
}

/** 発行した登録コードと、残りの時間（1 秒ごとに数える）と、ブラウザと working server での使い方（Web の `CodePanel`）。 */
@Composable
private fun CodePanel(code: PairingCode, origin: String) {
    val colors = GashoTheme.colors
    val now = rememberNow(1_000)
    val left = maxOf(0L, ((code.expiresAt - now) / 1000.0).roundToLong())
    val command = "node apps/daemon/src/cli.ts register --server $origin --code ${code.code}"
    val shape = RoundedCornerShape(Radius.xl)
    Column(
        Modifier.fillMaxWidth().background(colors.background, shape).cssBorder(colors.border, shape).padding(Space.s4),
        verticalArrangement = Arrangement.spacedBy(Space.s3),
    ) {
        // スマホでは、コードも残りの時間も途中で折り返さず、残りの時間をコードの下へ送る。
        WrapBetween(gapX = Space.s3, gapY = Space.s1, align = WrapAlign.Baseline, first = {
            Text(
                code.code,
                // `font-mono text-3xl tracking-[0.2em]`
                style = GashoTheme.type.base.copy(fontFamily = GashoTheme.type.mono, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = 0.2.em),
                maxLines = 1,
                overflow = TextOverflow.Visible,
            )
        }) {
            Text(
                if (left > 0) "あと ${left / 60} 分 ${left % 60} 秒" else "期限切れ",
                style = GashoTheme.type.xs,
                color = if (left > 0) colors.mutedForeground else GashoTheme.tailwind.red400,
                maxLines = 1,
            )
        }
        val item = GashoTheme.type.xs.relaxed
        Column(verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
            BulletItem(item, colors.mutedForeground) {
                Text("ブラウザ：新しい端末で Gasho を開き、このコードを入力する", style = item, color = colors.mutedForeground)
            }
            BulletItem(item, colors.mutedForeground) {
                Column {
                    Text("working server：そのマシンの Gasho のフォルダで次を実行する", style = item, color = colors.mutedForeground)
                    CommandLine(command, background = colors.surface, lineHeight = 1.625f, modifier = Modifier.padding(top = Space.s1))
                }
            }
        }
    }
}

/** 名前の欄: 種類の絵（working server は `Monitor`、ほかは `Laptop`）と名前と、この端末なら「この端末」の札。 */
@Composable
private fun NameCell(d: DeviceInfo) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
        Icon(when (d.kind) { DeviceKind.Machine -> Lucide.Monitor; DeviceKind.Senju -> Lucide.MonitorSmartphone; else -> Lucide.Laptop }, contentDescription = null, size = 16.dp, tint = GashoTheme.tailwind.neutral500)
        Text(d.name, Modifier.weight(1f, fill = false), style = DataTableText.primary, color = DataTableText.primary.color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (d.current == true) Badge("この端末", tone = BadgeTone.Success)
    }
}

/** 種類の欄: working server はつながっているかの札、ほかは「ブラウザ」。 */
@Composable
private fun KindCell(d: DeviceInfo, online: Boolean) {
    if (d.kind == DeviceKind.Machine) {
        Badge(if (online) "接続中" else "未接続", tone = if (online) BadgeTone.Success else BadgeTone.Neutral, dot = true)
    } else {
        Text(kindLabel(d.kind), style = GashoTheme.type.xs, color = GashoTheme.tailwind.neutral400)
    }
}
