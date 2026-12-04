package gasho.feature.repos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import gasho.core.client.SentResult
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Dialog
import gasho.core.designsystem.component.DialogHeader
import gasho.core.designsystem.component.Field
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.LocalButtonContent
import gasho.core.designsystem.component.MonoTextField
import gasho.core.designsystem.component.Select
import gasho.core.designsystem.component.SelectOption
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.breakAnywhere
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.protocol.MachineInfo
import gasho.core.state.worktree.clonePath
import gasho.core.state.worktree.cloneProblem
import gasho.core.state.worktree.daemonAtLeast
import gasho.core.state.worktree.folderChoices
import gasho.core.state.worktree.jsTrim
import gasho.core.state.worktree.repoFolderName
import gasho.core.ui.AmberNote
import kotlinx.coroutines.launch

// Web の `components/clone-repo-dialog.tsx` の写し（Gasho.Web de26cba）。working server のフォルダーに GitHub のリポジトリを
// clone し（`repo.clone`）、登録する（`repo.register`）。セッションを始めなくても、サイドバーの一覧に出る。

private const val TITLE = "リポジトリを clone"

/** 「ほかのフォルダーを入力する…」の値。 */
private const val OTHER = "\u0000other"

private const val REGISTER_HINT = "絞り込みのメニューの「リポジトリを登録・解除…」から、このフォルダーを登録できます。"

/** clone のダイアログが頼むこと。アプリが Gasho サーバーにつなぐ。 */
class CloneActions(
    /** [parent] の中に [repo] を clone する（[name] が null ならリポジトリの名前のフォルダー）。 */
    val clone: suspend (machine: String, parent: String, repo: String, name: String?) -> SentResult,
    /** フォルダー [path] のリポジトリを登録する。 */
    val register: suspend (machine: String, path: String) -> SentResult,
    /**
     * working server [machine] が Gasho サーバーとつながっていないか（今の状態で）。Gasho サーバーは、working server が切れたことを、
     * その working server を待っていた命令を失敗させる前に知らせる。
     */
    val isGone: (machine: String) -> Boolean,
)

/** gasho-daemon 0.10.0 から clone できる。 */
private fun canClone(m: MachineInfo): Boolean = m.connected && daemonAtLeast(m, 0, 10)

/** clone できた、かもしれないが、登録できたとは分からない。この欄でできることは残っていない。 */
private data class Unfinished(val title: String, val path: String, val reason: String, val hint: String)

private enum class Running { Clone, Register }

/**
 * clone のダイアログ（`w-[min(32rem,calc(100vw-2rem))] space-y-4`）。clone しているあいだは、何を押しても閉じない。clone して
 * 登録できたら、[onCloned] に working server とリポジトリのフォルダーを渡して閉じる。
 */
@Composable
fun CloneRepoDialog(machines: List<MachineInfo>, actions: CloneActions, onClose: () -> Unit, onCloned: (machine: String, path: String) -> Unit) {
    var busy by remember { mutableStateOf(false) }
    Dialog(title = TITLE, onDismissRequest = onClose, canDismiss = !busy, maxWidth = 512.dp, header = {}) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            DialogHeader(
                TITLE,
                buildAnnotatedString {
                    append("working server の GitHub CLI で ")
                    withStyle(SpanStyle(fontFamily = GashoTheme.type.mono)) { append("gh repo clone") }
                    append(" し、サイドバーの一覧に出るように登録します。")
                },
                onClose = onClose,
                closeEnabled = !busy,
            )
            CloneForm(
                machines = machines,
                actions = actions,
                onBusyChange = { busy = it },
                onClose = onClose,
                onCloned = { machine, path ->
                    onCloned(machine, path)
                    onClose()
                },
            )
        }
    }
}

