// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.devices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.BorderedList
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Dialog
import gasho.core.designsystem.component.DialogButtons
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.Section
import gasho.core.designsystem.component.SectionTitle
import gasho.core.designsystem.component.SmallButton
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.WrapAlign
import gasho.core.designsystem.component.WrapBetween
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.protocol.AgentInfo
import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentStatus
import gasho.core.protocol.DaemonUpdateStep
import gasho.core.protocol.HubUpdateStep
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.ServerInfo
import gasho.core.protocol.UpdateFailure
import gasho.core.protocol.UpdateRollback
import gasho.core.state.format.relativeTime
import gasho.core.state.worktree.CODEX_CHECKED_VERSION
import gasho.core.state.worktree.HUB_INSTALL_COMMAND
import gasho.core.state.worktree.INSTALL_COMMAND
import gasho.core.state.worktree.RESTART_SLOW_MS
import gasho.core.state.worktree.agentLoginCommand
import gasho.core.state.worktree.agentName
import gasho.core.state.worktree.agentStatusLabel
import gasho.core.state.worktree.antigravityMissing
import gasho.core.state.worktree.changesUrl
import gasho.core.state.worktree.codexOutdated
import gasho.core.state.worktree.compareVersions
import gasho.core.state.worktree.hubChangesUrl
import gasho.core.state.worktree.hubNewerPublished
import gasho.core.state.worktree.hubStepLabel
import gasho.core.state.worktree.hubUpdateTo
import gasho.core.state.worktree.newerPublished
import gasho.core.state.worktree.pendingWork
import gasho.core.state.worktree.stepLabel
import gasho.core.state.worktree.trialLabel
import gasho.core.state.worktree.trialLength
import gasho.core.state.worktree.updateTo
import gasho.core.state.worktree.updateToTell
import gasho.core.ui.ConfirmUpdateAll
import gasho.core.ui.ConfirmUpdateAllItem
import gasho.core.ui.LocalTimeZone
import gasho.core.ui.UpdateAllButton
import gasho.core.ui.UpdateAllItem
import gasho.core.ui.rememberNow
import gasho.core.ui.rememberUpdateAll
import kotlinx.coroutines.launch

// Web の `apps/web/src/components/daemon-updates.tsx` の写し（Gasho.Web de26cba）。端末の画面の更新の欄: Gasho サーバー自身の版
// （`hub.update`。その行を先に）と、working server ごとの gasho-daemon（`daemon.update`）、公開されている最新の版、それぞれの更新が
// すること、動いているあいだの段、ここから更新できない理由。

/** Gasho サーバーを起動し直してから、行がログを見るよう勧めるまでの時間。 */
private const val SERVER_RESTART_SLOW_MS = 2 * 60_000L

/** 「更新しました」と出すために、この画面で更新を始めた版を覚えるときの、Gasho サーバーの鍵（working server は id）。 */
private const val SERVER_KEY = ""

/**
 * 更新の欄（Web の `DaemonUpdates`）。この画面で始めた更新は、その版で動き出したら「更新しました」と出す（画面を離れると忘れる）。
 * 「すべて更新」は、今更新できる gasho-daemon（ドロワーの札が数えるもの）を、1 台ずつ、更新が終わるのを待って更新する。
 * Gasho サーバーは含めない（起動し直すと、この画面のつながりが切れるため）。
 */
