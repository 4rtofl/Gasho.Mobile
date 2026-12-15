// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.text.AnnotatedString
import gasho.core.client.MemoryRegistrationStore
import gasho.core.client.Registration
import gasho.core.state.AppStore
import gasho.core.state.Auth
import gasho.core.testing.FakeHub
import gasho.core.testing.FakeHub.Companion.machine
import gasho.core.testing.FakeHub.Companion.snapshot
import gasho.core.testing.Screen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking

/**
 * アプリ全体を、偽の hub（FakeHub）を相手に動かす。`AppStore` は本物を、アプリと同じく画面の thread（Swing）で動かす。
 * 偽の hub に触るのも画面の thread からにする。
 */
@OptIn(ExperimentalTestApi::class)
class GashoAppTest {
    private val hub = FakeHub()

    private fun withApp(registrations: MemoryRegistrationStore, test: ComposeUiTest.(AppStore) -> Unit) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        val store = AppStore(registrations, hub, scope)
        try {
            runDesktopComposeUiTest(width = Screen.Phone.widthDp, height = Screen.Phone.heightDp) {
                setContent { GashoApp(testGraph(scope, hub, store = store)) }
                runOnUiThread { store.start() }
                test(store)
            }
        } finally {
            scope.cancel()
        }
    }

    private fun ComposeUiTest.waitForText(text: String) = waitUntil(timeoutMillis = 5_000) {
        onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun 登録が無ければ登録の画面を出し_登録すると_working_server_の一覧を受ける() {
        val registrations = MemoryRegistrationStore()
        withApp(registrations) { store ->
            waitForText("この端末を登録する")
            onNodeWithContentDescription("Gasho サーバーの URL").performTextInput("hub.test:7740")
            onNodeWithContentDescription("登録コード").performTextInput(hub.pairingCode.lowercase())
            onNodeWithText("登録する").performClick()

            // 登録すると、アプリの枠（上のバー）を出す。
            waitUntil(timeoutMillis = 5_000) { onAllNodes(hasContentDescription("サイドバーを開く")).fetchSemanticsNodes().isNotEmpty() }
            assertEquals(Registration(hub.server, hub.cookie), runBlocking { registrations.read() })
            waitUntil(timeoutMillis = 5_000) { runOnUiThread { hub.socket != null } }
            runOnUiThread { hub.say(snapshot(machine("mac"))) }
            waitUntil(timeoutMillis = 5_000) { runOnUiThread { store.state.value.synced } }
            assertEquals(listOf("mac"), store.state.value.machines.map { it.id })
            assertEquals(Auth.Registered, store.state.value.auth)
        }
    }

    @Test
    fun つながらないときは接続先を変えて_登録の画面で別の_URL_を入れられる() {
        hub.reachable = false
        withApp(MemoryRegistrationStore(Registration(hub.server, hub.cookie))) { store ->
            waitForText("Gasho サーバーにつながりません。")
            onNodeWithText("接続先を変える").performClick()

            waitForText("この端末を登録する")
            onNodeWithContentDescription("Gasho サーバーの URL")
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("http://hub.test:7740")))
            assertEquals(Auth.Unregistered, store.state.value.auth)
        }
    }
}
