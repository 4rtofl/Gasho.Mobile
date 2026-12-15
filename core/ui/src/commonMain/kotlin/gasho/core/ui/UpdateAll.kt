// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import gasho.core.designsystem.component.LocalButtonContent
import gasho.core.designsystem.component.Spinner
import gasho.core.designsystem.component.Text
import gasho.core.designsystem.icon.Lucide
import gasho.core.designsystem.medium
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Web の `components/update-all.tsx` の写し（Gasho.Web de26cba）。端末の画面（gasho-daemon）とプラグインの画面（プラグイン）の
// 「すべて更新」: ボタン（更新できる数か、今更新しているもの）、先に聞くダイアログ（何を更新するか）、1 つずつ順に更新する処理
// （1 つが失敗しても残りを続ける）。

/** 「すべて更新」が更新する 1 つ。ボタンは、更新しているあいだ [name] を出す。 */
data class UpdateAllItem(val id: String, val name: String)

/** 今更新している 1 つ。[index] は 1 から数えた順番、[total] は全部の数。 */
data class UpdateAllProgress(val item: UpdateAllItem, val index: Int, val total: Int)

/**
 * 1 つずつ順に更新する（Web の `useUpdateAll`）。`update` は、失敗した理由を返す（うまくいけば null）。失敗しても残りを続け、
 * 失敗は次に始めるまで残す。画面を離れると止まる（始めた更新は、そのまま進む）。
 */
@Stable
class UpdateAll internal constructor(private val scope: CoroutineScope, private val update: suspend (UpdateAllItem) -> String?) {
    /** 今更新している 1 つ。動いていなければ null。 */
    var progress: UpdateAllProgress? by mutableStateOf(null)
        private set

    /** 更新できなかったものの理由（id ごと）。 */
    var failures: Map<String, String> by mutableStateOf(emptyMap())
        private set

    fun run(items: List<UpdateAllItem>) {
        scope.launch {
            failures = emptyMap()
            for ((i, item) in items.withIndex()) {
                progress = UpdateAllProgress(item, i + 1, items.size)
                val error = try {
                    update(item)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.message ?: e.toString()
                }
                if (error != null) failures = failures + (item.id to error)
            }
            progress = null
        }
    }

    /** [id] の失敗を忘れる（そのあと、その行から更新したとき）。 */
    fun forget(id: String) {
        if (id in failures) failures = failures - id
    }
}

/** 画面のあいだ続く [UpdateAll]。`update` は、そのときの最新のものを呼ぶ。 */
@Composable
fun rememberUpdateAll(update: suspend (UpdateAllItem) -> String?): UpdateAll {
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(update)
    return remember(scope) { UpdateAll(scope) { current(it) } }
}

/**
 * 「すべて更新（N）」か、動いているあいだは今更新しているもの（`inline-flex max-w-full items-center gap-1.5 rounded-lg bg-primary
 * px-2.5 py-1.5 text-xs font-medium`。押せないときは 60% の濃さ）。更新するものが無く、動いてもいなければ出さない。
 */
@Composable
fun UpdateAllButton(count: Int, progress: UpdateAllProgress?, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (progress == null && count == 0) return
    val text = if (progress != null) "更新しています（${progress.index}/${progress.total}）：${progress.item.name}" else "すべて更新（$count）"
    Button(
        text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled && progress == null,
        height = 28.dp,
        paddingX = Space.s2_5,
        style = GashoTheme.type.xs.medium,
        disabledAlpha = 0.6f,
        leading = {
            val tint = LocalButtonContent.current
            if (progress != null) Spinner(14.dp, tint) else Icon(Lucide.CircleArrowUp, contentDescription = null, size = 14.dp, tint = tint)
        },
    )
}

/** 「すべて更新」のダイアログの 1 行: 何を更新するか（[label]）と、それについて知っておくこと（[detail]）。 */
class ConfirmUpdateAllItem(val id: String, val label: @Composable () -> Unit, val detail: (@Composable () -> Unit)? = null)

/**
 * 「すべて更新」が開くダイアログ（Web の `ConfirmUpdateAll`）: 更新するもの（1 つずつの行）と、更新がすること（[notes]）。
 * 「更新する」で閉じて、更新を始める。外を押しても閉じない。
 */
@Composable
fun ConfirmUpdateAll(title: String, items: List<ConfirmUpdateAllItem>, notes: List<String>, onClose: () -> Unit, onConfirm: () -> Unit) {
    val colors = GashoTheme.colors
    Dialog(title = title, onDismissRequest = onClose, dismissOnOutside = false) {
        Column(Modifier.padding(top = Space.s2), verticalArrangement = Arrangement.spacedBy(Space.s3)) {
            BorderedList(items, Modifier.background(colors.background, RoundedCornerShape(Radius.xl))) { item ->
                Column(Modifier.padding(horizontal = Space.s3, vertical = Space.s2)) {
                    item.label()
                    item.detail?.let { detail ->
                        Column(Modifier.padding(top = Space.s0_5), verticalArrangement = Arrangement.spacedBy(Space.s0_5)) { detail() }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(Space.s1_5)) {
                for (note in notes) Text(note, style = GashoTheme.type.sm, color = colors.mutedForeground)
            }
        }
        DialogButtons {
            Button("キャンセル", onClick = onClose, kind = ButtonKind.Secondary)
            Button("更新する", onClick = {
                onClose()
                onConfirm()
            })
        }
    }
}
