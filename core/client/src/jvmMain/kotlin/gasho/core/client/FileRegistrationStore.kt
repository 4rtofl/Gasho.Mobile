// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.attribute.PosixFilePermission

/** デスクトップ（手元で確かめるためだけのもの）で、登録をファイルに置く。持ち主だけが読める。 */
class FileRegistrationStore(private val file: Path = defaultFile()) : RegistrationStore {
    override suspend fun read(): Registration? = withContext(Dispatchers.IO) {
        if (Files.exists(file)) Registration.decode(Files.readString(file)) else null
    }

    override suspend fun write(registration: Registration): Unit = withContext(Dispatchers.IO) {
        Files.createDirectories(file.parent)
        if (!Files.exists(file)) Files.createFile(file)
        try {
            Files.setPosixFilePermissions(file, setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE))
        } catch (e: UnsupportedOperationException) {
            // POSIX の権限が無いファイルシステム（Windows）では、そのままにする。
        }
        Files.writeString(file, registration.encode())
    }

    override suspend fun clear(): Unit = withContext(Dispatchers.IO) {
        Files.deleteIfExists(file)
    }

    private companion object {
        fun defaultFile(): Path = Paths.get(System.getProperty("user.home"), ".gasho-mobile", "registration.json")
    }
}
