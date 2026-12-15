// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.launch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.atLeastSm
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Field
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.LocalButtonContent
import gasho.core.designsystem.component.MonoTextField
import gasho.core.designsystem.component.Select
import gasho.core.designsystem.component.SelectOption
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.TextField
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.protocol.AgentKind
import gasho.core.protocol.CommandResult
import gasho.core.protocol.MachineInfo
import gasho.core.state.worktree.LaunchInitial
import gasho.core.state.worktree.agentName
import gasho.core.state.worktree.agentProblem
import gasho.core.state.worktree.agentUsable
import gasho.core.state.worktree.childPath
import gasho.core.state.worktree.choosesAgent
import gasho.core.state.worktree.daemonAtLeast
import gasho.core.state.worktree.folderChoices
import gasho.core.state.worktree.folderNameProblem
import gasho.core.state.worktree.jsTrim
import gasho.core.state.worktree.launchAgentFor
import gasho.core.state.worktree.offeredAgents
import gasho.core.state.worktree.repoFolderName
import gasho.core.state.worktree.repoProblem
import gasho.core.ui.AmberNote
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

// Web の `views/launch.tsx` の `LaunchForm`・`TrustQuestion` の写し（Gasho.Web de26cba）。working server でセッションを始める欄。
// 始める前に、選んだフォルダーの中に新しいフォルダーを作るか、GitHub のリポジトリを clone できる。Claude Code にフォルダーを
// 信頼させるのは、聞く理由を読んで「信頼して起動する」を押したときだけ。

/** 「ほかのフォルダーを入力する…」の値。 */
private const val OTHER = "\u0000other"

/** 名前の長さの上限（Web の `maxLength={60}`）。 */
private const val NAME_MAX = 60

/** 新しいセッションの欄が頼むこと。アプリが、Gasho サーバーと画面の移り変わりにつなぐ。 */
class LaunchActions(
    /** フォルダー [cwd] で [agent] のセッションを始める（[name] が null なら名前は付けない。[trust] なら信頼させる）。 */
    val launch: suspend (machine: String, cwd: String, name: String?, trust: Boolean, agent: AgentKind) -> CommandResult,
    /** [parent] の中にフォルダー [name] を作る。 */
    val createFolder: suspend (machine: String, parent: String, name: String) -> CommandResult,
    /** [parent] の中に [repo] を clone する（[name] が null ならリポジトリの名前のフォルダー）。 */
    val clone: suspend (machine: String, parent: String, repo: String, name: String?) -> CommandResult,
    /** 始まったセッションを開く。 */
    val open: (machine: String, sessionId: String) -> Unit,
)

private enum class Tool { Folder, Clone }

/** フォルダーを信頼するか Claude Code が聞いて、始めるのが止まった。答えは、聞いた working server にだけ使う。 */
private data class TrustAsk(val machine: String, val cwd: String, val warnings: List<String>)

/** 始まったが、開く前に伝えることがある。 */
private data class Started(val machine: String, val sessionId: String, val warning: String)

/** 道具で作ったもの。clone なら、そこで始めるかを聞く（[offer]）。 */
private data class MadeNotice(val text: String, val path: String, val offer: Boolean)

/** 選んだフォルダーと、それを選んだ working server。 */
private data class PickedFolder(val machine: String?, val folder: String)

/**
 * 新しいセッションの欄（`space-y-4`）: working server・名前・エージェント・フォルダーと、選んだフォルダーの中にフォルダーを作るか
 * clone する道具。[header] を一番上に描く。始まったら [onLaunched] を呼んでセッションを開く。[onBusyChange] は、答えを待っているか。
 * [initial] は、始められなかったフォルダーのために開いたときの中身。
 */
