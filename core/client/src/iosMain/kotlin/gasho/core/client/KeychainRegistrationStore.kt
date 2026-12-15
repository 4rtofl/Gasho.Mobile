// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.KeychainSettings

/** iOS で、登録を Keychain に置く（multiplatform-settings の KeychainSettings、docs/decisions.md）。 */
@OptIn(ExperimentalSettingsImplementation::class)
class KeychainRegistrationStore(service: String = "io.github.fourrtofl.gasho.registration") : RegistrationStore {
    private val keychain = KeychainSettings(service)

    override suspend fun read(): Registration? = keychain.getStringOrNull(KEY)?.let(Registration::decode)

    override suspend fun write(registration: Registration) {
        keychain.putString(KEY, registration.encode())
    }

    override suspend fun clear() {
        keychain.remove(KEY)
    }

    private companion object {
        const val KEY = "registration"
    }
}
