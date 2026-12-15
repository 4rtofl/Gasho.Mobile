// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import android.content.Context
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** Android で、Keystore の鍵で暗号化して置いた登録を、作り直した保存先から読めるか（アプリを起動し直したとき）。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class KeystoreRegistrationStoreTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val registration = Registration(GashoServer.parse("http://100.64.0.1:7740")!!, "d1.secret-token")

    @Before
    fun installKeyStore() {
        FakeAndroidKeyStore.install()
        FakeAndroidKeyStore.keys.clear()
    }

    @Test
    fun 置いた登録を_作り直した保存先から読める() = runTest {
        KeystoreRegistrationStore(context).write(registration)
        assertEquals(registration, KeystoreRegistrationStore(context).read())
    }

    @Test
    fun 置いた値は暗号化してあり_Cookie_の値がそのまま残らない() = runTest {
        KeystoreRegistrationStore(context).write(registration)
        val stored = context.getSharedPreferences("gasho.registration", Context.MODE_PRIVATE).all.values.joinToString()
        assertFalse("secret-token" in stored, stored)
        assertFalse("100.64.0.1" in stored, stored)
    }

    @Test
    fun 消したら読めない() = runTest {
        KeystoreRegistrationStore(context).write(registration)
        KeystoreRegistrationStore(context).clear()
        assertNull(KeystoreRegistrationStore(context).read())
    }

    @Test
    fun 鍵が消えたら_登録が無いとして読む() = runTest {
        KeystoreRegistrationStore(context).write(registration)
        FakeAndroidKeyStore.keys.clear()
        assertNull(KeystoreRegistrationStore(context).read())
    }
}
