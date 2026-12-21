// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Web の `apps/web/test/order.test.ts` と、`test/token-heatmap.test.tsx` のタイルの並びの例の写し。保存の読み書きは Web にテストが無いので足した。 */
class OrderTest {
    private val tiles = listOf("busy", "waiting", "idle", "sent", "sessions", "notifications")

    @Test
    fun タイルはドラッグするまで既定の並び() {
        assertEquals(tiles, arrangeTiles(tiles, null))
        assertEquals(
            listOf("sessions", "busy", "waiting", "idle", "sent", "notifications"),
            arrangeTiles(tiles, listOf("sessions", "busy", "waiting", "idle", "sent", "notifications")),
        )
    }

    @Test
    fun 保存した並びに無いタイルは既定で前にあるタイルの後ろに置き_もう無いidは外す() {
        // "idle" は保存したあとに足したタイル、"old" は無くなったタイル。2 度目の id は 1 つと数える。
        assertEquals(
            listOf("notifications", "waiting", "idle", "busy", "sent", "sessions"),
            arrangeTiles(tiles, listOf("notifications", "waiting", "old", "busy", "sent", "sessions", "busy")),
        )
        // 先頭のタイルが無ければ、先頭に置く。
        assertEquals(listOf("a", "c", "b"), arrangeTiles(listOf("a", "b", "c"), listOf("c", "b")))
        // タイルが足される前に並びを保存した端末にも、そのタイルを出す。
        val home = listOf("tokens", "tokenBreakdown", "tokenHeatmap", "operations")
        assertEquals(listOf("operations", "tokenBreakdown", "tokenHeatmap", "tokens"), arrangeTiles(home, listOf("operations", "tokenBreakdown", "tokens")))
    }

    @Test
    fun sameOrder_は_id_を_1_つずつ比べる() {
        assertEquals(true, sameOrder(listOf("a", "b"), listOf("a", "b")))
        assertEquals(false, sameOrder(listOf("a", "b"), listOf("b", "a")))
        assertEquals(false, sameOrder(listOf("a"), listOf("a", "b")))
    }

    @Test
    fun ドラッグした並びは残り_そのあとに始めたものは最後に使った順で先に来る() {
        val byLastUse = listOf("new2", "s3", "new1", "s1", "s2")
        assertEquals(byLastUse, arrangeSessions(byLastUse, null))
        assertEquals(listOf("new2", "new1", "s1", "s2", "s3"), arrangeSessions(byLastUse, listOf("s1", "gone", "s2", "s3")))
    }

    // 4rtofl/Gasho.Epic#801: 固定を断られたタブを、待つあいだにほかのタブを固定した並びの中で戻す。
    @Test
    fun 戻したタブは前に後ろにあったタブの前に置き_ほかはそのあとに動いた順のまま() {
        assertEquals(listOf("b", "a", "c", "d"), putBack(listOf("c", "b", "a", "d"), "c", listOf("a", "b", "c", "d")))
        // 後ろにあったタブが無ければ、その次のタブの前。1 つも無ければ最後。
        assertEquals(listOf("a", "b", "d", "e"), putBack(listOf("b", "a", "d", "e"), "b", listOf("a", "b", "c", "d", "e")))
        assertEquals(listOf("a", "b"), putBack(listOf("b", "a"), "b", listOf("a", "b", "c")))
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
