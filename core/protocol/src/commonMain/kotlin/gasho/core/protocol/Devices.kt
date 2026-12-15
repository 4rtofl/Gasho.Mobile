// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable

// Gasho サーバーに登録したもの（ブラウザー、working server、Senju）。`/api/…` で使う。

@Serializable
data class DeviceInfo(
    val id: String,
    val kind: DeviceKind,
    val name: String,
    val createdAt: RoundedLong,
    val lastSeenAt: RoundedLong? = null,
    val current: Boolean? = null,
)

/** `POST /api/pair` に送るもの（`PairRequest`）。 */
@Serializable
data class PairRequest(
    val code: String,
    val kind: DeviceKind,
    val name: String,
)

/** `POST /api/pair` の答え（`PairResponse`）。ブラウザーには `token` を返さず、Cookie で渡す。 */
@Serializable
data class PairResponse(
    val deviceId: String,
    val name: String,
    val token: String? = null,
)

/** `POST /api/pairing-codes` の答え（`PairingCode`）。 */
@Serializable
data class PairingCode(
    val code: String,
    val expiresAt: RoundedLong,
)
