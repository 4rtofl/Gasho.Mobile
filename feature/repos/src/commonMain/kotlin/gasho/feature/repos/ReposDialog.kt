// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.repos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Dialog
import gasho.core.designsystem.component.DialogHeader
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.LocalButtonContent
import gasho.core.designsystem.component.MonoTextField
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.protocol.CommandResult
import gasho.core.protocol.MachineInfo
import gasho.core.state.worktree.folderRepoName
import gasho.core.state.worktree.jsTrim
import gasho.core.state.worktree.registeredRepoName
import kotlinx.coroutines.launch

// Web の `components/repos-dialog.tsx` の写し（Gasho.Web de26cba）。working server ごとに、リポジトリを登録・解除する
// （`repo.register`・`repo.unregister`）。登録したリポジトリの worktree は、セッションが無くてもサイドバーに出る。

private const val TITLE = "リポジトリの登録"

/** リポジトリの登録のダイアログが頼むこと。アプリが Gasho サーバーにつなぐ。 */
class ReposActions(
    /** working server [machine] に、フォルダー [path] のリポジトリを登録する。答えの `path` が登録したリポジトリ。 */
    val register: suspend (machine: String, path: String) -> CommandResult,
    /** working server [machine] に登録したリポジトリ [path] を解除する。 */
    val unregister: suspend (machine: String, path: String) -> CommandResult,
)

/** 登録できるリポジトリの候補: Claude Code が信頼しているフォルダーとセッションのフォルダーのリポジトリのうち、まだ登録していないもの。 */
private fun repoOptions(m: MachineInfo): List<ComboboxOption>? {
    val folderRepos = m.folderRepos ?: return null
    val taken = m.repos.orEmpty().mapTo(HashSet()) { it.path }
    return folderRepos
        .filter { it.path !in taken }
        .map { ComboboxOption(value = it.path, label = folderRepoName(it), description = it.path, aside = "worktree ${it.worktreeCount}") }
        .sortedWith(compareBy<ComboboxOption> { it.label }.thenBy { it.value })
}

/** リポジトリの登録のダイアログ（`w-[min(36rem,calc(100vw-2rem))] space-y-5`）。いつでも閉じられる（Web と同じ）。 */
@Composable
fun ReposDialog(machines: List<MachineInfo>, actions: ReposActions, onClose: () -> Unit) {
    Dialog(title = TITLE, onDismissRequest = onClose, maxWidth = 576.dp, header = {}) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s5)) {
            DialogHeader(
                TITLE,
                AnnotatedString("登録したリポジトリの worktree は、Gasho の会話が無くてもサイドバーに出ます。working server ごとに登録します。"),
                onClose = onClose,
            )
            if (machines.isEmpty()) {
                Text("working server がありません。", style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground)
            } else {
                for (m in machines) key(m.id) { MachineRepos(m, actions) }
            }
        }
    }
}