@Composable
internal fun DaemonUpdates(ui: DevicesUiState, actions: DevicesActions, modifier: Modifier = Modifier) {
    val colors = GashoTheme.colors
    val now = rememberNow(5_000)
    val zone = LocalTimeZone.current
    val current by rememberUpdatedState(ui)
    var asking by remember { mutableStateOf<Pair<MachineInfo, String>?>(null) }
    var askingServer by remember { mutableStateOf<String?>(null) }
    var askingAll by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val latest = ui.latest
    val updatable = ui.machines.filter { updateToTell(it, latest) != null }
    val all = rememberUpdateAll { item ->
        val m = current.machines.find { it.id == item.id }
        val to = m?.let { updateTo(it, current.latest) }
        // そのあいだに更新されたか、無くなった。
        if (m == null || to == null) return@rememberUpdateAll null
        val failedBefore = m.update?.failed?.at
        val r = actions.updateDaemon(item.id, to)
        if (!r.ok) return@rememberUpdateAll "$to への更新を始められませんでした。${r.error.orEmpty()}"
        started = started + (item.id to to)
        // 失敗したときは、行が自分の失敗として理由を出す。
        if (actions.awaitDaemonUpdate(item.id, to, failedBefore) == null) "$to への更新が10分たっても終わらないので、待たずに次の working server に進みました。" else null
    }

    Section(modifier) {
        WrapBetween(gapX = Space.s3, gapY = Space.s3, align = WrapAlign.Center, first = {
            Column {
                SectionTitle(Lucide.CircleArrowUp, "Gasho サーバーと gasho-daemon の更新")
                val hub = latest?.hub?.takeIf { it.isNotEmpty() }
                val daemon = latest?.daemon?.takeIf { it.isNotEmpty() }
                val said = when {
                    latest == null -> "この Gasho サーバーは、公開されている最新のバージョンを調べていません。"
                    latest.checking == true && daemon == null && hub == null -> "公開されている最新のバージョンを調べています…"
                    daemon != null || hub != null -> {
                        val names = listOfNotNull(hub?.let { "Gasho サーバー $it" }, daemon?.let { "gasho-daemon $it" }).joinToString("・")
                        "公開されている最新のバージョン：$names（${relativeTime(latest.checkedAt, now, zone)}に調べました）"
                    }
                    else -> "公開されている最新のバージョンは、まだわかりません。"
                }
                Text(said, style = GashoTheme.type.xs, color = colors.mutedForeground)
                latest?.error?.takeIf { it.isNotEmpty() }?.let { Note(it, GashoTheme.tailwind.red400) }
                latest?.hubError?.takeIf { it.isNotEmpty() }?.let { Note(it, colors.mutedForeground) }
            }
        }) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
                UpdateAllButton(updatable.size, all.progress, enabled = ui.connected, onClick = { askingAll = true })
                if (latest != null) {
                    val checking = latest.checking == true
                    SmallButton("今すぐ調べる", Lucide.RefreshCw, enabled = ui.connected && !checking, spinning = checking, onClick = actions.checkLatest)
                }
            }
        }

        Rows(listOf(Unit)) {
            ServerRow(
                ui,
                now,
                updated = started[SERVER_KEY] != null && started[SERVER_KEY] == ui.server?.version,
                onUpdate = { askingServer = it },
            )
        }

        if (ui.machines.isEmpty()) {
            // Gasho サーバーの最初の snapshot の前は、まだ working server を知らない。
            Text(if (ui.synced) "登録された working server はありません。" else "読み込み中…", style = GashoTheme.type.sm, color = colors.mutedForeground)
        } else {
            Rows(ui.machines) { m ->
                MachineRow(
                    m,
                    ui,
                    now,
                    updated = started[m.id] != null && started[m.id] == m.daemonVersion,
                    updatingAll = all.progress != null,
                    failure = all.failures[m.id],
                    onUpdate = { asking = m to it },
                )
            }
        }
    }

    val server = ui.server
    val serverVersion = askingServer
    if (serverVersion != null && server != null) {
        ConfirmServerUpdate(server, serverVersion, actions, onClose = { askingServer = null }, onStarted = { started = started + (SERVER_KEY to serverVersion) })
    }
    asking?.let { (machine, version) ->
        ConfirmUpdate(machine, version, actions, onClose = { asking = null }, onStarted = {
            started = started + (machine.id to version)
            all.forget(machine.id)
        })
    }
    if (askingAll) {
        ConfirmUpdateAllDaemons(
            updatable,
            ui,
            serverToo = ui.connected && hubUpdateTo(ui.server, latest) != null,
            onClose = { askingAll = false },
            onConfirm = { all.run(updatable.map { UpdateAllItem(it.id, it.name) }) },
        )
    }
}

/** 行の一覧（`divide-y divide-border rounded-xl border border-border bg-background`）。 */
@Composable
private fun <T> Rows(items: List<T>, row: @Composable (T) -> Unit) {
    BorderedList(items, Modifier.background(GashoTheme.colors.background, RoundedCornerShape(Radius.xl))) { row(it) }
}

