// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import gasho.core.protocol.GashoJson
import kotlinx.serialization.Serializable

/**
 * この端末の登録: つなぐ Gasho サーバーと、`POST /api/pair` で受け取った Cookie `gasho_device` の値。
 * Web の画面は Cookie をブラウザーに任せるが、アプリは自分で持ち、`/api/…` と `/ws/client` に付ける（docs/decisions.md）。
 */
data class Registration(val server: GashoServer, val cookie: String) {
    override fun toString(): String = "Registration($server)"

    /** 保存先に置く文字。 */
    fun encode(): String = GashoJson.encodeToString(Stored.serializer(), Stored(server.toString(), cookie))

    @Serializable
    private data class Stored(val server: String, val cookie: String)

    companion object {
        const val COOKIE_NAME = "gasho_device"

        /** [encode] した文字を読む。読めないときは null。 */
        fun decode(text: String): Registration? {
            val stored = runCatching { GashoJson.decodeFromString(Stored.serializer(), text) }.getOrNull() ?: return null
            val server = GashoServer.parse(stored.server) ?: return null
            return Registration(server, stored.cookie)
        }
    }
}

/** 登録を置く所。iOS は Keychain、Android は Keystore の鍵で暗号化した値、デスクトップはファイル（docs/decisions.md）。 */
interface RegistrationStore {
    suspend fun read(): Registration?

    suspend fun write(registration: Registration)

    suspend fun clear()
}

/** メモリだけに置く登録。テストで使う。 */
class MemoryRegistrationStore(private var registration: Registration? = null) : RegistrationStore {
    override suspend fun read(): Registration? = registration

    override suspend fun write(registration: Registration) {
        this.registration = registration
    }

    override suspend fun clear() {
        registration = null
    }
}
