// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.testing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner

/**
 * テストから戻る操作を送る（Android の戻るボタン・predictive back、iOS の左端のスワイプの代わり）。
 * 画面の中で [Attach] を呼んでから、[complete] や [progress] を呼ぶ。
 */
class BackInput {
    private val input = DirectNavigationEventInput()

    /** 戻る操作を最後まで行う。 */
    fun complete() = input.backCompleted()

    /** 戻る操作を [progress]（0〜1）まで進める。 */
    fun progress(progress: Float) {
        val event = NavigationEvent(touchX = 0f, touchY = 0f, progress = progress, swipeEdge = NavigationEvent.EDGE_LEFT)
        if (!started) input.backStarted(event) else input.backProgressed(event)
        started = true
    }

    /** 途中まで進めた戻る操作をやめる。 */
    fun cancel() {
        input.backCancelled()
        started = false
    }

    private var started = false

    /** 画面の戻る操作の受け手に、この入力をつなぐ。 */
    @Composable
    fun Attach() {
        val dispatcher = checkNotNull(LocalNavigationEventDispatcherOwner.current) { "戻る操作の受け手がありません" }.navigationEventDispatcher
        DisposableEffect(dispatcher) {
            dispatcher.addInput(input)
            onDispose { dispatcher.removeInput(input) }
        }
    }
}
