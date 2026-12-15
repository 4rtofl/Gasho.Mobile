// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app

import gasho.core.client.ApiException
import gasho.core.client.GashoServer
import gasho.core.client.MemoryRegistrationStore
import gasho.core.client.Registration
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.readByteArray
import kotlinx.io.writeString
import java.io.File
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ShareSentFileTest {
    private val folder = Path(SystemTemporaryDirectory, "gasho-share-test-${Random.nextLong().toULong()}")
    private val shown = mutableListOf<Pair<Path, String?>>()
    private val sheet = object : ShareSheet {
        override val folder: Path = this@ShareSentFileTest.folder

        override fun show(file: Path, type: String?) {
            shown += file to type
        }
    }
    private val registrations = MemoryRegistrationStore(Registration(GashoServer.parse("http://100.64.0.1:7740")!!, "d1.secret"))
    private val requests = mutableListOf<HttpRequestData>()

    private fun http(bytes: ByteArray, type: String = "application/octet-stream", status: HttpStatusCode = HttpStatusCode.OK): () -> HttpClient = {
        HttpClient(
            MockEngine { request ->
                requests += request
                respond(bytes, status, headersOf(HttpHeaders.ContentType, type))
            },
        ) { expectSuccess = false }
    }

    private fun read(path: Path): ByteArray = SystemFileSystem.source(path).buffered().use { it.readByteArray() }

    @AfterTest
    fun cleanUp() {
        File(folder.toString()).deleteRecursively()
    }

    @Test
    fun 登録の_Cookie_を付けて取り_元と同じ中身を名前のまま共有シートに渡す() = runTest {
        val bytes = Random(73).nextBytes(200_000)
        val url = "http://100.64.0.1:7740/media/m-1/s-1?path=%2Fout%2Freport.zip"

        shareMedia(registrations, sheet, url, "report.zip", http(bytes))

        val (file, type) = shown.single()
        assertEquals(Path(folder, "report.zip"), file)
        assertEquals("application/octet-stream", type)
        assertContentEquals(bytes, read(file))
        assertEquals("gasho_device=d1.secret", requests.single().headers[HttpHeaders.Cookie])
    }

    @Test
    fun 前に渡したファイルは消す() = runTest {
        SystemFileSystem.createDirectories(Path(folder, "old"))
        SystemFileSystem.sink(Path(folder, "old", "a.txt")).buffered().use { it.writeString("old") }
        SystemFileSystem.sink(Path(folder, "before.pdf")).buffered().use { it.writeString("old") }

        shareMedia(registrations, sheet, "http://100.64.0.1:7740/media/m-1/s-1?path=%2Fout%2Fdemo.mp4", "demo.mp4", http(byteArrayOf(1, 2, 3), "video/mp4"))

        assertEquals(listOf(Path(folder, "demo.mp4")), SystemFileSystem.list(folder))
        assertEquals("video/mp4", shown.single().second)
    }

    @Test
    fun 登録した_Gasho_サーバーでなければ_Cookie_を付けない() = runTest {
        shareMedia(registrations, sheet, "http://100.64.0.2:7740/media/m-1/s-1?path=%2Fout%2Fa.zip", "a.zip", http(byteArrayOf(1)))
        assertNull(requests.single().headers[HttpHeaders.Cookie])
    }

    @Test
    fun 断られたら共有シートを出さない() = runTest {
        val e = assertFailsWith<ApiException> {
            shareMedia(
                registrations,
                sheet,
                "http://100.64.0.1:7740/media/m-1/s-1?path=%2Fetc%2Fpasswd",
                "passwd",
                http("この会話で Claude が送ったファイルではありません。".encodeToByteArray(), "text/plain; charset=utf-8", HttpStatusCode.NotFound),
            )
        }
        assertEquals("この会話で Claude が送ったファイルではありません。", e.message)
        assertTrue(shown.isEmpty())
    }

    @Test
    fun 名前は区切りと制御文字を除き_名前にならなければ_file() {
        assertEquals("仕様書 v2.pdf", sharedFileName("仕様書 v2.pdf"))
        assertEquals("a_b_c.txt", sharedFileName("a/b\\c.txt"))
        assertEquals("a_b", sharedFileName("a\nb"))
        assertEquals("file", sharedFileName(".."))
        assertEquals("file", sharedFileName(" "))
    }
}
