// SPDX-FileCopyrightText: 2026 4rtofl
// SPDX-FileCopyrightText: 2026 Suraj Maurya
//
// SPDX-License-Identifier: MIT
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gasho.core.designsystem.GashoTheme
import gasho.core.designsystem.component.Icon
import gasho.core.designsystem.component.tappable
import gasho.core.designsystem.icon.lucide
import gasho.core.designsystem.ring
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Web の `components/ui/ai-response.tsx` の `CodeBlock`（easyui.site の AIResponse）の写し。色を付けずに、等幅で描く。

/** コピーの絵（`PATHS.copy`、太さ 1.7）と、コピーしたあとの絵（`PATHS.check`、太さ 2.2）。 */
private val CopyIcon by lazy { lucide("Copy", 1.7f) { path("M9 9h10v10H9zM5 15V5h10") } }
private val CheckIcon by lazy { lucide("Check", 2.2f) { path("M5 12.5l4.5 4.5L19 7.5") } }

/** 「コピーしました」を出しておく時間（Web の `useCopy`）。 */
private const val COPIED_MS = 1_800L

/**
 * コードの枠（`rounded-xl bg-white/[0.03] ring-1 ring-white/[0.07]`）。上の行に言語の名前とコピーのボタン、下にコードを
 * 折り返さずに置き、はみ出す分は横に動かして読む。文字は会話の文字の大きさ（[LocalChatScale]）に合わせる。
 */
@Composable
fun CodeBlock(language: String, code: String, modifier: Modifier = Modifier) {
    val tw = GashoTheme.tailwind
    val mono = GashoTheme.type.mono
    val scale = LocalChatScale.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(COPIED_MS)
            copied = false
        }
    }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .fillMaxWidth()
            .ring(tw.white.copy(alpha = 0.07f), 14.dp)
            .clip(shape)
            .background(tw.white.copy(alpha = 0.03f)),
    ) {
        Row(
            Modifier.fillMaxWidth().height(36.dp).padding(start = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BasicText(
                language,
                Modifier.weight(1f, fill = false),
                style = TextStyle(fontFamily = mono, fontSize = 11.sp * scale, color = tw.neutral500),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val tint = if (copied) tw.emerald500 else tw.neutral500
            Row(
                Modifier
                    .height(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .tappable {
                        scope.launch {
                            clipboard.setClipEntry(plainTextClip(code))
                            copied = true
                        }
                    }
                    .semantics(mergeDescendants = true) { contentDescription = if (copied) "コードをコピーしました" else "コードをコピー" }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(if (copied) CheckIcon else CopyIcon, contentDescription = null, size = 12.dp, tint = tint)
                BasicText(
                    if (copied) "コピーしました" else "コピー",
                    style = GashoTheme.type.xs.copy(fontSize = 11.5.sp * scale, lineHeight = 16.sp * scale, color = tint),
                    maxLines = 1,
                )
            }
        }
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            BasicText(
                code,
                Modifier.padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp),
                // CSS と同じく、行の高さの余りを、1 行目の上と最後の行の下にも付ける（GashoTheme.type の字の型）。
                style = GashoTheme.type.xs.copy(fontFamily = mono, fontSize = 12.5.sp * scale, lineHeight = 12.5.sp * scale * 1.7f, color = tw.neutral200),
                softWrap = false,
            )
        }
    }
}
