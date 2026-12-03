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
    fun 名前は大文字と小文字を区別せずに並べる() {
        assertEquals(listOf("alpha", "Beta", "gamma", "Gamma"), listOf("gamma", "Beta", "Gamma", "alpha").sortedWith(NAME_ORDER))
    }
}
