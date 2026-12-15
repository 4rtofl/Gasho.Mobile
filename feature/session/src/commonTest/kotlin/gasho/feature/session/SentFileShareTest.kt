// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import gasho.core.client.ApiException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SentFileShareTest {
    private val zip = "http://100.64.0.1:7740/media/m-1/s-1?path=%2Fout%2Freport.zip"
    private val pdf = "http://100.64.0.1:7740/media/m-1/s-1?path=%2Fout%2Fspec.pdf"

    @Test
    fun 取っているあいだは_その_URL_を持ち_ほかを押しても取らない() = runTest {
        val done = CompletableDeferred<Unit>()
        val asked = mutableListOf<Pair<String, String>>()
        val share = SentFileShare(this) { url, name ->
            asked += url to name
            done.await()
        }

        share.share(zip, "report.zip")
        advanceUntilIdle()
        assertEquals(zip, share.busy)
        share.share(pdf, "spec.pdf")
        advanceUntilIdle()
        assertEquals(listOf(zip to "report.zip"), asked, "取っているあいだに押したものは無視する")

        done.complete(Unit)
        advanceUntilIdle()
        assertNull(share.busy)
        assertNull(share.failure)
        share.share(pdf, "spec.pdf")
        advanceUntilIdle()
        assertEquals(zip to "report.zip", asked.first())
        assertEquals(pdf to "spec.pdf", asked.last(), "終わったら、次を取る")
    }

    @Test
    fun 渡せなかったら理由を持ち_次に押したら消す() = runTest {
        var fail = true
        val share = SentFileShare(this) { _, _ -> if (fail) throw ApiException(404, "この会話で Claude が送ったファイルではありません。") }

        share.share(zip, "report.zip")
        advanceUntilIdle()
        assertNull(share.busy)
        assertEquals(ShareFailure(zip, "エラー（404）：この会話で Claude が送ったファイルではありません。"), share.failure)

        fail = false
        share.share(pdf, "spec.pdf")
        assertNull(share.failure, "押したときに消す")
        advanceUntilIdle()
        assertNull(share.failure)
    }

    @Test
    fun つながらなければ_そう言う() = runTest {
        val share = SentFileShare(this) { _, _ -> throw kotlinx.io.IOException("connection reset") }
        share.share(zip, "report.zip")
        advanceUntilIdle()
        assertEquals("Gasho サーバーにつながりません。", share.failure?.message)
    }

    @Test
    fun 画面を離れて取るのをやめたら_理由を出さない() {
        val scope = TestScope(StandardTestDispatcher())
        val share = SentFileShare(scope) { _, _ -> CompletableDeferred<Unit>().await() }
        share.share(zip, "report.zip")
        scope.advanceUntilIdle()
        scope.cancel()
        scope.advanceUntilIdle()
        assertNull(share.busy)
        assertNull(share.failure)
    }
}
