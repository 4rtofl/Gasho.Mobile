// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FileRegistrationStoreTest {
    private val dir = Files.createTempDirectory("gasho-registration")
    private val file = dir.resolve("mobile/registration.json")
    private val registration = Registration(GashoServer.parse("100.64.0.1:7740")!!, "d1.secret")

    @AfterTest
    fun cleanUp() {
        dir.toFile().deleteRecursively()
    }

    @Test
    fun 書いた登録を読み戻し_持ち主だけが読めるようにする() = runTest {
        val store = FileRegistrationStore(file)
        assertNull(store.read())

        store.write(registration)

        assertEquals(registration, FileRegistrationStore(file).read())
        assertEquals(setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE), Files.getPosixFilePermissions(file))
    }

    @Test
    fun 消したら登録は無い() = runTest {
        val store = FileRegistrationStore(file)
        store.write(registration)

        store.clear()

        assertNull(store.read())
    }

    @Test
    fun 読めない値は登録が無いものとして読む() = runTest {
        Files.createDirectories(file.parent)
        file.writeText("{壊れた")

        assertNull(FileRegistrationStore(file).read())
    }
}