@Composable
internal fun LaunchForm(
    machines: List<MachineInfo>,
    defaultAgent: AgentKind?,
    actions: LaunchActions,
    header: @Composable () -> Unit,
    onLaunched: () -> Unit,
    modifier: Modifier = Modifier,
    initial: LaunchInitial? = null,
    onBusyChange: (Boolean) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val candidates = machines.filter { it.connected && it.canLaunch == true }
    var machineId by remember {
        mutableStateOf(initial?.machine?.takeIf { id -> candidates.any { it.id == id } } ?: candidates.firstOrNull()?.id.orEmpty())
    }
    val machine = candidates.firstOrNull { it.id == machineId } ?: candidates.firstOrNull()
    // ここで選んだエージェント（working server で使えるあいだ）。無ければ既定のもの。フォルダーを信頼するか聞くのは Claude Code だけなので、
    // その問いのために開いた欄は、既定が何でも Claude Code で続ける。
    var pickedAgent by remember { mutableStateOf(initial?.agent ?: if (initial?.trust != null) AgentKind.Claude else null) }
    val agent = when {
        machine == null -> AgentKind.Claude
        pickedAgent?.let { !agentUsable(machine, it) } == true -> AgentKind.Claude
        else -> pickedAgent ?: launchAgentFor(machine, defaultAgent)
    }
    // gasho-daemon 0.10.0 から、フォルダーを作り、clone し、Claude Code のフォルダーを信頼するかの問いに答える。
    val canMake = machine != null && daemonAtLeast(machine, 0, 10)
    // ここで作ったフォルダー（working server ごと）。working server が自分で一覧に出すまで（信頼されるまで）、候補に出す。
    var made by remember { mutableStateOf(emptyMap<String, List<String>>()) }
    val folders = folderChoices(machine?.folders.orEmpty(), machine?.let { made[it.id] }.orEmpty(), canMake)
    // 開いたときのフォルダーは、候補にあれば選び、無ければ打ち込んだことにする。
    val opened = initial?.folder?.takeIf { initial.machine == machine?.id }
    var picked by remember {
        mutableStateOf(
            PickedFolder(
                machine?.id,
                when {
                    opened == null -> machine?.folders?.firstOrNull() ?: OTHER
                    opened in folders -> opened
                    else -> OTHER
                },
            ),
        )
    }
    // 選んだフォルダーは、選んだ working server のもの。ほかの working server を出したら（選んだものがオフラインになったなど）、
    // その一番目のフォルダーを出して使う。
    val folder = if (picked.machine == machine?.id) picked.folder else machine?.folders?.firstOrNull() ?: OTHER
    fun setFolder(next: String, on: String? = machine?.id) {
        picked = PickedFolder(on, next)
    }
    val custom = rememberTextFieldState(opened?.takeIf { it !in folders }.orEmpty())
    val name = rememberTextFieldState()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(initial?.error) }
    var trustAsked by remember {
        mutableStateOf(initial?.trust?.let { TrustAsk(initial.machine, initial.folder, it) })
    }
    val trustAsk = trustAsked?.takeIf { it.machine == machine?.id }
    // 問いは、聞いた working server にだけ答える。ほかの working server を出したら、問いは消す。
    LaunchedEffect(trustAsked, machine?.id) {
        if (trustAsked != null && trustAsked?.machine != machine?.id) trustAsked = null
    }
    var started by remember { mutableStateOf<Started?>(null) }
    var tool by remember { mutableStateOf<Tool?>(null) }
    val folderName = rememberTextFieldState()
    val repo = rememberTextFieldState()
    val cloneAs = rememberTextFieldState()
    var working by remember { mutableStateOf<Tool?>(null) }
    var toolError by remember { mutableStateOf<String?>(null) }
    var madeNotice by remember { mutableStateOf<MadeNotice?>(null) }

    val cwd = if (folder == OTHER) custom.text.toString().jsTrim() else folder
    val pending = busy || working != null
    LaunchedEffect(pending) { onBusyChange(pending) }
    // 打ち直したら、前の問いや道具のエラーを消す。
    LaunchedEffect(custom) { snapshotFlow { custom.text.toString() }.drop(1).collect { trustAsked = null } }
    for (field in listOf(folderName, repo, cloneAs)) {
        LaunchedEffect(field) { snapshotFlow { field.text.toString() }.drop(1).collect { toolError = null } }
    }

    fun open(machine: String, sessionId: String) {
        onLaunched()
        actions.open(machine, sessionId)
    }

    fun launch(dir: String, trust: Boolean) {
        val m = machine ?: return
        if (dir.isEmpty() || pending) return
        busy = true
        error = null
        trustAsked = null
        scope.launch {
            val r = actions.launch(m.id, dir, name.text.toString().jsTrim().ifEmpty { null }, trust, agent)
            busy = false
            val id = r.sessionId
            if (!r.ok || id == null) {
                if (r.needsTrust == true) trustAsked = TrustAsk(m.id, dir, r.trustWarnings.orEmpty()) else error = r.error ?: "起動できませんでした。"
                return@launch
            }
            val warning = r.warning
            if (!warning.isNullOrEmpty()) started = Started(m.id, id, warning) else open(m.id, id)
        }
    }

    fun keepMade(machine: String, dir: String) {
        made = made + (machine to made[machine].orEmpty() + dir)
    }

    fun makeFolder() {
        val m = machine ?: return
        if (cwd.isEmpty() || pending) return
        val n = folderName.text.toString().jsTrim()
        folderNameProblem(n)?.let {
            toolError = it
            return
        }
        working = Tool.Folder
        toolError = null
        madeNotice = null
        scope.launch {
            val r = actions.createFolder(m.id, cwd, n)
            working = null
            val path = r.path
            if (!r.ok || path == null) {
                toolError = r.error ?: "フォルダーを作れませんでした。"
                return@launch
            }
            keepMade(m.id, path)
            // 作ったフォルダーに、次の clone を入れ、そこでセッションを始める。
            setFolder(path)
            trustAsked = null
            folderName.clearText()
            tool = null
            madeNotice = MadeNotice("フォルダーを作って、選びました", path, offer = false)
        }
    }

    fun clone() {
        val m = machine ?: return
        if (cwd.isEmpty() || pending) return
        val what = repo.text.toString().jsTrim()
        val asName = cloneAs.text.toString().jsTrim()
        val problem = repoProblem(what)
            ?: if (asName.isNotEmpty()) folderNameProblem(asName) else if (repoFolderName(what) != null) null else "clone 先のフォルダーの名前を入れてください。"
        if (problem != null) {
            toolError = problem
            return
        }
        working = Tool.Clone
        toolError = null
        madeNotice = null
        scope.launch {
            val r = actions.clone(m.id, cwd, what, asName.ifEmpty { null })
            working = null
            val path = r.path
            if (!r.ok || path == null) {
                toolError = r.error ?: "clone できませんでした。"
                return@launch
            }
            keepMade(m.id, path)
            // 選んだフォルダーはそのまま: 続けて、隣にほかのリポジトリを clone できる。
            repo.clearText()
            cloneAs.clearText()
            madeNotice = MadeNotice("$what を clone しました", path, offer = true)
        }
    }

    fun toggle(t: Tool) {
        tool = if (tool == t) null else t
        toolError = null
    }

    val muted = GashoTheme.colors.mutedForeground
    val type = GashoTheme.type
    val gap = Arrangement.spacedBy(Space.s4)

    val shownStarted = started
    if (shownStarted != null) {
        Column(modifier, verticalArrangement = gap) {
            header()
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.Check, contentDescription = null, size = 16.dp, tint = GashoTheme.tailwind.emerald400)
                Text("起動しました。", style = type.sm)
            }
            AmberNote(shownStarted.warning)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button("セッションを開く", onClick = { open(shownStarted.machine, shownStarted.sessionId) })
            }
        }
        return
    }

    Column(modifier, verticalArrangement = gap) {
        header()
        if (machine == null) {
            Text(
                "起動できる working server がありません。接続していて、セッションの端末を作れる working server が必要です（gasho-daemon の doctor の「端末」）。",
                style = type.sm,
                color = muted,
            )
            return@Column
        }
        // `grid gap-3 sm:grid-cols-2`
        FieldGrid(columns = if (atLeastSm()) 2 else 1) {
            Field("working server") {
                Select(
                    value = machine.id,
                    options = candidates.map { SelectOption(it.id, it.name) },
                    onSelect = { id ->
                        machineId = id
                        pickedAgent = null
                        val next = candidates.firstOrNull { it.id == id }
                        setFolder(next?.folders?.firstOrNull() ?: OTHER, next?.id)
                        trustAsked = null
                        error = null
                        toolError = null
                        madeNotice = null
                    },
                    label = "working server",
                    enabled = !pending,
                )
            }
            val nameLabel = if (agent != AgentKind.Claude) "名前（任意）" else "名前（任意。公式アプリにこの名前で出ます）"
            Field(nameLabel) {
                TextField(
                    state = name,
                    label = nameLabel,
                    modifier = Modifier.fillMaxWidth(),
                    // gasho-daemon 0.10.0 から、名前の無いセッションには最初のメッセージから名前を付ける。
                    placeholder = when {
                        agent == AgentKind.Codex -> "空なら、Codex が付けます"
                        agent == AgentKind.Antigravity -> "空なら、最初のメッセージから付けます"
                        daemonAtLeast(machine, 0, 10) -> "空なら、最初のメッセージから付けます"
                        else -> "例：Bobert の調査"
                    },
                    inputTransformation = InputTransformation.maxLength(NAME_MAX),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    onKeyboardAction = { launch(cwd, false) },
                )
            }
        }

        if (choosesAgent(machine)) {
            Field("エージェント") {
                Column {
                    Select(
                        value = agent.value,
                        options = offeredAgents(machine).map { SelectOption(it.value, agentName(it), enabled = agentProblem(machine, it) == null) },
                        onSelect = { v ->
                            pickedAgent = AgentKind(v)
                            trustAsked = null
                            error = null
                        },
                        label = "エージェント",
                        enabled = !pending,
                    )
                    for (other in offeredAgents(machine)) {
                        agentProblem(machine, other)?.let { Text(it, Modifier.padding(top = Space.s1_5), style = type.xs, color = muted) }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
            Field("フォルダー") {
                Select(
                    value = folder,
                    options = folders.map { SelectOption(it, it) } + SelectOption(OTHER, "ほかのフォルダーを入力する…"),
                    onSelect = { v ->
                        setFolder(v)
                        trustAsked = null
                        error = null
                    },
                    label = "フォルダー",
                    enabled = !pending,
                )
            }
            if (folder == OTHER) {
                MonoTextField(custom, label = "フォルダー", placeholder = "/home/rg/repos/…（絶対パス）", enabled = !pending, onDone = { launch(cwd, false) })
            }

            if (canMake) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                    ToolButton(Lucide.FolderPlus, "新しいフォルダー", active = tool == Tool.Folder, enabled = cwd.isNotEmpty() && !pending) { toggle(Tool.Folder) }
                    ToolButton(Lucide.FolderGit2, "GitHub から clone", active = tool == Tool.Clone, enabled = cwd.isNotEmpty() && !pending) { toggle(Tool.Clone) }
                }
            } else {
                Text("フォルダーの作成と clone は、${machine.name} の gasho-daemon を 0.10.0 以上に更新すると使えます。", style = type.xs, color = muted)
            }

            if (canMake && tool == Tool.Folder && cwd.isNotEmpty()) {
                ToolPanel {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    Field("選んだフォルダーの中に作るフォルダーの名前") {
                        MonoTextField(
                            folderName,
                            label = "選んだフォルダーの中に作るフォルダーの名前",
                            placeholder = "例：my-workspace",
                            enabled = !pending,
                            onDone = ::makeFolder,
                            modifier = Modifier.focusRequester(focus),
                        )
                    }
                    PathAndButton(childPath(cwd, folderName.text.toString().jsTrim().ifEmpty { "…" })) {
                        SmallButton(
                            if (working == Tool.Folder) "作っています…" else "作る",
                            enabled = !pending && folderName.text.toString().jsTrim().isNotEmpty(),
                            onClick = ::makeFolder,
                        )
                    }
                }
            }

            if (canMake && tool == Tool.Clone && cwd.isNotEmpty()) {
                ToolPanel {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { focus.requestFocus() }
                    Field("リポジトリ（owner/name か、GitHub の URL）") {
                        MonoTextField(
                            repo,
                            label = "リポジトリ（owner/name か、GitHub の URL）",
                            placeholder = "例：owner/repo",
                            enabled = !pending,
                            onDone = ::clone,
                            modifier = Modifier.focusRequester(focus),
                        )
                    }
                    Field("フォルダーの名前（任意。空ならリポジトリの名前）") {
                        MonoTextField(
                            cloneAs,
                            label = "フォルダーの名前（任意。空ならリポジトリの名前）",
                            placeholder = repoFolderName(repo.text.toString().jsTrim()).orEmpty(),
                            enabled = !pending,
                            onDone = ::clone,
                        )
                    }
                    val target = childPath(cwd, cloneAs.text.toString().jsTrim().ifEmpty { null } ?: repoFolderName(repo.text.toString().jsTrim()) ?: "…")
                    PathAndButton(target) {
                        SmallButton(
                            if (working == Tool.Clone) "clone しています…" else "clone する",
                            enabled = !pending && repo.text.toString().jsTrim().isNotEmpty(),
                            spinning = working == Tool.Clone,
                            onClick = ::clone,
                        )
                    }
                    Text(
                        "${machine.name} の GitHub CLI で gh repo clone します。gh のログインが要ります。大きいリポジトリでは数分かかります。",
                        style = type.xs,
                        color = muted,
                    )
                }
            }

            toolError?.let { Text(it, style = type.sm, color = GashoTheme.tailwind.red400) }
            madeNotice?.let { n ->
                MadeNoticeView(n, canPick = n.offer && folder != n.path, enabled = !pending) {
                    setFolder(n.path)
                    // clone が済んだ: 道具を開いたままだと、選んだばかりのリポジトリの中に clone する。
                    tool = null
                    trustAsked = null
                    error = null
                }
            }
        }

        if (agent == AgentKind.Claude) {
            Text(
                if (canMake) {
                    "一覧には、Claude Code が信頼しているフォルダーと、その親フォルダーが出ます。Claude Code がまだ信頼していないフォルダーで起動するときは、信頼するかを先に確かめます。"
                } else {
                    "一覧に出るのは、Claude Code がすでに信頼しているフォルダーです。ほかのフォルダーは、端末で一度 claude を起動して信頼してから使ってください。"
                },
                style = type.xs,
                color = muted,
            )
        }
        error?.let { Text(it, style = type.sm, color = GashoTheme.tailwind.red400) }
        val ask = trustAsk
        if (ask != null) {
            TrustQuestion(ask.cwd, ask.warnings, onTrust = { launch(ask.cwd, true) }, onCancel = { trustAsked = null })
        } else {
            Button(
                if (busy) "起動しています…（最大30秒）" else "起動する",
                onClick = { launch(cwd, false) },
                enabled = !pending && cwd.isNotEmpty(),
                paddingX = Space.s3,
                leading = { Icon(Lucide.Plus, contentDescription = null, size = 16.dp, tint = LocalButtonContent.current) },
            )
        }
    }
}

