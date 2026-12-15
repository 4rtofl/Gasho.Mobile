// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import kotlin.test.Test
import kotlin.test.assertEquals

/** Web の `apps/web/src/components/status-badge.tsx` の `StatusDot` の、状態と見え方の対応（Web にこの対応だけのテストは無い）。 */
class StatusDotTest {
    @Test
    fun 作業中と確認待ちは黄で広がる輪を重ね_待機中は緑_セッションが無ければ灰_分からなければ濃い灰() {
        assertEquals(StatusDotLook.Circle(DotColor.Amber500, ping = true), statusDotLook(DotStatus.Busy))
        assertEquals(StatusDotLook.Circle(DotColor.Amber500, ping = true), statusDotLook(DotStatus.Waiting))
        assertEquals(StatusDotLook.Circle(DotColor.Emerald500, ping = false), statusDotLook(DotStatus.Idle))
        assertEquals(StatusDotLook.Circle(DotColor.Neutral500, ping = false), statusDotLook(DotStatus.None))
        assertEquals(StatusDotLook.Circle(DotColor.Neutral700, ping = false), statusDotLook(DotStatus.Unknown))
        // Web が色を決めていない状態は塗らない。
        assertEquals(StatusDotLook.Circle(null, ping = false), statusDotLook(DotStatus("paused")))
    }

    @Test
    fun 読んでいない通知があれば_状態にかかわらずベル() {
        for (status in listOf(DotStatus.Busy, DotStatus.Idle, DotStatus.None, DotStatus.Unknown)) assertEquals(StatusDotLook.Bell, statusDotLook(status, unread = true))
        assertEquals(StatusDotLook.Bell, statusDotLook(Dot(DotStatus.Unknown, unread = true)))
    }
}
