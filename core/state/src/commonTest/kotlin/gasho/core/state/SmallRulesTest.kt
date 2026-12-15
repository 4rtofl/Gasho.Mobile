// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.protocol.TokenDay
import gasho.core.testing.FakeHub.Companion.machine
import gasho.core.testing.FakeHub.Companion.session
import kotlin.test.Test
import kotlin.test.assertEquals

/** Web の `apps/web/test/sessions.test.ts`・`token-heatmap.test.tsx` の写し。 */
class SmallRulesTest {
    @Test
    fun 始めたばかりのセッションは_working_server_が一覧に載せるか_30_秒たつまで始めている() {
        var s = AppState().rememberStarting("mac", "new", 1_000).rememberStarting("mac", "late", 1_000)
        assertEquals(true, s.isStarting("mac", "new", 2_000))
        assertEquals(false, s.isStarting("ubuntu", "new", 2_000))
        assertEquals(true, s.isStarting("mac", "late", 30_999))
        assertEquals(false, s.isStarting("mac", "late", 31_000))
        s = s.forgetStarting(machine("mac", sessions = listOf(session("new"))))
        assertEquals(false, s.isStarting("mac", "new", 2_000))
    }

    @Test
    fun 日ごとのトークンは_その日の新しい合計で置き換える() {
        val merged = mergeTokenDays(listOf(TokenDay("2026-11-17", 1), TokenDay("2026-11-18", 5)), listOf(TokenDay("2026-11-18", 9)))
        assertEquals(listOf(TokenDay("2026-11-17", 1), TokenDay("2026-11-18", 9)), merged)
    }

    @Test
    fun トークンの日は日本時間の0時で区切る() {
        // Web の `test/token-heatmap.test.tsx` の例。
        assertEquals("2026-11-17", tokenDayOf(1_794_927_599_000L)) // 2026-11-17T14:59:59Z
        assertEquals("2026-11-18", tokenDayOf(1_794_927_600_000L)) // 2026-11-17T15:00:00Z
        assertEquals("1970-01-01", tokenDayOf(0L))
        assertEquals("1969-12-31", tokenDayOf(-JST_HOURS * 3_600_000L - 1))
    }

    @Test
    fun working_server_ごとの日を足し合わせて古い日から並べる() {
        val days = mapOf(
            "a" to listOf(TokenDay("2026-11-18", 5), TokenDay("2026-11-17", 1)),
            "b" to listOf(TokenDay("2026-11-18", 7)),
        )
        assertEquals(listOf(TokenDay("2026-11-17", 1), TokenDay("2026-11-18", 12)), sumTokenDays(days))
        assertEquals(emptyList(), sumTokenDays(emptyMap()))
    }

    @Test
    fun 名前は大文字と小文字を区別せずに並べる() {
        assertEquals(listOf("alpha", "Beta", "gamma", "Gamma"), listOf("gamma", "Beta", "Gamma", "alpha").sortedWith(NAME_ORDER))
    }
}

private const val JST_HOURS = 9L
