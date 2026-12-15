// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.pair

import gasho.core.client.GashoServer
import gasho.core.state.AppState
import gasho.core.state.Auth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PairUiStateTest {
    @Test
    fun 前につないだ_Gasho_サーバーの_URL_を入れておく() {
        val state = AppState(auth = Auth.Unregistered, hub = GashoServer.parse("100.64.0.1:7740"))
        assertEquals(PairUiState(server = "http://100.64.0.1:7740", name = "iPhone"), pairUiState(state, "iPhone"))
    }

    @Test
    fun 前につないだ_Gasho_サーバーが無ければ空() {
        assertEquals("", pairUiState(AppState(auth = Auth.Unregistered), "Android").server)
    }

    @Test
    fun 空白だけの欄があれば送れない() {
        assertTrue(canSubmit("100.64.0.1:7740", "ABCD-EFGH", "iPhone", busy = false))
        assertFalse(canSubmit(" ", "ABCD-EFGH", "iPhone", busy = false))
        assertFalse(canSubmit("100.64.0.1:7740", " ", "iPhone", busy = false))
        assertFalse(canSubmit("100.64.0.1:7740", "ABCD-EFGH", " ", busy = false))
        assertFalse(canSubmit("100.64.0.1:7740", "ABCD-EFGH", "iPhone", busy = true))
    }
}
