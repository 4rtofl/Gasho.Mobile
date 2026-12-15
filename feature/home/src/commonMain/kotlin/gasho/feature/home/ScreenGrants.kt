// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Button
import gasho.core.designsystem.component.ButtonKind
import gasho.core.designsystem.component.Dialog
import gasho.core.designsystem.component.DialogButtons
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.RadioOption
import gasho.core.designsystem.component.RadioOptionText
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.protocol.ScreenLevel
import gasho.core.state.isSession
import gasho.core.state.levelNote
import gasho.core.state.levelText
import kotlinx.coroutines.launch

// Web の `components/screen-grants.tsx` の写し（Gasho.Web c356dfa）。セッションの Senju の画面の許可（Beta 機能 senju、
// 4rtofl/Gasho.Epic#782）を、ホームのセッションのカードの下に出す。端末ごとに段と「やめさせる」（screen.revoke）、末尾に
// 「画面を許す」（端末と段を選んで screen.grant）。許可があるときだけ出す（最初の許可は、問いの「このセッションのあいだ」か、
// 端末の設定で要らない）。許す・やめさせるは、人の操作として送るだけで、帯に出すのは gasho-daemon が言う今の許可。

/** 画面の許可の操作。どちらも、送れなかったときは理由を返す。 */
class ScreenGrantActions(
    /** このセッションのあいだ、Senju の画面を [level] で使わせる（`screen.grant`）。 */
    val onGrant: suspend (machine: String, sessionId: String, device: String, level: ScreenLevel) -> String?,
    /** Senju の画面の許可をやめさせる（`screen.revoke`）。 */
    val onRevoke: suspend (machine: String, sessionId: String, device: String) -> String?,
) {
    companion object {
        /** 何もしない（画面のテスト）。 */
        val None = ScreenGrantActions(onGrant = { _, _, _, _ -> null }, onRevoke = { _, _, _ -> null })
    }
}

/** 小さなボタン（`rounded-md px-1.5 py-0.5 text-[11px] font-medium disabled:opacity-50`）。 */
@Composable
private fun SmallButton(text: String, enabled: Boolean, onClick: () -> Unit, filled: Boolean, label: String? = null) {
    val tw = GashoTheme.tailwind
    val shape = RoundedCornerShape(Radius.md)
    Text(
        text,
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clip(shape)
            .then(if (filled) Modifier.background(tw.white.copy(alpha = 0.06f)) else Modifier)
            .tappable(enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
            .padding(horizontal = Space.s1_5, vertical = Space.s0_5),
        style = GashoTheme.type.xs.copy(fontSize = 11.sp, lineHeight = 16.sp).medium,
        color = if (filled) GashoTheme.colors.foreground else tw.red400,
        maxLines = 1,
    )
}

/**
 * 「画面」の帯（`flex flex-col gap-1.5 border-t border-white/[0.06] px-3 pt-2 pb-2.5 text-[11px] text-muted-foreground`）。
 * カードの上の、セッションを開く所の外に置く。
 */
@Composable
internal fun ScreenGrantsStrip(strip: ScreenStrip, senju: List<SenjuChoice>, actions: ScreenGrantActions) {
    val tw = GashoTheme.tailwind
    val colors = GashoTheme.colors
    val scope = rememberCoroutineScope()
    var granting by remember { mutableStateOf(false) }
    var revoking by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val line = tw.white.copy(alpha = 0.06f)
    val small = GashoTheme.type.xs.copy(fontSize = 11.sp, lineHeight = 16.sp)
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind { drawLine(line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .semantics { contentDescription = "画面の許可" }
            .padding(start = Space.s3, end = Space.s3, top = Space.s2, bottom = Space.s2_5),
        verticalArrangement = Arrangement.spacedBy(Space.s1_5),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s1)) {
            for (g in strip.grants) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s1_5), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Lucide.MonitorSmartphone, contentDescription = null, size = 14.dp, tint = colors.mutedForeground)
                    Text(g.text, Modifier.weight(1f), style = small, color = colors.foreground.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    SmallButton(
                        if (revoking == g.device) "送信中…" else "やめさせる",
                        enabled = strip.online && revoking == null,
                        onClick = {
                            revoking = g.device
                            error = null
                            scope.launch {
                                error = actions.onRevoke(strip.machine, strip.sessionId, g.device)?.ifEmpty { "やめさせられませんでした。" }
                                revoking = null
                            }
                        },
                        filled = false,
                        label = "${g.deviceName} をやめさせる",
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2), verticalAlignment = Alignment.CenterVertically) {
            SmallButton("画面を許す", enabled = strip.online, onClick = { granting = true }, filled = true)
            error?.let { Text(it, Modifier.weight(1f, fill = false), style = small, color = tw.red400) }
        }
    }
    if (granting) GrantDialog(strip, senju, actions, onClose = { granting = false })
}

