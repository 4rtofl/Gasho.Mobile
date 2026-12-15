// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.integration

import gasho.core.client.KtorHubTransport
import gasho.core.client.MemoryRegistrationStore
import gasho.core.client.gashoHttpClient
import gasho.core.state.AppState
import gasho.core.state.AppStore
import gasho.core.state.Auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Duration.Companion.seconds

/**
 * 本物の gasho-hub と gasho-daemon を相手に、アプリの通信（`/api/pair`・`/api/me`・`/ws/client`）が通るかを見る。
 * 登録のコードでこの端末を登録し、working server の一覧（`snapshot`）が届くまで。
 */
class RegisterAndSyncTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun 登録してから_working_server_の一覧が届くまで() = runBlocking {
        GashoProcesses.start().use { gasho ->
            val http = gashoHttpClient()
            // AppStore は 1 本の thread で動かす（アプリでは画面の thread）。
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
            val registrations = MemoryRegistrationStore()
            val store = AppStore(registrations, KtorHubTransport(http), scope, decodeContext = Dispatchers.Default)
            try {
                gasho.startDaemon("integration-mac")
                scope.async { store.start() }.await()
                val unregistered = withTimeoutOrNull(10.seconds) { store.state.first { it.auth == Auth.Unregistered } }
                assertNotNull(unregistered, "登録が無いのに、登録の画面になりませんでした")

                val error = scope.async { store.pair(gasho.server, gasho.pairingCode(), "integration-phone") }.await()
                assertNull(error, "登録できませんでした")
                assertNotNull(registrations.read(), "登録を置きませんでした")

                val synced: AppState = withTimeoutOrNull(GashoProcesses.START) {
                    store.state.first { s -> s.synced && s.machines.any { it.name == "integration-mac" && it.connected } }
                } ?: fail("working server の一覧が届きませんでした: ${store.state.value.copy(transcripts = emptyMap())}")

                assertEquals(Auth.Registered, synced.auth)
                assertEquals("integration-phone", synced.me?.name)
                assertTrue(synced.connected)
                assertEquals(gasho.server, synced.hub)
            } catch (e: Throwable) {
                System.err.println(gasho.logs())
                throw e
            } finally {
                scope.cancel()
                http.close()
            }
        }
    }
}