/** 行の下に足す 1 文（`mt-1 text-xs`）。 */
@Composable
private fun Note(text: String, color: Color) {
    Text(text, Modifier.padding(top = Space.s1), style = GashoTheme.type.xs, color = color)
}

/** 動いている更新の段（`flex items-center gap-1.5 text-xs text-foreground/80`、回る輪は `size-3.5`）。 */
@Composable
private fun Running(text: String) {
    val color = GashoTheme.colors.foreground.copy(alpha = 0.8f)
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s1_5), verticalAlignment = Alignment.CenterVertically) {
        Spinner(14.dp, color)
        Text(text, style = GashoTheme.type.xs, color = color)
    }
}

/**
 * 1 行（`flex flex-wrap items-start justify-between gap-3 p-3`）: 名前と版（`flex flex-wrap items-baseline gap-x-2 text-sm`）と、
 * その下の文と、右のボタン。名前と文の幅が 10rem より狭くなるなら、ボタンを下の段へ送る。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpdateRow(name: String, version: String, buttons: (@Composable () -> Unit)?, body: @Composable () -> Unit) {
    val colors = GashoTheme.colors
    val info: @Composable () -> Unit = {
        Column {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                Text(name, Modifier.alignByBaseline(), style = GashoTheme.type.sm.medium)
                Text(version, Modifier.alignByBaseline(), style = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono), color = colors.mutedForeground)
            }
            Column(Modifier.padding(top = Space.s0_5)) { body() }
        }
    }
    val padded = Modifier.padding(Space.s3)
    if (buttons == null) {
        Column(padded) { info() }
    } else {
        WrapBetween(gapX = Space.s3, gapY = Space.s3, align = WrapAlign.Top, modifier = padded, firstBasis = 160.dp, first = info) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) { buttons() }
        }
    }
}

/** 「戻す」と「更新」のボタン。どちらも無ければ null。 */
private fun updateButtons(previous: String?, to: String?, enabled: Boolean, onUpdate: (String) -> Unit): (@Composable () -> Unit)? {
    if (previous == null && to == null) return null
    return {
        if (previous != null) SmallButton("$previous に戻す", Lucide.RotateCcw, enabled = enabled) { onUpdate(previous) }
        if (to != null) SmallPrimaryButton("$to に更新", enabled = enabled) { onUpdate(to) }
    }
}

/** 行の版の文（「最新のバージョンです。」など）。この画面で更新して、その版で動いていれば緑で「更新しました」。 */
@Composable
private fun VersionLine(updatedTo: String?, to: String?, latest: String?) {
    val text = when {
        updatedTo != null -> "$updatedTo に更新しました。"
        to != null -> "$to に更新できます。"
        !latest.isNullOrEmpty() -> "最新のバージョンです。"
        else -> return
    }
    Text(text, style = GashoTheme.type.xs, color = if (updatedTo != null) GashoTheme.tailwind.emerald500 else GashoTheme.colors.mutedForeground)
}

/** 更新できない理由と、更新できるようにするコマンド（`!canUpdate`）。 */
@Composable
private fun CannotUpdate(published: String?, reason: String?, command: String?) {
    val colors = GashoTheme.colors
    if (published != null) Text("$published が公開されています。", style = GashoTheme.type.xs, color = colors.foreground.copy(alpha = 0.8f))
    Text(reason ?: "Gasho からは更新できません。", style = GashoTheme.type.xs, color = colors.mutedForeground)
    if (command != null) CommandLine(command, background = colors.background, lineHeight = 1.5f, modifier = Modifier.padding(top = Space.s1_5))
}

/** ひとりでに戻した更新と、失敗した更新（`mt-1 text-xs`）。 */
@Composable
private fun Outcomes(rolledBack: UpdateRollback?, failed: UpdateFailure?, now: Long) {
    val zone = LocalTimeZone.current
    if (rolledBack != null) {
        Note("${rolledBack.from} がうまく起動しなかったので、${rolledBack.to} に自動で戻しました（${relativeTime(rolledBack.at, now, zone)}）。${rolledBack.error.orEmpty()}", GashoTheme.tailwind.amber500)
    }
    if (failed != null) {
        Note("${failed.version} への更新に失敗しました（${relativeTime(failed.at, now, zone)}）。何も変えていません。${failed.error}", GashoTheme.tailwind.red400)
    }
}

