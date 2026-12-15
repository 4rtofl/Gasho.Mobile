// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptPage
import gasho.core.protocol.TranscriptRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** Web の `apps/web/test/transcript-page.test.ts` の写し。 */
class TranscriptPagesTest {
    private val t0 = Instant.parse("2026-11-17T00:00:00Z")

    private fun entry(i: Int) = TranscriptEntry(
        uuid = "u$i",
        ts = (t0 + i.seconds).toString(),
        role = TranscriptRole.User,
        blocks = listOf(TranscriptBlock.Text("#$i")),
    )

    private fun range(from: Int, to: Int): List<TranscriptEntry> = (from until to).map(::entry)

    private fun uuids(entries: List<TranscriptEntry>): List<String> = entries.map { it.uuid }

    private fun loading(entries: List<TranscriptEntry>, start: Int, total: Int) = TranscriptState(entries, start, total, loading = true)

    @Test
    fun つなぎ直したあとの最新のページは_さかのぼって読んだ古い発言を残す() {
        // 100–259 を読み込んである（上へさかのぼって古いページを読んだ）。切れているあいだに 10 届いた。
        val t = takePage(loading(range(100, 260), 100, 260), TranscriptPage(range(190, 270), 190, 270))
        assertEquals(uuids(range(100, 270)), uuids(t.entries))
        assertEquals(100, t.start)
        assertEquals(270, t.total)
        assertEquals(false, t.loading)
    }

    @Test
    fun 最新のページは_読み込んである発言のすぐあとにつながる() {
        val t = takePage(loading(range(100, 190), 100, 190), TranscriptPage(range(190, 270), 190, 270))
        assertEquals(uuids(range(100, 270)), uuids(t.entries))
        assertEquals(100, t.start)
    }

    @Test
    fun 読み込んである発言まで届かない最新のページは_それに代わる() {
        // そのあいだに 1 ページより多く届いた。古い発言を残すと、あいだが抜ける。
        val t = takePage(loading(range(100, 180), 100, 180), TranscriptPage(range(190, 270), 190, 270))
        assertEquals(uuids(range(190, 270)), uuids(t.entries))
        assertEquals(190, t.start)
    }

    @Test
    fun 読み込んだ番号がずれていても_最新のページは最初の発言でつながる() {
        // 読み込んである発言から 1 つ欠けているので、そのあとの番号が 1 つ少ない。
        val loaded = range(100, 150) + range(151, 261)
        val t = takePage(loading(loaded, 100, 259), TranscriptPage(range(190, 270), 190, 270))
        assertEquals(uuids(range(100, 150) + range(151, 270)), uuids(t.entries))
    }

    @Test
    fun 最新のページを読んだあとに届いた発言は_その下に残る() {
        val t = takePage(loading(range(100, 272), 100, 272), TranscriptPage(range(190, 270), 190, 270))
        assertEquals(uuids(range(100, 272)), uuids(t.entries))
        assertEquals(272, t.total)
    }

    @Test
    fun uuid_の無い発言で始まる最新のページでも_同じ発言を_2_度出さない() {
        // 読み込んである発言から 2 つ欠けている。番号で置くと、ページが 2 つ先から始まってしまう。
        val plain = entry(190).copy(uuid = "")
        val loaded = range(100, 150) + range(152, 190) + plain + range(191, 262)
        val t = takePage(loading(loaded, 100, 260), TranscriptPage(listOf(plain) + range(191, 270), 190, 270))
        assertEquals(uuids(range(100, 150) + range(152, 190) + plain + range(191, 270)), uuids(t.entries))
    }

    @Test
    fun 最新のページより前に届いた発言では_読み込んである発言につながない() {
        // 100–189 を読み込み、190–268 は切れているあいだに逃し、269–271 はページ（192–271）より前に届いた。
        val loaded = range(100, 190) + range(269, 272)
        val t = takePage(loading(loaded, 100, 193), TranscriptPage(range(192, 272), 192, 272))
        assertEquals(uuids(range(192, 272)), uuids(t.entries))
        assertEquals(192, t.start)
    }

    @Test
    fun 最新のページを読んだあとに届いた発言では_読み込んである発言につながない() {
        // 100–189 を読み込み、190–270 は切れているあいだに逃し、271 はページ（191–270）を読んだあとに届いた。
        val loaded = range(100, 190) + entry(271)
        val t = takePage(loading(loaded, 100, 191), TranscriptPage(range(191, 271), 191, 271))
        assertEquals(uuids(range(191, 272)), uuids(t.entries))
        assertEquals(191, t.start)
    }

    @Test
    fun 古いページは_読み込んである発言の上に置く() {
        val t = takePage(TranscriptState(range(100, 180), 100, 180), TranscriptPage(range(20, 100), 20, 180))
        assertEquals(uuids(range(20, 180)), uuids(t.entries))
        assertEquals(20, t.start)
    }
}
