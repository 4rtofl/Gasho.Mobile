// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.encodedPath
import io.ktor.http.parseUrl

/**
 * つなぐ Gasho サーバー（gasho-hub）の場所。登録の画面で入れてもらった文字から作る。
 * Web の画面は配られた場所（`location.origin`）に話しかけるので、アプリはその origin を持つ。
 */
class GashoServer private constructor(val origin: Url) {
    /** `/api/...` などの HTTP の URL。 */
    fun http(path: String): Url = URLBuilder(origin).apply { encodedPath = path }.build()

    /**
     * 画面の WebSocket（`/ws/client`）の URL。http は ws、https は wss にする。
     * 操作の記録は最新の分だけを頼み、指示は Gasho サーバーが送る時刻（`sentAt`）から数える。古い Gasho サーバーは引数を見ずに 48 時間分を送る。
     */
    fun webSocket(): Url = URLBuilder(origin).apply {
        protocol = if (origin.protocol == URLProtocol.HTTPS) URLProtocol.WSS else URLProtocol.WS
        encodedPath = "/ws/client"
        parameters.append("operations", "latest")
    }.build()

    override fun toString(): String = origin.toString()
    override fun equals(other: Any?): Boolean = other is GashoServer && other.origin == origin
    override fun hashCode(): Int = origin.hashCode()

    companion object {
        /**
         * 入れた文字を Gasho サーバーの origin にする。読めないときは null。
         * - 前後の空白は除く。`http://`・`https://` が無ければ `http://` を付ける（多くは Tailscale の IP に http でつなぐ）。
         * - パス・クエリ・`#` 以降は捨てる。
         */
        fun parse(text: String): GashoServer? {
            val trimmed = text.trim()
            if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
            val withScheme = if ("://" in trimmed) trimmed else "http://$trimmed"
            val url = parseUrl(withScheme) ?: return null
            if (url.protocol != URLProtocol.HTTP && url.protocol != URLProtocol.HTTPS) return null
            if (url.host.isEmpty()) return null
            val origin = URLBuilder(protocol = url.protocol, host = url.host, port = url.specifiedPort).build()
            return GashoServer(origin)
        }
    }
}
