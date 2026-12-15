// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.devices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.client.SentResult
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Radius
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.RadioOption
import gasho.core.designsystem.component.RadioOptionText
import gasho.core.designsystem.component.Section
import gasho.core.designsystem.component.SectionTitle
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.cssBorder
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SenjuInfo
import gasho.core.protocol.SenjuPolicy
import gasho.core.state.SENJU_POLICIES
import gasho.core.state.SenjuState
import gasho.core.state.format.relativeTime
import gasho.core.state.platformText
import gasho.core.state.screenSessionName
import gasho.core.state.shownPolicy
import gasho.core.state.state
import gasho.core.ui.LocalTimeZone
import gasho.core.ui.rememberNow
import kotlinx.coroutines.launch

// Web の `views/devices-cards.tsx` の `SenjuCard` の写し（Gasho.Web c356dfa）。Beta 機能 senju のときだけ、Senju（gasho-senju）
// ごとのカードを出す：つながっているか、止まっているか、人の操作が要るか、今操作しているセッション、端末の設定の 4 つ。
// 設定は Gasho サーバーが持ち、変えると、すべてのブラウザーと gasho-daemon に `senju` が届き直す。

/** 端末の画面の「Senju」の節の、1 つの Senju（[SenjuInfo] と、操作しているセッションの名前）。 */
data class SenjuCardUi(val senju: SenjuInfo, val operatorName: String?)

internal fun senjuCards(devices: List<SenjuInfo>, machines: List<MachineInfo>): List<SenjuCardUi> =
    devices.map { SenjuCardUi(it, it.operator?.let { o -> screenSessionName(o, machines) }) }

/**
 * 「Senju」の節（Web の `<section>` の「Senju」）。Gasho サーバーにつながるまでは、そう言う。Senju が無ければ「Senju はまだありません」。
 * [setPolicy] は `senju.policy.set` を送り、Gasho サーバーの答えを返す。
 */
@Composable
internal fun SenjuSection(cards: List<SenjuCardUi>, connected: Boolean, setPolicy: suspend (device: String, policy: SenjuPolicy) -> SentResult) {
    val colors = GashoTheme.colors
    Section {
        Column {
            SectionTitle(Lucide.MonitorSmartphone, "Senju")
            Text("セッションが画面を見て操作する端末です。セッションに許すことを、端末ごとに決めます。", style = GashoTheme.type.xs, color = colors.mutedForeground)
        }
        when {
            !connected -> Text("Gasho サーバーにつながると出します。", style = GashoTheme.type.sm, color = colors.mutedForeground)
            cards.isEmpty() -> Text("Senju はまだありません", style = GashoTheme.type.sm, color = colors.mutedForeground)
            else -> Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
                for (card in cards) androidx.compose.runtime.key(card.senju.id) { SenjuCard(card, setPolicy) }
            }
        }
    }
}

/** 様子の点の色（Web の `SENJU_DOT`）。 */
@Composable
private fun dotColor(state: SenjuState): Color {
    val tw = GashoTheme.tailwind
    return when (state) {
        SenjuState.Ready -> tw.emerald400
        SenjuState.Offline -> tw.neutral600
        SenjuState.Stopped -> tw.red400
        SenjuState.NeedsHuman -> tw.amber400
    }
}

/**
 * 1 つの Senju のカード（Web の `SenjuCard`）。見出しに名前と「<様子>・<OS>・gasho-senju <版>」、止まっているときと人の操作が
 * 要るときは知らせ、操作しているセッション、「セッションに許すこと」の 4 つ。Gasho サーバーが受けるまでは選んだものに印を付け、
 * 断られたら元に戻して理由を出す。
 */
@Composable
private fun SenjuCard(card: SenjuCardUi, setPolicy: suspend (device: String, policy: SenjuPolicy) -> SentResult) {
    val s = card.senju
    val colors = GashoTheme.colors
    val tw = GashoTheme.tailwind
    val now = rememberNow()
    val zone = LocalTimeZone.current
    val scope = rememberCoroutineScope()
    val state = s.state()
    val policy = s.shownPolicy()
    var sending by remember(s.id) { mutableStateOf<SenjuPolicy?>(null) }
    var error by remember(s.id) { mutableStateOf<String?>(null) }
    val sub = buildString {
        append(if (state == SenjuState.Offline) "オフライン・${relativeTime(s.lastSeen, now, zone)}" else state.text)
        platformText(s.platform)?.let { append("・$it") }
        s.version?.let { append("・gasho-senju $it") }
    }
    val notes = buildList {
        if (state == SenjuState.Stopped) add("止めるスイッチが入っています。画面の道具の呼び出しはすべて断り、許可も消えました。")
        if (s.connected) s.needsHuman?.let { add(it) }
    }
    val shape = RoundedCornerShape(Radius.xl)
    val line = colors.border.copy(alpha = 0.6f)
    val topLine = Modifier.drawBehind { drawLine(line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
    Column(Modifier.fillMaxWidth().background(colors.background, shape).cssBorder(colors.border, shape).semantics { contentDescription = s.name }) {
        Row(Modifier.padding(horizontal = Space.s4, vertical = Space.s3), horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalAlignment = Alignment.CenterVertically) {
            Icon(Lucide.MonitorSmartphone, contentDescription = null, size = 16.dp, tint = tw.neutral400)
            Column(Modifier.weight(1f)) {
                Text(s.name, style = GashoTheme.type.sm.medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // 文が折り返しても、点は 1 行目の真ん中に置く（`text-xs` の行の高さは 16dp）。
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s1_5)) {
                    Box(Modifier.padding(top = 5.dp).size(6.dp).background(dotColor(state), CircleShape))
                    Text(sub, style = GashoTheme.type.xs, color = colors.mutedForeground)
                }
            }
        }
        for (note in notes) {
            Row(topLine.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s2), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                Icon(Lucide.TriangleExclamationPoint, contentDescription = null, modifier = Modifier.padding(top = 2.dp), size = 14.dp, tint = tw.amber400)
                Text(note, Modifier.weight(1f), style = GashoTheme.type.xs, color = tw.amber300)
            }
        }
        card.operatorName?.let { name ->
            Text(
                "操作しているセッション：$name",
                topLine.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s2),
                style = GashoTheme.type.sm.copy(fontSize = 13.sp),
                color = colors.mutedForeground,
            )
        }
        Column(topLine.fillMaxWidth().padding(start = Space.s4, end = Space.s4, top = Space.s2_5, bottom = Space.s3_5), verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
            Text("セッションに許すこと", Modifier.padding(bottom = Space.s0_5), style = GashoTheme.type.xs, color = colors.mutedForeground)
            for (p in SENJU_POLICIES) {
                RadioOption(
                    selected = (sending ?: policy) == p.policy,
                    enabled = sending == null,
                    onClick = {
                        if (p.policy != policy && sending == null) {
                            sending = p.policy
                            error = null
                            scope.launch {
                                val result = setPolicy(s.id, p.policy)
                                sending = null
                                if (!result.ok) error = result.error ?: "変えられませんでした。"
                            }
                        }
                    },
                ) {
                    RadioOptionText(p.label, p.note, labelTrailing = if (p.policy == SenjuPolicy.Ask) "既定" else null)
                }
            }
            error?.let { Text(it, Modifier.padding(top = Space.s1), style = GashoTheme.type.xs, color = tw.red400) }
        }
    }
}
