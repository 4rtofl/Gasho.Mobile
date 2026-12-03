package gasho.core.state.worktree

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Web の `apps/web/test/order.test.ts` のうち、セッション（ドロワーの worktree）の並びの分の写し。保存の読み書きは Web にテストが無いので足した。 */
class OrderTest {
    @Test
    fun ドラッグした並びは残り_そのあとに始めたものは最後に使った順で先に来る() {
        val byLastUse = listOf("new2", "s3", "new1", "s1", "s2")
        assertEquals(byLastUse, arrangeSessions(byLastUse, null))
        assertEquals(listOf("new2", "new1", "s1", "s2", "s3"), arrangeSessions(byLastUse, listOf("s1", "gone", "s2", "s3")))
    }

    @Test
    fun 並びを保存するとき_今出していない保存したものは出しているものの後ろに残す() {
        assertEquals(listOf("b", "a"), rememberSessions(listOf("b", "a"), null))
        assertEquals(listOf("b", "a", "offline"), rememberSessions(listOf("b", "a"), listOf("a", "offline", "b")))
        val many = List(300) { "old$it" }
        assertEquals(200, rememberSessions(listOf("a"), many).size)
        assertEquals("a", rememberSessions(listOf("a"), many)[0])
        // それより多く出しているとき: 全部を、ドラッグした順で保存し、またその順で出す。
        val shown = List(250) { "s$it" }
        val dragged = listOf(shown[249]) + shown.subList(0, 249)
        val saved = rememberSessions(dragged, many)
        assertEquals(dragged, saved)
        assertEquals(dragged, arrangeSessions(shown, saved))
    }

    @Test
    fun リポジトリ_1_つに絞り込んでドラッグしても_ほかのリポジトリの_worktree_はその場に残る() {
        assertEquals(listOf("a3", "b1", "a1", "b2", "a2"), reorderShown(listOf("a1", "b1", "a2", "b2", "a3"), listOf("a3", "a1", "a2")))
        assertEquals(listOf("b", "a"), reorderShown(listOf("a", "b"), listOf("b", "a")))
    }

    @Test
    fun 保存した並びは文字列だけの_JSON_の配列で_ほかは並びが無いとして読む() {
        val ids = listOf(worktreeKey("mac", "/src/app"), worktreeKey("pc", "/src/\"lib\""))
        assertEquals(ids, readSavedOrder(writeSavedOrder(ids)))
        assertEquals("[\"a\",\"b\"]", writeSavedOrder(listOf("a", "b")))
        assertNull(writeSavedOrder(null))
        for (bad in listOf(null, "null", "{", "[1]", "[\"a\",null]", "{\"a\":1}", "[abc]", "")) assertNull(readSavedOrder(bad), bad)
    }
}
