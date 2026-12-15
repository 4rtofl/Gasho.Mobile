// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

/**
 * 戻る操作（iOS の左端からのスワイプ、Android の戻る）で [onClose] を呼ぶ。開いているドロワー・ダイアログ・メニューは、
 * 画面を戻る前に、これで先に閉じる（docs/screens.md の「戻る操作」）。あとから置いたものが先に受ける。
 */
@Composable
fun CloseOnBack(enabled: Boolean = true, onClose: () -> Unit) {
    closeOnBackProgress(enabled, onClose)
}

/**
 * [CloseOnBack] と同じに閉じ、戻る操作の途中の進み具合（0〜1。Android の予測型の戻る）を読む関数を返す。
 * 閉じる前に、閉じていく途中の形を見せるのに使う。指を離さずに戻したときは 0 に戻る。
 */
@Composable
fun closeOnBackProgress(enabled: Boolean = true, onClose: () -> Unit): () -> Float {
    val state = rememberNavigationEventState(NavigationEventInfo.None)
    NavigationBackHandler(state = state, isBackEnabled = enabled, onBackCompleted = onClose)
    return { (state.transitionState as? NavigationEventTransitionState.InProgress)?.latestEvent?.progress ?: 0f }
}