/**
 * 道具のボタン（`inline-flex h-8 items-center gap-1.5 rounded-lg border px-2.5 text-xs`、絵は `size-3.5`）。開いているあいだは
 * `border-border-hover bg-surface-raised text-foreground`、ほかは `border-border text-muted-foreground`。押せないときは半分の濃さ。
 */
@Composable
private fun ToolButton(icon: ImageVector, text: String, active: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    val color = if (active) colors.foreground else colors.mutedForeground
    Row(
        Modifier
            .alpha(if (enabled) 1f else 0.5f)
            .then(if (active) Modifier.background(colors.surfaceRaised, shape) else Modifier)
            .cssBorder(if (active) colors.borderHover else colors.border, shape)
            .semantics { stateDescription = if (active) "開いています" else "閉じています" }
            .tappable(enabled = enabled, role = Role.Button, onClick = onClick)
            .height(32.dp)
            .padding(horizontal = Space.s2_5),
        horizontalArrangement = Arrangement.spacedBy(Space.s1_5),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, size = 14.dp, tint = color)
        Text(text, style = GashoTheme.type.xs, color = color, maxLines = 1)
    }
}

/** 道具を開いた所（`space-y-2 rounded-lg border border-border bg-background/40 p-3`）。 */
@Composable
private fun ToolPanel(content: @Composable () -> Unit) {
    val colors = GashoTheme.colors
    val shape = RoundedCornerShape(Radius.lg)
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.background.copy(alpha = 0.4f), shape)
            .cssBorder(colors.border, shape)
            .padding(Space.s3),
        verticalArrangement = Arrangement.spacedBy(Space.s2),
    ) { content() }
}