/** 端末と段を選び、このセッションのあいだ使わせる（Web の `GrantDialog`。`screen.grant`）。 */
@Composable
internal fun GrantDialog(strip: ScreenStrip, senju: List<SenjuChoice>, actions: ScreenGrantActions, onClose: () -> Unit, initialLevel: ScreenLevel = ScreenLevel.View, initialDevice: String? = null) {
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    val scope = rememberCoroutineScope()
    var device by remember { mutableStateOf(initialDevice ?: senju.firstOrNull { !it.off }?.id) }
    var level by remember { mutableStateOf(initialLevel) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picked = senju.firstOrNull { it.id == device }
    // 操作する許可は、持っているセッションから移す。
    val from = picked?.takeIf { level == ScreenLevel.Operate && it.operator != null && !it.operator.isSession(strip.machine, strip.sessionId) }
    val fromName = from?.operatorName
    val submit = {
        if (!busy && picked != null) {
            busy = true
            error = null
            scope.launch {
                val failed = actions.onGrant(strip.machine, strip.sessionId, picked.id, level)
                busy = false
                if (failed == null) onClose() else error = failed.ifEmpty { "許せませんでした。" }
            }
        }
    }
    Dialog(title = "画面を許す", onDismissRequest = onClose, canDismiss = !busy) {
        Text(
            "このセッションのあいだ、選んだ端末の画面を使わせます。セッションのカードから、いつでもやめさせられます。",
            Modifier.padding(top = Space.s2),
            style = GashoTheme.type.sm,
            color = colors.mutedForeground,
        )
        if (senju.isEmpty()) {
            Text("Senju の端末がありません。", Modifier.padding(top = Space.s4), style = GashoTheme.type.sm, color = colors.mutedForeground)
        } else {
            Column(Modifier.padding(top = Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
                Text("端末", Modifier.padding(bottom = Space.s1_5), style = GashoTheme.type.xs, color = colors.mutedForeground)
                for (d in senju) {
                    RadioOption(selected = device == d.id, onClick = { device = d.id }, enabled = !d.off && !busy) {
                        RadioOptionText(d.name, d.note)
                    }
                }
            }
        }
        Column(Modifier.padding(top = Space.s4), verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
            Text("できること", Modifier.padding(bottom = Space.s1_5), style = GashoTheme.type.xs, color = colors.mutedForeground)
            for (l in listOf(ScreenLevel.View, ScreenLevel.Operate)) {
                RadioOption(selected = level == l, onClick = { level = l }, enabled = !busy) {
                    RadioOptionText(levelText(l), levelNote(l))
                }
            }
        }
        if (fromName != null) {
            Text("今は「$fromName」が操作しています。許すと、このセッションに移ります。", Modifier.padding(top = Space.s3), style = GashoTheme.type.sm.copy(fontSize = 13.sp), color = tw.amber400)
        }
        error?.let { Text(it, Modifier.padding(top = Space.s3), style = GashoTheme.type.sm, color = tw.red400) }
        DialogButtons {
            Button("キャンセル", onClick = onClose, kind = ButtonKind.Secondary, enabled = !busy)
            Button(
                when {
                    busy -> "送信中…"
                    fromName != null -> "$fromName から移す"
                    else -> "許す"
                },
                onClick = submit,
                enabled = !busy && picked != null,
            )
        }
    }
}
