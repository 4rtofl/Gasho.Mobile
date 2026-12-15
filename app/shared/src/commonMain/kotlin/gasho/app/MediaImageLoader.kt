// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.intercept.Interceptor
import coil3.network.httpHeaders
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.ImageResult
import gasho.core.client.Registration
import gasho.core.client.RegistrationStore
import gasho.core.client.gashoHttpClient
import io.ktor.http.HttpHeaders

/**
 * Claude が送った画像を、Gasho サーバーの `/media/…` から読む Coil の ImageLoader。Web の画面はブラウザーが Cookie を付けるが、
 * アプリは登録の Cookie `gasho_device` を自分で付ける（docs/decisions.md）。画像は端末の記憶域に残さない（いつも今のファイルを読む）。
 */
internal fun mediaImageLoader(context: PlatformContext, registrations: RegistrationStore?): ImageLoader =
    ImageLoader.Builder(context)
        .components {
            add(KtorNetworkFetcherFactory(httpClient = { gashoHttpClient() }))
            if (registrations != null) add(DeviceCookie(registrations))
        }
        .diskCache(null)
        .build()

/** 登録した Gasho サーバーへの読み込みにだけ、登録の Cookie を付ける。 */
private class DeviceCookie(private val registrations: RegistrationStore) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val url = chain.request.data as? String ?: return chain.proceed()
        val cookie = registrations.read()?.cookieFor(url) ?: return chain.proceed()
        val headers = chain.request.httpHeaders.newBuilder()
            .set(HttpHeaders.Cookie, "${Registration.COOKIE_NAME}=$cookie")
            .build()
        return chain.withRequest(chain.request.newBuilder().httpHeaders(headers).build()).proceed()
    }
}

/** [url] が登録した Gasho サーバーのものなら、付ける Cookie の値。ほかの所には付けない。 */
internal fun Registration.cookieFor(url: String): String? = cookie.takeIf { url.startsWith(server.toString().trimEnd('/') + "/") }