/** 小さいボタン（`BUTTON_SECONDARY h-8 px-3`）。[spinning] なら、文字の前に回る輪を出す（`size-3.5`）。 */
@Composable
private fun SmallButton(text: String, enabled: Boolean, onClick: () -> Unit, spinning: Boolean = false) {
    Button(
        text,
        onClick = onClick,
        kind = ButtonKind.Secondary,
        enabled = enabled,
        height = 32.dp,
        paddingX = Space.s3,
        leading = if (spinning) ({ Spinner(14.dp, LocalButtonContent.current) }) else null,
    )
}

/**
 * 作る所のパスと、右のボタン（`flex flex-wrap items-center justify-between gap-2`、パスは `min-w-0 break-all font-mono text-xs`、
 * ボタンは `ml-auto shrink-0`）。パスが長くて並ばなければ、ボタンを次の行の右に置く。パスは、Web と違って `-` や `/` などの
 * 区切りで改行し、欄より長い語だけを途中で改行する（docs/screens.md の回 12）。
 */
@Composable
private fun PathAndButton(path: String, button: @Composable () -> Unit) {
    Layout(content = {
        Text(path, style = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono), color = GashoTheme.colors.mutedForeground)
        button()
    }) { measurables, constraints ->
        val gap = Space.s2.roundToPx()
        val max = constraints.maxWidth
        val b = measurables[1].measure(Constraints())
        val wide = measurables[0].maxIntrinsicWidth(Constraints.Infinity) + gap + b.width <= max
        val t = measurables[0].measure(Constraints(maxWidth = if (wide) max - gap - b.width else max))
        if (wide) {
            val h = maxOf(t.height, b.height)
            layout(max, h) {
                t.place(0, (h - t.height) / 2)
                b.place(max - b.width, (h - b.height) / 2)
            }
        } else {
            layout(max, t.height + gap + b.height) {
                t.place(0, 0)
                b.place(max - b.width, t.height + gap)
            }
        }
    }
}

