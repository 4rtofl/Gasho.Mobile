// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.Space
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.medium
import gasho.core.designsystem.tabularNums
import gasho.core.ui.meterColor
import gasho.core.ui.textColor

/** working server が 1 台も無いときの文（Web の `Machines` と `MemoryMeters`）。 */
private const val NO_MACHINES = "登録された working server はありません。"

/**
 * working server のタイルの中身（Web の `Machines`）。台ごとに、つながっていれば緑、オフラインなら灰の 8dp の点と、名前、
 * その下に「接続中・セッション N・gasho-daemon X」か「オフライン・最後の接続 …」を、10dp の間で並べる。
 */
@Composable
internal fun Machines(machines: List<MachineLine>) {
    val tw = GashoTheme.tailwind
    if (machines.isEmpty()) {
        Text(NO_MACHINES, style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s2_5)) {
        for (m in machines) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2_5), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier
                        .padding(top = Space.s1_5)
                        .size(8.dp)
                        .background(if (m.connected) tw.emerald500 else tw.neutral600, CircleShape),
                )
                Column {
                    Text(
                        m.name,
                        style = GashoTheme.type.sm.medium,
                        color = GashoTheme.colors.foreground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(m.text, style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground)
                }
            }
        }
    }
}

/**
 * メモリのタイルの中身（Web の `MemoryMeters`）。台ごとに、名前と使っている割合、メーター、量（「41.0 / 64.0 GB」）を並べる。
 * 80% から「注意」（黄）、90% から「警告」（赤）と、色と言葉で出す。オフラインの台は古い値を出さず「オフライン」、
 * gasho-daemon がメモリを送らない台は「未対応」と書く。
 */
@Composable
internal fun MemoryMeters(lines: List<MemoryLine>) {
    if (lines.isEmpty()) {
        Text(NO_MACHINES, style = GashoTheme.type.sm, color = GashoTheme.colors.mutedForeground)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
        for (line in lines) {
            val meter = line.meter
            if (meter == null) {
                NameRow(line.name) {
                    Text(line.note.orEmpty(), style = GashoTheme.type.xs, color = GashoTheme.colors.mutedForeground, maxLines = 1)
                }
            } else {
                MemoryMeterView(line.name, meter)
            }
        }
    }
}

/** 名前を左に、[trailing] を右に置き、文字の下の線をそろえる行（`flex items-baseline justify-between gap-2`）。 */
@Composable
private fun NameRow(name: String, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
        Text(
            name,
            modifier = Modifier.weight(1f).alignByBaseline(),
            style = GashoTheme.type.sm.medium,
            color = GashoTheme.colors.foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.alignByBaseline()) { trailing() }
    }
}

@Composable
private fun MemoryMeterView(name: String, meter: MemoryMeter) {
    val word = meter.level.word
    val valueText = "${meter.percent}%${word?.let { "（$it）" }.orEmpty()}、${meter.amount}"
    val color = meter.level.textColor()
    Column {
        NameRow(name) {
            Row {
                if (word != null) {
                    Text(
                        word,
                        modifier = Modifier.alignByBaseline().padding(end = Space.s1_5),
                        style = GashoTheme.type.xs,
                        color = color,
                        maxLines = 1,
                    )
                }
                Text("${meter.percent}%", modifier = Modifier.alignByBaseline(), style = GashoTheme.type.sm.medium.tabularNums, color = color, maxLines = 1)
            }
        }
        val shown by animateFloatAsState(
            meter.percent / 100f,
            if (GashoTheme.reduceMotion) tween(0) else tween(500, easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)),
            label = "memory",
        )
        // 読み上げは Web の `role="meter"` と同じく、名前と割合・段階・量を伝える。
        Box(
            Modifier
                .padding(top = Space.s1_5)
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(GashoTheme.tailwind.white.copy(alpha = 0.06f))
                .clearAndSetSemantics {
                    contentDescription = "$name のメモリ使用率"
                    stateDescription = valueText
                    progressBarRangeInfo = ProgressBarRangeInfo(meter.percent / 100f, 0f..1f)
                },
        ) {
            if (shown > 0f) Box(Modifier.fillMaxWidth(shown).fillMaxHeight().background(meter.level.meterColor(), CircleShape))
        }
        Text(
            meter.amount,
            modifier = Modifier.padding(top = Space.s1),
            style = GashoTheme.type.xs.tabularNums,
            color = GashoTheme.colors.mutedForeground,
            maxLines = 1,
        )
    }
}
