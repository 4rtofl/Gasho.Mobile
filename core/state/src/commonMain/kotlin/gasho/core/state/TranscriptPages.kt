// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptPage

// working server から読んだ会話のページを、読み込んである会話につなぐ（Web の `lib/transcript-page.ts`）。

/** 同じ発言か。uuid の無い発言は、どれとも同じにしない。 */
fun sameEntry(a: TranscriptEntry, b: TranscriptEntry): Boolean = a.uuid != "" && a.uuid == b.uuid

/**
 * 最新のページが、読み込んである発言（[had]。`had[0]` が [start] 番目）のどこから始まるか。uuid のある最初の発言が
 * [had] にあればそこから、無ければ番号で、[had] の中かすぐあとから。[had] より前から始まるか、もっと先から始まる
 * （そのあいだに 1 ページより多く届いた）ときは -1。
 */
private fun joinAt(had: List<TranscriptEntry>, start: Int, page: TranscriptPage): Int {
    // 読み込んだ番号はずれることがある（発言が 1 つ欠けたなど）。uuid なら、そのときも置ける。
    val k = page.entries.indexOfFirst { it.uuid != "" }
    val first = page.entries.getOrNull(k)
    val found = if (first != null) had.indexOfFirst { sameEntry(it, first) } else -1
    if (found >= 0) return maxOf(found - k, 0)
    // つなぎ直したあとに届いた発言は [had] の終わりにあり、ページにもあるか、ページより新しい。
    // それはページまで届かないので、読み込んだ数に数えない。
    val lastTs = page.entries.lastOrNull()?.ts
    val live = had.indexOfFirst { e ->
        page.entries.any { sameEntry(it, e) } || (lastTs != null && e.ts != null && e.ts!! > lastTs)
    }
    val loaded = if (live >= 0) live else had.size
    val at = page.start - start
    return if (at in 0..loaded) at else -1
}

/**
 * ページが届いたあとの会話。読み込んである会話より古いページは、その上に置く。最新のページ（会話を開いたときと、
 * つなぎ直すたびに頼む）は、それが含む発言の代わりに置く。読み手がさかのぼって読んだ古い発言は、つながるなら上に残し、
 * ページを読んだあとに届いた発言は下に残す。
 */
fun takePage(cur: TranscriptState?, page: TranscriptPage): TranscriptState {
    val had = cur?.entries.orEmpty()
    if (cur != null && had.isNotEmpty() && page.start + page.entries.size <= cur.start) {
        return TranscriptState(entries = page.entries + had, start = page.start, total = page.total)
    }
    val at = if (cur != null) joinAt(had, cur.start, page) else -1
    // [at] がまだずれていると、同じ発言が 2 度出る（同じキーで）。
    val kept = if (at > 0) had.subList(0, at).filter { e -> page.entries.none { sameEntry(it, e) } } else emptyList()
    // ページを読んだあとに届いた発言を残す。
    val extra = had.drop(maxOf(at, 0)).filter { e -> e.uuid != "" && page.entries.none { sameEntry(it, e) } }
    val lastTs = page.entries.lastOrNull()?.ts
    // ページが空（始めたばかりのセッション）なら、届いた発言はどれもページより新しい。
    val tail = if (!lastTs.isNullOrEmpty()) extra.filter { e -> !e.ts.isNullOrEmpty() && e.ts!! > lastTs } else extra
    return TranscriptState(
        entries = kept + page.entries + tail,
        start = if (cur != null && kept.isNotEmpty()) cur.start else page.start,
        total = page.total + tail.size,
    )
}