/**
 * 道具で作ったものの知らせ（`flex flex-wrap items-center gap-x-3 gap-y-1.5 rounded-lg bg-emerald-500/10 px-3 py-2 text-sm`）。
 * clone なら、そのフォルダーを選ぶボタンを右に置く（[canPick]）。
 */
@Composable
private fun MadeNoticeView(notice: MadeNotice, canPick: Boolean, enabled: Boolean, onPick: () -> Unit) {
    val tw = GashoTheme.tailwind
    Row(
        Modifier
            .fillMaxWidth()
            .background(tw.emerald500.copy(alpha = 0.1f), RoundedCornerShape(Radius.lg))
            .padding(horizontal = Space.s3, vertical = Space.s2),
        horizontalArrangement = Arrangement.spacedBy(Space.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s1_5), verticalAlignment = Alignment.CenterVertically) {
                Icon(Lucide.Check, contentDescription = null, size = 16.dp, tint = tw.emerald300)
                Text(notice.text, style = GashoTheme.type.sm, color = tw.emerald300)
            }
            Text(notice.path, style = GashoTheme.type.xs.copy(fontFamily = GashoTheme.type.mono), color = GashoTheme.colors.mutedForeground)
        }
        if (canPick) SmallButton("このフォルダーを選ぶ", enabled = enabled, onClick = onPick)
    }
}

