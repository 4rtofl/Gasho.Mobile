// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.plugins

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.LocalButtonContent
import gasho.core.designsystem.component.SidePanel
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.semibold
import gasho.core.designsystem.tight
import gasho.core.protocol.PluginInfo

// Web の `apps/web/src/plugins/parts.tsx` の `Notice`・`unavailable`・`PluginPageView`・`PluginPanelView`・`PluginWorktreeView` の
// 写し（Gasho.Web de26cba）。アプリはプラグインを動かさないので、使えるプラグインの画面は、端末のブラウザーで Web の画面を開く。

/** プラグインの画面を出せない理由（Web の `unavailable` の、プラグインを動かす前に分かるもの）。使えるときは null。 */
fun pluginUnavailable(info: PluginInfo?, synced: Boolean): String? = when {
    info == null -> if (synced) "このプラグインは、Gasho サーバーに入っていません。" else "読み込み中…"
    !info.enabled -> "${info.manifest.name} は無効になっています。"
    else -> null
}

/**
 * プラグインのページと worktree の画面（Web の `Notice`: `mx-auto max-w-3xl p-6 text-sm text-muted-foreground`、題は
 * `mb-2 text-xl font-semibold tracking-tight`）。[plugin] は id（入っていなければ題にする）。使えなければ理由と、プラグインの
 * 画面へのリンクを出す。
 */
@Composable
fun PluginNotice(info: PluginInfo?, plugin: String, synced: Boolean, onOpenWeb: () -> Unit, onOpenPlugins: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp)) {
        Text(
            info?.manifest?.name ?: plugin,
            Modifier.padding(bottom = Space.s2).semantics { heading() },
            style = GashoTheme.type.xl.semibold.tight,
        )
        val why = pluginUnavailable(info, synced)
        if (why != null) {
            Muted(why)
            Muted(toPlugins(onOpenPlugins), Modifier.padding(top = Space.s2))
        } else {
            OpenOnWeb(onOpenWeb)
        }
    }
}

/**
 * セッションのパネルのプラグインの画面（Web の `PluginPanelView`）。パネルの見出しを上のバーに出し、使えなければ理由（セッションが
 * 見つからない理由 [missing] を含む）を出す。
 */
@Composable
fun PluginPanelNotice(info: PluginInfo?, plugin: String, synced: Boolean, missing: String?, onOpenWeb: () -> Unit, onClose: () -> Unit) {
    SidePanel(title = info?.manifest?.name ?: plugin, onClose = onClose) {
        val why = pluginUnavailable(info, synced) ?: missing
        if (why != null) Muted(why) else OpenOnWeb(onOpenWeb)
    }
}

/** 使えるプラグインの画面: アプリでは出せないことと、ブラウザーで開くボタン。 */
@Composable
private fun OpenOnWeb(onOpenWeb: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s4)) {
        Muted("この画面はプラグインが作ります。アプリはプラグインを動かさないので、ブラウザーの Gasho で開いてください。")
        Button(
            "ブラウザーで開く",
            onClick = onOpenWeb,
            kind = ButtonKind.Secondary,
            leading = { Icon(Lucide.ExternalLink, contentDescription = null, size = 16.dp, tint = LocalButtonContent.current) },
        )
    }
}

@Composable
private fun Muted(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground)

@Composable
private fun Muted(text: AnnotatedString, modifier: Modifier = Modifier) =
    Text(text, modifier, style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground)

/** 「プラグインの画面で、…」の文（リンクは `underline underline-offset-2`）。 */
private fun toPlugins(onOpenPlugins: () -> Unit) = buildAnnotatedString {
    withLink(LinkAnnotation.Clickable("plugins", TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))) { onOpenPlugins() }) {
        append("プラグインの画面")
    }
    append("で、入っているプラグインと、その状態を見られます。")
}
