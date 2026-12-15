// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import platform.Foundation.HTTPShouldHandleCookies

/**
 * NSURLSession は、既定では `Set-Cookie` を端末の Cookie の置き場に覚え、次の要求に付ける。アプリが付けた Cookie と混ざらない
 * ように、WebSocket を含むすべての要求で止める。
 */
internal actual fun platformHttpClient(config: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(Darwin) {
    engine {
        configureRequest { HTTPShouldHandleCookies = false }
    }
    config()
}