/**
 * フォルダーを信頼するか Claude Code が聞いて、始めるのが止まった（`space-y-2.5 rounded-xl border border-amber-500/30 bg-amber-500/10
 * p-3.5 text-sm`）: 信頼すると何が起きるか、Claude Code がフォルダーについて指摘したこと（Claude Code の言葉のまま）と、選ぶボタン。
 * 「信頼して起動する」だけが、gasho-daemon に「信頼する」と答えさせる。
 */
@Composable
private fun TrustQuestion(cwd: String, warnings: List<String>, onTrust: () -> Unit, onCancel: () -> Unit) {
    val tw = GashoTheme.tailwind
    val type = GashoTheme.type
    val shape = RoundedCornerShape(Radius.xl)
    Column(
        Modifier
            .fillMaxWidth()
            .background(tw.amber500.copy(alpha = 0.1f), shape)
            .cssBorder(tw.amber500.copy(alpha = 0.3f), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.TriangleExclamationPoint, contentDescription = null, size = 16.dp, tint = tw.amber200)
            Text("このフォルダーは、まだ Claude Code に信頼されていません", Modifier.weight(1f, fill = false), style = type.sm.medium, color = tw.amber200)
        }
        Text(cwd, style = type.xs.copy(fontFamily = type.mono), color = tw.amber100.copy(alpha = 0.8f))
        Text(
            "信頼すると、Claude Code はこのフォルダーのファイルを読み書きし、コマンドを実行できるようになります。フォルダーの中の設定（.claude/settings.json の許可や hooks など）も使われます。自分で作ったものや、よく知っているリポジトリだけを信頼してください。信頼したことは Claude Code に保存され、次からは確かめません。",
            style = type.sm,
            color = tw.amber100.copy(alpha = 0.9f),
        )
        if (warnings.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s1)) {
                Text("Claude Code からの注意", style = type.xs.medium, color = tw.amber200)
                for (w in warnings) {
                    Text(
                        w,
                        Modifier
                            .fillMaxWidth()
                            .background(tw.black.copy(alpha = 0.2f), RoundedCornerShape(Radius.md))
                            .padding(horizontal = Space.s2, vertical = Space.s1_5),
                        style = type.xs,
                        color = tw.amber50.copy(alpha = 0.9f),
                    )
                }
            }
        }
        Text("フォルダーの .mcp.json に MCP サーバーがあっても、Gasho は有効にしません（使わない設定にして起動します）。", style = type.xs, color = tw.amber100.copy(alpha = 0.7f))
        Row(Modifier.fillMaxWidth().padding(top = Space.s1), horizontalArrangement = Arrangement.spacedBy(Space.s2, Alignment.End)) {
            Button("やめる", onClick = onCancel, kind = ButtonKind.Secondary)
            Button("信頼して起動する", onClick = onTrust)
        }
    }
}

/** 中身を [columns] 列に、縦と横を 12dp 空けて並べる（Web の `grid gap-3`）。列の幅はそろえる。 */
@Composable
private fun FieldGrid(columns: Int, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val gap = Space.s3.roundToPx()
        val cell = (constraints.maxWidth - gap * (columns - 1)) / columns
        val rows = measurables.map { it.measure(Constraints(minWidth = cell, maxWidth = cell)) }.chunked(columns)
        val heights = rows.map { row -> row.maxOf { it.height } }
        layout(constraints.maxWidth, heights.sum() + gap * (rows.size - 1).coerceAtLeast(0)) {
            var y = 0
            rows.forEachIndexed { r, row ->
                row.forEachIndexed { c, p -> p.place(c * (cell + gap), y) }
                y += heights[r] + gap
            }
        }
    }
}
