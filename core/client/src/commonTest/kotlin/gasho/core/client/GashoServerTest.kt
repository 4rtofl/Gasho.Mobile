// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GashoServerTest {
    private fun origin(text: String) = GashoServer.parse(text)?.toString()

    @Test
    fun 入れた文字を_origin_にする() {
        assertEquals("http://100.64.1.2:7740", origin("100.64.1.2:7740"))
        assertEquals("http://100.64.1.2:7740", origin("  http://100.64.1.2:7740/  "))
        assertEquals("https://gasho.example.ts.net", origin("https://gasho.example.ts.net/#/s/m/s"))
        assertEquals("http://mac-studio:7740", origin("mac-studio:7740/api/me?x=1"))
    }

    @Test
    fun 読めない文字は_null_にする() {
        assertNull(origin(""))
        assertNull(origin("   "))
        assertNull(origin("ftp://100.64.1.2"))
        assertNull(origin("100.64.1.2 7740"))
    }

    @Test
    fun API_と_WebSocket_の_URL_を作る() {
        val http = GashoServer.parse("100.64.1.2:7740")!!
        assertEquals("http://100.64.1.2:7740/api/pair", http.http("/api/pair").toString())
        assertEquals("ws://100.64.1.2:7740/ws/client?operations=latest", http.webSocket().toString())
        val https = GashoServer.parse("https://gasho.example.ts.net")!!
        assertEquals("wss://gasho.example.ts.net/ws/client?operations=latest", https.webSocket().toString())
    }

    @Test
    fun この_target_の_engine_で_client_を作れる() {
        gashoHttpClient().close()
    }
}