/** working server の行（Web の `MachineRow`）。 */
@Composable
private fun MachineRow(
    m: MachineInfo,
    ui: DevicesUiState,
    now: Long,
    updated: Boolean,
    updatingAll: Boolean,
    failure: String?,
    onUpdate: (String) -> Unit,
) {
    val colors = GashoTheme.colors
    val zone = LocalTimeZone.current
    val latest = ui.latest
    val u = m.update
    val progress = u?.progress
    val to = updateTo(m, latest)
    // 前の版。最新から戻したあとは、「更新」がもうそれを出している。
    val previous = u?.previous?.takeIf {
        it.isNotEmpty() && m.connected && u.canUpdate && (progress == null || progress.step == DaemonUpdateStep.Trial) && it != to
    }
    UpdateRow(m.name, m.daemonVersion?.let { "gasho-daemon $it" } ?: "バージョンは不明", updateButtons(previous, to, enabled = !updatingAll, onUpdate)) {
        when {
            progress != null && progress.step == DaemonUpdateStep.Trial && m.connected -> Running(trialLabel(u?.trialMs))
            progress != null && (m.connected || progress.step == DaemonUpdateStep.Restart) -> {
                Running("${progress.version} に更新しています：${stepLabel(progress.step)}")
                if (!m.connected && now - progress.at > RESTART_SLOW_MS) {
                    Note(
                        "動かし直してから2分以上たっても、つながりません。working server のログを見てください（Ubuntu：journalctl --user -u gasho-daemon、Mac：~/Library/Logs/gasho-daemon.log）。",
                        GashoTheme.tailwind.amber500,
                    )
                }
            }
            !m.connected -> Text("オフライン・最後の接続 ${relativeTime(m.lastSeen, now, zone)}", style = GashoTheme.type.xs, color = colors.mutedForeground)
            // Gasho からの更新より前の gasho-daemon は、更新について何も言わない。
            u == null -> {
                Text(
                    "このバージョンの gasho-daemon は、Gasho からは更新できません。working server でこのコマンドを一度実行すると、最新のバージョンになり、これからは Gasho から更新できます。",
                    style = GashoTheme.type.xs,
                    color = colors.mutedForeground,
                )
                CommandLine(INSTALL_COMMAND, background = colors.background, lineHeight = 1.5f, modifier = Modifier.padding(top = Space.s1_5))
            }
            !u.canUpdate -> CannotUpdate(latest?.daemon?.takeIf { newerPublished(m, latest) }, u.reason, u.command)
            else -> VersionLine(m.daemonVersion.takeIf { updated }, to, latest?.daemon)
        }
        if (m.connected) {
            m.agent(AgentKind.Claude)?.let { AgentState(AgentKind.Claude, it) }
            m.agent(AgentKind.Codex)?.let { AgentState(AgentKind.Codex, it) }
            m.agent(AgentKind.Antigravity)?.let { AgentState(AgentKind.Antigravity, it) }
            if (antigravityMissing(m)) AntigravityMissing()
            Outcomes(u?.rolledBack, u?.failed?.takeIf { progress == null || progress.step == DaemonUpdateStep.Trial }, now)
        }
        failure?.let { Note(it, GashoTheme.tailwind.red400) }
    }
}

/** working server のエージェント: 版と、使えるか。使えないときにすること（Web の `AgentState`）。 */
@Composable
private fun AgentState(agent: AgentKind, info: AgentInfo) {
    val colors = GashoTheme.colors
    val name = agentName(agent)
    Column(Modifier.padding(top = Space.s1)) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontFamily = GashoTheme.type.mono)) { append(info.version?.let { "$name $it" } ?: name) }
                append("：")
                append(agentStatusLabel(info.status))
            },
            style = GashoTheme.type.xs,
            color = colors.mutedForeground,
        )
        if (info.status == AgentStatus.LoginRequired) {
            Note("working server でこのコマンドを実行して、ログインしてください。", colors.mutedForeground)
            CommandLine(agentLoginCommand(agent), background = colors.background, lineHeight = 1.5f, modifier = Modifier.padding(top = Space.s1_5))
        }
        if (agent == AgentKind.Codex && codexOutdated(info)) {
            Note("Gasho で確かめた版（$CODEX_CHECKED_VERSION）より古いバージョンです。", GashoTheme.tailwind.amber500)
        }
    }
}

