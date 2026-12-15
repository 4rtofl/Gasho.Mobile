// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.websocket.WebSockets

/**
 * gasho-hub と話す HTTP の client。engine は target ごと（Android・デスクトップは OkHttp、iOS は Darwin）。
 * HTTP のエラーは例外にせず、呼ぶ側が状態の番号で分ける（Web の `lib/api.ts` と同じ）。
 * Cookie `gasho_device` はアプリが自分で持って付けるので、engine には Cookie を覚えさせない。
 */
fun gashoHttpClient(): HttpClient = platformHttpClient {
    expectSuccess = false
    followRedirects = false
    install(WebSockets)
}

/** target の engine で、受け取った Cookie を覚えずに送らない client を作る。 */
internal expect fun platformHttpClient(config: HttpClientConfig<*>.() -> Unit): HttpClient
