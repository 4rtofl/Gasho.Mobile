package gasho.core.client

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.WebSockets

/**
 * gasho-hub と話す HTTP の client。engine は target ごとに入れたもの（Android・デスクトップは OkHttp、iOS は Darwin）を使う。
 * HTTP のエラーは例外にせず、呼ぶ側が状態の番号で分ける（Web の `lib/api.ts` と同じ）。
 */
fun gashoHttpClient(): HttpClient = HttpClient {
    expectSuccess = false
    followRedirects = false
    install(WebSockets)
}