/** Antigravity を知る gasho-daemon で、agy が見つからないこと（Web の `AgentState` の agy が無いときと同じ文）。 */
@Composable
private fun AntigravityMissing() {
    val colors = GashoTheme.colors
    Column(Modifier.padding(top = Space.s1)) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontFamily = GashoTheme.type.mono)) { append(agentName(AgentKind.Antigravity)) }
                append("：agy が見つかりません")
            },
            style = GashoTheme.type.xs,
            color = colors.mutedForeground,
        )
        Note("Antigravity CLI（agy）を入れ、gasho-daemon から agy を実行できるようにすると使えます。", colors.mutedForeground)
    }
}

/** Gasho サーバー自身の行（Web の `ServerRow`）: 版と、更新と確かめるあいだ、ひとりでに戻したこと、更新できない理由。 */
@Composable
private fun ServerRow(ui: DevicesUiState, now: Long, updated: Boolean, onUpdate: (String) -> Unit) {
    val colors = GashoTheme.colors
    val server = ui.server
    val connected = ui.connected
    val latest = ui.latest
    val u = server?.update
    val progress = u?.progress
    val to = if (connected) hubUpdateTo(server, latest) else null
    val previous = u?.previous?.takeIf {
        it.isNotEmpty() && connected && u.canUpdate && (progress == null || progress.step == HubUpdateStep.Trial) && it != to
    }
    UpdateRow("Gasho サーバー", server?.let { "gasho-hub ${it.version}" } ?: "バージョンは不明", updateButtons(previous, to, enabled = true, onUpdate)) {
        when {
            progress != null && progress.step == HubUpdateStep.Trial && connected -> Running(hubStepLabel(HubUpdateStep.Trial))
            progress != null && (connected || progress.step == HubUpdateStep.Restart) -> {
                Running("${progress.version} に更新しています：${hubStepLabel(progress.step)}")
                if (!connected && now - progress.at > SERVER_RESTART_SLOW_MS) {
                    Note(
                        "起動し直してから2分以上たっても、つながりません。Gasho サーバーのマシンでログを見てください（Ubuntu：journalctl --user -u gasho-hub、Mac：~/Library/Logs/gasho-hub.log）。",
                        GashoTheme.tailwind.amber500,
                    )
                }
            }
            !connected -> Text("Gasho サーバーにつながっていません。", style = GashoTheme.type.xs, color = colors.mutedForeground)
            // Gasho からの更新より前の Gasho サーバーは、自分について何も言わない。
            server == null -> {
                Text(
                    "このバージョンの Gasho サーバーは、Gasho からは更新できません。Gasho サーバーのマシンでこのコマンドを一度実行すると、これからは Gasho から更新できます。",
                    style = GashoTheme.type.xs,
                    color = colors.mutedForeground,
                )
                CommandLine(HUB_INSTALL_COMMAND, background = colors.background, lineHeight = 1.5f, modifier = Modifier.padding(top = Space.s1_5))
            }
            !server.update.canUpdate -> CannotUpdate(latest?.hub?.takeIf { hubNewerPublished(server, latest) }, server.update.reason, server.update.command)
            else -> VersionLine(server.version.takeIf { updated }, to, latest?.hub)
        }
        if (connected) Outcomes(u?.rolledBack, u?.failed?.takeIf { progress == null || progress.step == HubUpdateStep.Trial }, now)
    }
}

/** ダイアログの説明の行（`mt-2 space-y-1.5 text-sm text-muted-foreground`）と、変更のページへのリンク。 */
@Composable
private fun DialogLines(lines: List<String>, changes: String?, changesUrl: String?) {
    val colors = GashoTheme.colors
    Column(Modifier.padding(top = Space.s2), verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
        for (line in lines) Text(line, style = GashoTheme.type.sm, color = colors.mutedForeground)
        if (changes != null && changesUrl != null) ChangesLink(changes, changesUrl, GashoTheme.type.sm)
    }
}

