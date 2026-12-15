// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.json.Json

/**
 * gasho-hub とやりとりする JSON の読み書きの決まり（4rtofl/Gasho.Mobile#2 の受ける側の決まり）。
 *
 * - 知らないフィールドは読み飛ばす。
 * - 省けるフィールドは、無いときに null（または既定の値）で読み、書くときは null を書かない。
 *   「無い」は null、「空の配列」は空のリストのまま読むので、2 つを分けられる。
 */
val GashoJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = false
    isLenient = false
}
