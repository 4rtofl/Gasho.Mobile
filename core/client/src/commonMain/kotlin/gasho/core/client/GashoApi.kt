// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import gasho.core.protocol.DeviceInfo
import gasho.core.protocol.DeviceKind
import gasho.core.protocol.GashoJson
import gasho.core.protocol.PairRequest
import gasho.core.protocol.PairResponse
import gasho.core.protocol.PairingCode
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** `/api/…` の答えがエラーだった（Web の `ApiError`）。 */
class ApiException(val status: Int, message: String) : Exception(message)

/** Gasho サーバーの `/api/…`（Web の `lib/api.ts`）。つながらないときは例外を出す。 */
interface HubApi {
    /** 登録した端末。この端末が登録されていなければ null。 */
    suspend fun me(): DeviceInfo?

    /** 登録のコードでこの端末を登録する。Gasho サーバーが `Set-Cookie` で渡した Cookie の値も返す。 */
    suspend fun pair(code: String, name: String): Paired

    suspend fun listDevices(): List<DeviceInfo>

    suspend fun createPairingCode(): PairingCode

    suspend fun renameDevice(id: String, name: String)

    suspend fun revokeDevice(id: String)

    /** この端末の登録を取り消す。 */
    suspend fun unregisterThisDevice()

    /** `POST /api/pair` の答え。 */
    data class Paired(val response: PairResponse, val registration: Registration)
}

/**
 * [HubApi] を Ktor で呼ぶ。状態を変える呼び出しは JSON で送る（Gasho サーバーが求める）。
 * [cookie] があれば `Cookie: gasho_device=…` を付ける。つながらないときは Ktor の例外がそのまま出る。
 */
class GashoApi(private val http: HttpClient, val server: GashoServer, private val cookie: String?) : HubApi {
    override suspend fun me(): DeviceInfo? = try {
        call(HttpMethod.Get, "/api/me", DeviceInfo.serializer())
    } catch (e: ApiException) {
        if (e.status == 401) null else throw e
    }

    override suspend fun pair(code: String, name: String): HubApi.Paired {
        val response = send(HttpMethod.Post, "/api/pair", GashoJson.encodeToString(PairRequest.serializer(), PairRequest(code, DeviceKind.Browser, name)))
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw errorOf(response, text)
        val cookie = response.headers.getAll(HttpHeaders.SetCookie).orEmpty().firstNotNullOfOrNull(::deviceCookieOf)
            ?: throw ApiException(response.status.value, "Gasho サーバーが登録の Cookie を返しませんでした")
        return HubApi.Paired(GashoJson.decodeFromString(PairResponse.serializer(), text), Registration(server, cookie))
    }

    override suspend fun listDevices(): List<DeviceInfo> = call(HttpMethod.Get, "/api/devices", ListSerializer(DeviceInfo.serializer()))

    override suspend fun createPairingCode(): PairingCode = call(HttpMethod.Post, "/api/pairing-codes", PairingCode.serializer())

    override suspend fun renameDevice(id: String, name: String) {
        call(HttpMethod.Patch, "/api/devices/${id.encodeURLPathPart()}", JsonObject.serializer(), JsonObject(mapOf("name" to JsonPrimitive(name))))
    }

    override suspend fun revokeDevice(id: String) {
        call(HttpMethod.Delete, "/api/devices/${id.encodeURLPathPart()}", JsonObject.serializer())
    }

    override suspend fun unregisterThisDevice() {
        call(HttpMethod.Post, "/api/logout", JsonObject.serializer())
    }

    private suspend fun <T> call(method: HttpMethod, path: String, answer: DeserializationStrategy<T>, body: JsonObject? = null): T {
        val response = send(method, path, if (method == HttpMethod.Get) null else GashoJson.encodeToString(JsonObject.serializer(), body ?: JsonObject(emptyMap())))
        val text = response.bodyAsText()
        if (!response.status.isSuccess()) throw errorOf(response, text)
        // 答えが JSON でなければ、Web と同じく空のオブジェクトとして読む。
        val json = runCatching { GashoJson.parseToJsonElement(text) }.getOrElse { JsonObject(emptyMap()) }
        return GashoJson.decodeFromJsonElement(answer, json)
    }

    private suspend fun send(method: HttpMethod, path: String, body: String?): HttpResponse = http.request(server.http(path)) {
        this.method = method
        cookie?.let { header(HttpHeaders.Cookie, "${Registration.COOKIE_NAME}=$it") }
        if (body != null) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
    }

    private fun errorOf(response: HttpResponse, text: String): ApiException {
        val error = runCatching { GashoJson.parseToJsonElement(text) as? JsonObject }.getOrNull()?.get("error")
        val message = (error as? JsonPrimitive)?.contentOrNull ?: response.status.description
        return ApiException(response.status.value, message)
    }
}

/** `Set-Cookie` の 1 行から `gasho_device` の値を取り出す。 */
internal fun deviceCookieOf(setCookie: String): String? {
    val first = setCookie.substringBefore(';').trim()
    val (name, value) = first.split('=', limit = 2).takeIf { it.size == 2 } ?: return null
    return value.takeIf { name.trim() == Registration.COOKIE_NAME && it.isNotEmpty() }
}

/** `/api/…` のエラーを、画面に出す日本語にする（Web の `errorText`。「このブラウザ」は「この端末」にした）。 */
fun apiErrorText(e: Throwable): String {
    if (e is ApiException) {
        if (e.status == 429) return "試行が多すぎます。数分待ってから、もう一度入力してください。"
        if ("code" in (e.message ?: "")) return "コードが正しくないか、使用済みか、期限が切れています。"
        if (e.status == 401) return "この端末は登録されていません。"
        return "エラー（${e.status}）：${e.message}"
    }
    return "Gasho サーバーにつながりません。"
}