/** 変更のページ（GitHub）を開くリンク（`inline-flex items-center gap-1 text-foreground`、絵は `size-3.5`）。 */
@Composable
private fun ChangesLink(text: String, url: String, style: TextStyle) {
    val uri = LocalUriHandler.current
    Row(
        Modifier.tappable(role = Role.Button, widenTouch = false) { uri.openUri(url) },
        horizontalArrangement = Arrangement.spacedBy(Space.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = style)
        Icon(Lucide.ExternalLink, contentDescription = null, size = 14.dp, tint = GashoTheme.colors.foreground)
    }
}

/** 更新を始めるダイアログの下（失敗した理由と、キャンセル・始めるボタン）。答えを待つあいだは押せない。 */
@Composable
private fun StartButtons(error: String?, busy: Boolean, back: Boolean, onClose: () -> Unit, onStart: () -> Unit) {
    if (error != null) Text(error, Modifier.padding(top = Space.s3), style = GashoTheme.type.sm, color = GashoTheme.tailwind.red400)
    DialogButtons {
        Button("キャンセル", onClick = onClose, kind = ButtonKind.Secondary, enabled = !busy)
        Button(if (busy) "始めています…" else if (back) "戻す" else "更新する", onClick = onStart, enabled = !busy)
    }
}

/** working server の gasho-daemon を更新するか、戻すかを聞く（Web の `ConfirmUpdate`）。 */
@Composable
private fun ConfirmUpdate(machine: MachineInfo, version: String, actions: DevicesActions, onClose: () -> Unit, onStarted: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val from = machine.daemonVersion
    val back = from != null && compareVersions(version, from) < 0
    val installed = machine.update?.installed?.contains(version) == true
    val work = pendingWork(machine)
    val trialMs = machine.update?.trialMs
    val lines = listOfNotNull(
        if (installed) {
            "入っている $version に切り替えて、gasho-daemon を動かし直します。"
        } else {
            "$version を取り込み、起動できることを確かめてから切り替えて、gasho-daemon を動かし直します。うまくいかなかったときは、何も変えません。"
        },
        "セッションは止まりません。動かし直すあいだ（10秒ほど）は、この working server の様子が届きません。",
        // 動いている版より古い版は、ひとりでに戻らないことがある。
        if (trialMs != null && !back) "新しいバージョンがうまく起動しなかったとき（${trialLength(trialMs)}のうちに止まったとき）は、自動で前のバージョンに戻します。" else null,
        if (work.inputs > 0) "送るのを待っている入力が ${work.inputs} 件あります。送り終えてから切り替えます。5分たっても残っているときは、更新をやめます。" else null,
        if (work.requests > 0) "権限の確認を待っているものが ${work.requests} 件あります。動かし直したあとは Gasho から答えられなくなるので、端末か公式アプリで答えてください。" else null,
    )
    Dialog(
        title = "「${machine.name}」の gasho-daemon を $version に${if (back) "戻しますか" else "更新しますか"}？",
        onDismissRequest = onClose,
        canDismiss = !busy,
        dismissOnOutside = false,
    ) {
        DialogLines(lines, "$from からの変更を GitHub で見る".takeIf { from != null && !back }, from?.let { changesUrl(it, version) })
        StartButtons(error, busy, back, onClose) {
            scope.launch {
                busy = true
                error = null
                val r = actions.updateDaemon(machine.id, version)
                busy = false
                if (!r.ok) {
                    error = r.error ?: "更新を始められませんでした。"
                    return@launch
                }
                onStarted()
                onClose()
            }
        }
    }
}

