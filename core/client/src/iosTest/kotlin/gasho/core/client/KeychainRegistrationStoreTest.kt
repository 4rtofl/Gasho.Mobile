// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.KeychainSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** iOS で、Keychain に置いた登録を、作り直した保存先から読めるか（アプリを起動し直したとき）。シミュレーターで流す。 */
@OptIn(ExperimentalSettingsImplementation::class)
class KeychainRegistrationStoreTest {
    /** アプリの値と分ける。 */
    private val service = "io.github.fourrtofl.gasho.registration.test"
    private val registration = Registration(GashoServer.parse("http://100.64.0.1:7740")!!, "d1.secret-token")

    @BeforeTest
    @AfterTest
    fun clear() {
        KeychainSettings(service).clear()
    }

    @Test
    fun 置いた登録を_作り直した保存先から読める() = runTest {
        KeychainRegistrationStore(service).write(registration)
        assertEquals(registration, KeychainRegistrationStore(service).read())
    }

    @Test
    fun 消したら読めない() = runTest {
        KeychainRegistrationStore(service).write(registration)
        KeychainRegistrationStore(service).clear()
        assertNull(KeychainRegistrationStore(service).read())
    }

    @Test
    fun 読めない値は_登録が無いとして読む() = runTest {
        KeychainSettings(service).putString("registration", "読めない値")
        assertNull(KeychainRegistrationStore(service).read())
    }
}