/** working server 1 台の登録したリポジトリと、登録する欄（`space-y-3`）。 */
@Composable
private fun MachineRepos(machine: MachineInfo, actions: ReposActions) {
    val colors = GashoTheme.colors
    val type = GashoTheme.type
    val muted = colors.mutedForeground
    val repos = machine.repos
    val options = remember(machine) { repoOptions(machine) }
    val custom = rememberTextFieldState()
    // 登録しているフォルダーか、解除しているリポジトリ。
    var busy by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    // 登録したリポジトリ（「登録しました：」に続けて出す）。
    var registered by remember { mutableStateOf<String?>(null) }
    val typed = custom.text.toString().jsTrim()
    val scope = rememberCoroutineScope()

    suspend fun send(path: String, failed: String, run: suspend () -> CommandResult): CommandResult {
        busy = path
        error = null
        registered = null
        val r = run()
        busy = null
        if (!r.ok) error = r.error ?: failed
        return r
    }
    fun register(dir: String) {
        if (dir.isEmpty() || busy != null) return
        if (!dir.startsWith("/")) {
            error = "フォルダーを絶対パスで入れてください。"
            return
        }
        scope.launch {
            val r = send(dir, "登録できませんでした。") { actions.register(machine.id, dir) }
            if (!r.ok) return@launch
            registered = r.path ?: dir
            if (dir == typed) custom.clearText()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        Row(Modifier.semantics { heading() }, horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
            Text(machine.name, style = type.sm.medium)
            if (!machine.connected) Text("オフライン", style = type.xs, color = muted)
        }
        if (repos == null) {
            Text(
                if (machine.connected) {
                    "この working server の gasho-daemon は古いため、リポジトリを登録できません。gasho-daemon を更新してください。"
                } else {
                    "つながると、登録したリポジトリがここに出ます。"
                },
                style = type.xs,
                color = muted,
            )
            return@Column
        }
        if (repos.isEmpty()) {
            Text("登録したリポジトリはありません。", style = type.xs, color = muted)
        } else {
            // `divide-y divide-border rounded-xl border border-border`
            val shape = RoundedCornerShape(Radius.xl)
            Column(Modifier.fillMaxWidth().cssBorder(colors.border, shape)) {
                repos.forEachIndexed { i, r ->
                    key(r.path) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    if (i > 0) drawLine(colors.border, Offset(0f, 0.5.dp.toPx()), Offset(size.width, 0.5.dp.toPx()), strokeWidth = 1.dp.toPx())
                                }
                                .padding(horizontal = Space.s3, vertical = Space.s2),
                            horizontalArrangement = Arrangement.spacedBy(Space.s3),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Lucide.FolderGit2, contentDescription = null, size = 16.dp, tint = muted)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    buildAnnotatedString {
                                        append(registeredRepoName(r))
                                        withStyle(SpanStyle(fontSize = type.xs.fontSize, color = muted)) { append(" · worktree ${r.worktrees.size}") }
                                    },
                                    style = type.sm,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(r.path, style = type.xs.copy(fontFamily = type.mono), color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                r.error?.let { Text(it, style = type.xs, color = GashoTheme.tailwind.red400) }
                            }
                            Button(
                                if (busy == r.path) "解除しています…" else "解除",
                                onClick = { if (busy == null) scope.launch { send(r.path, "解除できませんでした。") { actions.unregister(machine.id, r.path) } } },
                                kind = ButtonKind.Secondary,
                                enabled = machine.connected && busy == null,
                                height = 32.dp,
                                paddingX = Space.s3,
                            )
                        }
                    }
                }
            }
        }
        if (machine.connected) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
                Text("登録するリポジトリ", style = type.xs, color = muted)
                when {
                    options == null -> Text(
                        "この working server の gasho-daemon は古いため、リポジトリの候補を出せません。gasho-daemon を更新すると候補が出ます。",
                        style = type.xs,
                        color = muted,
                    )
                    options.isEmpty() -> Text(
                        if (machine.folderRepos.isNullOrEmpty()) {
                            "Claude Code が信頼しているフォルダーに、git のリポジトリはありません。"
                        } else {
                            "Claude Code が信頼しているフォルダーのリポジトリは、すべて登録してあります。"
                        },
                        style = type.xs,
                        color = muted,
                    )
                    else -> ComboboxList(
                        options = options,
                        onPick = ::register,
                        busy = busy,
                        searchPlaceholder = "リポジトリの名前やパスで絞り込む",
                        emptyText = "一致するリポジトリはありません。",
                        label = "${machine.name} に登録するリポジトリ",
                    )
                }
                val fieldLabel = "一覧に無いフォルダーを登録する（worktree のフォルダーや、worktree を並べた親フォルダーなら、そのリポジトリを登録します）"
                Column(Modifier.padding(top = Space.s1), verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
                    Text(fieldLabel, style = type.xs, color = muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                        MonoTextField(
                            custom,
                            label = fieldLabel,
                            placeholder = "/home/rg/repos/…（絶対パス）",
                            onDone = { register(typed) },
                            modifier = Modifier.weight(1f),
                            enabled = busy == null,
                        )
                        Button(
                            "登録する",
                            onClick = { register(typed) },
                            enabled = busy == null && typed.isNotEmpty(),
                            leading = {
                                if (busy != null && busy == typed) {
                                    Spinner(16.dp, LocalButtonContent.current)
                                } else {
                                    Icon(Lucide.Plus, contentDescription = null, size = 16.dp, tint = LocalButtonContent.current)
                                }
                            },
                        )
                    }
                }
            }
        }
        error?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, style = type.sm, color = GashoTheme.tailwind.red400) }
        registered?.let { Text("登録しました：$it", style = type.sm, color = GashoTheme.tailwind.emerald400) }
    }
}