/** Gasho サーバーを更新するか、戻すかを聞く（Web の `ConfirmServerUpdate`）。 */
@Composable
private fun ConfirmServerUpdate(server: ServerInfo, version: String, actions: DevicesActions, onClose: () -> Unit, onStarted: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val from = server.version
    val back = compareVersions(version, from) < 0
    val installed = server.update.installed?.contains(version) == true
    val lines = listOf(
        if (installed) {
            "入っている $version に切り替えて、Gasho サーバーを起動し直します。"
        } else {
            "$version を取り込み、起動できるかと、データベースを開けるか（写しで）を確かめてから切り替えて、Gasho サーバーを起動し直します。うまくいかなかったときは、何も変えません。"
        },
        "処理中の命令（セッションへの送信、起動、プラグインの追加など）が終わるのを待ってから起動し直します。そのあいだは新しい命令を受け付けず、2分たっても終わらなければ更新をやめます。",
        "起動し直すあいだ（数秒）、Gasho につながりません。セッションは working server で動き続けます。",
        "新しいバージョンがうまく起動しなかったとき（1分のうちに止まったとき）は、自動で前のバージョンに戻します。",
        "開いているページは、つながり直すと新しい画面に読み込み直します。入力欄に書きかけがあるページは、読み込み直すかを聞きます。",
    )
    Dialog(
        title = "Gasho サーバーを $version に${if (back) "戻しますか" else "更新しますか"}？",
        onDismissRequest = onClose,
        canDismiss = !busy,
        dismissOnOutside = false,
    ) {
        DialogLines(lines, "$from からの変更を GitHub で見る".takeIf { !back }, hubChangesUrl(from, version))
        StartButtons(error, busy, back, onClose) {
            scope.launch {
                busy = true
                error = null
                val r = actions.updateServer(version)
                busy = false
                if (!r.ok) {
                    error = r.error ?: "更新を始められませんでした。"
                    return@launch
                }
                onStarted()
                onClose()
            }
        }
    }
}

/** 「すべて更新」のダイアログ（Web の `ConfirmUpdateAllDaemons`）: 1 台ずつ更新する working server と、それぞれで待つもの。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConfirmUpdateAllDaemons(machines: List<MachineInfo>, ui: DevicesUiState, serverToo: Boolean, onClose: () -> Unit, onConfirm: () -> Unit) {
    val colors = GashoTheme.colors
    val trials = machines.map { it.update?.trialMs }
    val items = machines.map { m ->
        val to = updateTo(m, ui.latest).orEmpty()
        val from = m.daemonVersion
        val work = pendingWork(m)
        ConfirmUpdateAllItem(
            id = m.id,
            label = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                    Text(m.name, Modifier.alignByBaseline(), style = GashoTheme.type.sm.medium)
                    Text(if (from != null) "$from → $to" else to, Modifier.alignByBaseline(), style = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono), color = colors.mutedForeground)
                }
            },
            detail = if (work.inputs > 0 || work.requests > 0 || from != null) {
                {
                    val xs = GashoTheme.type.xs
                    if (work.inputs > 0) Text("送るのを待っている入力が ${work.inputs} 件あります。送り終えてから切り替えます。5分たっても残っているときは、この working server の更新をやめます。", style = xs, color = colors.mutedForeground)
                    if (work.requests > 0) Text("権限の確認を待っているものが ${work.requests} 件あります。動かし直したあとは Gasho から答えられなくなるので、端末か公式アプリで答えてください。", style = xs, color = colors.mutedForeground)
                    if (from != null) ChangesLink("$from からの変更を GitHub で見る", changesUrl(from, to), xs)
                }
            } else {
                null
            },
        )
    }
    val sameTrial = trials.toSet().size == 1 && trials[0] != null
    val notes = listOfNotNull(
        "1台ずつ、新しいバージョンを取り込み、起動できることを確かめてから切り替えて、gasho-daemon を動かし直します。1台の更新が終わってから、次の working server に進みます。うまくいかなかった working server は何も変えずに、残りを続けます。",
        "セッションは止まりません。動かし直すあいだ（10秒ほど）は、その working server の様子が届きません。",
        if (trials.all { it != null }) {
            "新しいバージョンがうまく起動しなかったとき（${if (sameTrial) "${trialLength(trials[0]!!)}のうちに止まったとき" else "確かめているうちに止まったとき"}）は、自動で前のバージョンに戻します。"
        } else {
            null
        },
        "この画面を離れると、そのとき更新している working server のあとは更新しません。",
        if (serverToo) "Gasho サーバーは含みません（更新するあいだ、この画面とのつながりが切れるため）。Gasho サーバーの行から更新してください。" else null,
    )
    ConfirmUpdateAll("${machines.size} 台の gasho-daemon を更新しますか？", items, notes, onClose, onConfirm)
}