@Composable
private fun CloneForm(
    machines: List<MachineInfo>,
    actions: CloneActions,
    onBusyChange: (Boolean) -> Unit,
    onClose: () -> Unit,
    onCloned: (machine: String, path: String) -> Unit,
) {
    val type = GashoTheme.type
    val colors = GashoTheme.colors
    val muted = colors.mutedForeground
    val red = GashoTheme.tailwind.red400
    val candidates = machines.filter(::canClone)
    // 選んだ working server は、ほかがつながっても切れても、選び直すまで変えない。
    var machineId by remember { mutableStateOf(candidates.firstOrNull()?.id) }
    if (machineId == null && candidates.isNotEmpty()) machineId = candidates.first().id
    val machine = machines.firstOrNull { it.id == machineId }
    val available = machine != null && canClone(machine)
    val folders = remember(machine?.folders) { folderChoices(machine?.folders.orEmpty()) }
    val custom = rememberTextFieldState()
    // 選んだフォルダーは、working server が後から何を出しても、選び直すまで変えない。最初は、出たものの 1 つ目
    // （フォルダーを打っていなければ、出た時点で）。
    var picked by remember { mutableStateOf(folders.firstOrNull()) }
    if (picked == null && folders.isNotEmpty() && custom.text.toString().jsTrim().isEmpty()) picked = folders.first()
    val folder = picked ?: OTHER
    val offered = remember(folders, picked) {
        val p = picked
        if (p == null || p == OTHER || p in folders) folders else (folders + p).sorted()
    }
    val repo = rememberTextFieldState()
    val name = rememberTextFieldState()
    var error by remember { mutableStateOf<String?>(null) }
    var unfinished by remember { mutableStateOf<Unfinished?>(null) }
    var running by remember { mutableStateOf<Running?>(null) }
    val busy = running != null
    val busyChange by rememberUpdatedState(onBusyChange)
    LaunchedEffect(busy) { busyChange(busy) }
    val cloned by rememberUpdatedState(onCloned)
    val scope = rememberCoroutineScope()

    val parent = if (folder == OTHER) custom.text.toString().jsTrim() else folder
    val what = repo.text.toString().jsTrim()
    val asName = name.text.toString().jsTrim()
    val target = clonePath(parent, what, asName)

    fun clone() {
        val m = machine ?: return
        if (!available || busy) return
        cloneProblem(parent, what, asName)?.let {
            error = it
            return
        }
        // clone が済むまでに欄が何を出していても、頼んだ working server。
        val id = m.id
        val into = target ?: parent
        error = null
        running = Running.Clone
        scope.launch {
            val c = actions.clone(id, parent, what, asName.ifEmpty { null })
            // gasho-daemon は Gasho サーバーが無くても clone を続けるので、切れた working server の失敗は clone の結果を言っていない。
            val daemonGone = !c.unknown && !c.ok && actions.isGone(id)
            if (c.unknown || daemonGone) {
                running = null
                unfinished = Unfinished(
                    title = "clone できたか分かりません",
                    path = into,
                    reason = "clone の途中で${if (daemonGone) " working server と Gasho サーバーの" else " Gasho サーバーとの"}接続が切れました。working server では clone が続いていることがあります。",
                    hint = "clone が終わると、このフォルダーができます。${if (daemonGone) "working server がつながったら、" else ""}$REGISTER_HINT",
                )
                return@launch
            }
            val path = c.result.path
            if (!c.ok || path == null) {
                running = null
                error = c.error ?: "clone できませんでした。"
                return@launch
            }
            running = Running.Register
            val r = actions.register(id, path)
            running = null
            val registerGone = !r.unknown && !r.ok && actions.isGone(id)
            unfinished = when {
                r.unknown || registerGone -> Unfinished(
                    title = "clone できましたが、登録できたか分かりません",
                    path = path,
                    reason = "登録の途中で${if (registerGone) " working server と Gasho サーバーの" else " Gasho サーバーとの"}接続が切れました。",
                    hint = "サイドバーの一覧に出ないときは、${if (registerGone) "working server がつながってから、" else ""}$REGISTER_HINT",
                )
                !r.ok -> Unfinished(
                    title = "clone できましたが、登録できませんでした",
                    path = path,
                    reason = r.error ?: "原因が分かりません。",
                    hint = REGISTER_HINT,
                )
                else -> {
                    cloned(id, r.result.path ?: path)
                    null
                }
            }
        }
    }

    unfinished?.let { u ->
        Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
            AmberNote(Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
                val amber = GashoTheme.tailwind.amber200
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Lucide.TriangleExclamationPoint, contentDescription = null, size = 16.dp, tint = amber)
                    Text(u.title, style = type.sm.medium, color = amber)
                }
                Text(breakAnywhere(u.path), style = type.xs.copy(fontFamily = type.mono), color = amber)
                Text(u.reason, style = type.sm, color = amber)
                Text(u.hint, style = type.xs, color = amber)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Button("閉じる", onClick = onClose, kind = ButtonKind.Secondary)
            }
        }
        return
    }

    if (machineId == null) {
        Text(
            "clone できる working server がありません。接続していて、gasho-daemon が 0.10.0 以上の working server が必要です。",
            style = type.sm,
            color = muted,
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        Field("working server") {
            Select(
                value = machineId.orEmpty(),
                // 選んでいたものが clone できなくなっても、選び直すまで何も変えないよう、そのまま出す。
                options = buildList {
                    if (!available) add(SelectOption(machineId.orEmpty(), "${machine?.name ?: "選んでいた working server"}（clone できません）", enabled = false))
                    candidates.forEach { add(SelectOption(it.id, it.name)) }
                },
                onSelect = { id ->
                    machineId = id
                    picked = null
                    custom.clearText()
                    error = null
                },
                label = "working server",
                enabled = !busy,
            )
        }
        if (!available && !busy) {
            Text(
                "${machine?.name ?: "選んでいた working server"} では、いま clone できません（オフラインか、gasho-daemon が古いため）。つながるのを待つか、ほかの working server を選んでください。",
                Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                style = type.xs,
                color = red,
            )
        }

        // 最初に打つのはリポジトリ（working server は、たいてい選んであるもの）。
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        Field("clone するリポジトリ") {
            MonoTextField(
                repo,
                label = "clone するリポジトリ",
                placeholder = "owner/name か GitHub の URL",
                onDone = ::clone,
                modifier = Modifier.focusRequester(focus),
                enabled = !busy,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
            Field("clone 先のフォルダー") {
                Select(
                    value = folder,
                    options = offered.map { SelectOption(it, it) } + SelectOption(OTHER, "ほかのフォルダーを入力する…"),
                    onSelect = { v ->
                        picked = v
                        error = null
                    },
                    label = "clone 先のフォルダー",
                    enabled = !busy,
                )
            }
            if (folder == OTHER) {
                MonoTextField(
                    custom,
                    label = "clone 先のフォルダーの絶対パス",
                    placeholder = "/home/rg/repos（絶対パス）",
                    onDone = ::clone,
                    enabled = !busy,
                )
            }
        }

        Field("フォルダーの名前（任意）") {
            MonoTextField(
                name,
                label = "フォルダーの名前（任意）",
                placeholder = repoFolderName(what) ?: "空ならリポジトリの名前",
                onDone = ::clone,
                enabled = !busy,
            )
        }

        target?.let {
            // `space-y-1 rounded-lg bg-background/40 px-3 py-2`
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(colors.background.copy(alpha = 0.4f), RoundedCornerShape(Radius.lg))
                    .padding(horizontal = Space.s3, vertical = Space.s2),
                verticalArrangement = Arrangement.spacedBy(Space.s1),
            ) {
                Text("clone される場所", style = type.xs, color = muted)
                Text(breakAnywhere(it), style = type.xs.copy(fontFamily = type.mono))
            }
        }

        running?.let {
            Text(
                if (it == Running.Clone) {
                    "clone しています。大きいリポジトリでは最長 10 分かかります。終わるまで、このダイアログは閉じられません。"
                } else {
                    "clone できました。リポジトリを登録しています。"
                },
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = type.xs,
                color = muted,
            )
        }
        error?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, style = type.sm, color = red) }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s2, Alignment.End)) {
            Button("やめる", onClick = onClose, kind = ButtonKind.Secondary, enabled = !busy)
            Button(
                when (running) {
                    Running.Register -> "登録しています…"
                    Running.Clone -> "clone しています…"
                    null -> "clone する"
                },
                onClick = ::clone,
                enabled = !busy && available && what.isNotEmpty() && parent.isNotEmpty(),
                leading = if (busy) ({ Spinner(16.dp, LocalButtonContent.current) }) else null,
            )
        }
    }
}
