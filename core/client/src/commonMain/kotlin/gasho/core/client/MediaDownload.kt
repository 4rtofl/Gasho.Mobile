// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import kotlinx.io.Sink
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

/**
 * Claude が送ったファイルを、Gasho サーバーの `/media/…`（[url]）から読み、[into] に書く。[cookie] があれば
 * `Cookie: gasho_device=…` を付ける（画像を出すときと同じ）。返すのは Gasho サーバーが言うファイルの種類（`Content-Type` の
 * 引数を除いたもの。無ければ null）。
 * Gasho サーバーが断ったら [ApiException]（理由は、Gasho サーバーと working server が返した文）、途中で切れたら Ktor の例外を出し、
 * 書きかけの [into] は消す。大きい動画もあるので、読んだ分ずつ書き、全部をメモリーに置かない。
 */
suspend fun downloadMedia(http: HttpClient, url: String, cookie: String?, into: Path): String? =
    http.prepareGet(url) {
        cookie?.let { header(HttpHeaders.Cookie, "${Registration.COOKIE_NAME}=$it") }
    }.execute { response ->
        if (!response.status.isSuccess()) {
            val text = runCatching { response.bodyAsText() }.getOrDefault("").trim()
            throw ApiException(response.status.value, text.ifEmpty { response.status.description })
        }
        val channel = response.bodyAsChannel()
        try {
            SystemFileSystem.sink(into).buffered().use { channel.copyAllTo(it) }
        } catch (e: Throwable) {
            runCatching { SystemFileSystem.delete(into, mustExist = false) }
            throw e
        }
        response.contentType()?.withoutParameters()?.toString()
    }

/**
 * channel の中身を、閉じるまで読んだ分ずつ [sink] に書く。途中で切れて理由つきで閉じたら、その理由を投げる。
 * ktor-io（3.6.2）の readAvailable は、理由つきで閉じた channel に、理由を投げずに終わり（-1）を返す（先に `awaitContent` で
 * 待ったときだけ投げる）。読み終えて次を待つ前に切れると、切れたのに取れたことになるので、終わったあとに閉じた理由を見る。
 */
internal suspend fun ByteReadChannel.copyAllTo(sink: Sink) {
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val n = readAvailable(buffer, 0, buffer.size)
        if (n == -1) break
        sink.write(buffer, 0, n)
    }
    closedCause?.let { throw it }
}
