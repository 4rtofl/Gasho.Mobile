// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.plugins

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import gasho.core.client.SentResult
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Dialog
import gasho.core.designsystem.component.DialogButtons
import gasho.core.designsystem.component.ErrorText
import gasho.core.designsystem.component.Text
import gasho.core.protocol.CatalogPlugin
import gasho.core.protocol.PluginInfo
import kotlinx.coroutines.launch

// Web の `apps/web/src/views/plugins.tsx` の `AddDialog`・`RemoveDialog` の写し（Gasho.Web de26cba）。

/** ダイアログの説明（`mt-2 space-y-1.5 text-sm text-muted-foreground`）。 */
@Composable
private fun Description(lines: List<String>) {
    Column(Modifier.padding(top = Space.s2), verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
        for (line in lines) Text(line, style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground)
    }
}

/** ダイアログが答えを待っているか（待つあいだは閉じない）と、うまくいかなかった理由。 */
private class Pending {
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
}

/** カタログのプラグインを追加する前に、何をしてよいかを聞く（Web の `AddDialog`）。追加すると、すぐに有効になる。 */
@Composable
internal fun AddDialog(plugin: CatalogPlugin, add: suspend () -> SentResult, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val pending = remember { Pending() }
    Dialog(title = "${plugin.name} を追加", onDismissRequest = onClose, canDismiss = !pending.busy) {
        Description(
            listOfNotNull(
                plugin.version + (plugin.description?.let { "　$it" } ?: ""),
                permissionsText(plugin.permissions),
                "追加すると、すぐに有効になります。プラグインは、Gasho の画面と同じ権限で動きます。",
                "working server で動く部分は、すべての working server で動かします（あとから登録したものでも）。".takeIf { plugin.daemon },
            ),
        )
        pending.error?.let { ErrorText(it, Modifier.padding(top = Space.s3)) }
        DialogButtons {
            Button("やめる", onClick = onClose, kind = ButtonKind.Secondary, enabled = !pending.busy)
            Button(if (pending.busy) "追加しています…" else "追加して有効にする", enabled = !pending.busy, onClick = {
                scope.launch {
                    pending.busy = true
                    pending.error = null
                    val r = add()
                    pending.busy = false
                    if (r.ok) onClose() else pending.error = r.error ?: "追加できませんでした。"
                }
            })
        }
    }
}

/**
 * プラグインを外す前に聞く（Web の `RemoveDialog`）。ファイルと、Gasho サーバーに保存したそのプラグインの設定を消す。作っている途中の
 * プラグインは、Gasho サーバーに置いたリンクだけを消す。外を押しても閉じない。
 */
@Composable
internal fun RemoveDialog(info: PluginInfo, remove: suspend () -> SentResult, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val pending = remember { Pending() }
    Dialog(title = "${info.manifest.name} を外しますか？", onDismissRequest = onClose, canDismiss = !pending.busy, dismissOnOutside = false) {
        Description(
            if (info.dev) {
                listOf("Gasho サーバーに置いたリンクだけを消します。作っているプラグインのフォルダーは、そのまま残ります。")
            } else {
                listOf(
                    "プラグインのファイルと、Gasho サーバーに保存したこのプラグインの設定を消します。開いている画面と gasho-daemon からも、すぐに外れます。",
                    "ブラウザーに覚えた設定は、それぞれのブラウザーに残ります。",
                )
            },
        )
        pending.error?.let { ErrorText(it, Modifier.padding(top = Space.s3)) }
        DialogButtons {
            Button("キャンセル", onClick = onClose, kind = ButtonKind.Secondary, enabled = !pending.busy)
            Button(if (pending.busy) "外しています…" else "外す", kind = ButtonKind.Danger, enabled = !pending.busy, onClick = {
                scope.launch {
                    pending.busy = true
                    pending.error = null
                    val r = remove()
                    pending.busy = false
                    if (r.ok) onClose() else pending.error = r.error ?: "外せませんでした。"
                }
            })
        }
    }
}
