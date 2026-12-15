// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.pair

import androidx.compose.foundation.text.input.TextFieldState
import gasho.core.client.ApiException
import gasho.core.client.apiErrorText
import gasho.core.testing.capturePhoneScreen
import kotlin.test.Test

/**
 * 回 1 の状態を、Web の見本と同じ大きさで描く（docs/screens.md の「1. 起動の表示、登録の画面」）。
 * 見本: 01-loading、02-unreachable、03-pair、03-pair-filled、03-pair-error。
 * 入力欄は入力中にしない（文字を打つ位置の縦線が点滅して、画像が揺れるため）。
 */
class PairScreenshotTest {
    @Test
    fun 読み込み中() = capturePhoneScreen("startup_checking") { LoadingScreen() }

    @Test
    fun Gasho_サーバーにつながらない() = capturePhoneScreen("startup_unreachable") { UnreachableScreen(onChangeServer = {}) }

    @Test
    fun 登録の画面_空() = pair("pair_empty", server = "", code = "")

    @Test
    fun 登録の画面_入力済み() = pair("pair_filled")

    @Test
    fun 登録の画面_送信中() = pair("pair_sending", busy = true)

    @Test
    fun 登録の画面_コードが違う() = pair("pair_error_code", error = apiErrorText(ApiException(400, "invalid code")))

    @Test
    fun 登録の画面_試行が多すぎる() = pair("pair_error_too_many", error = apiErrorText(ApiException(429, "too many attempts")))

    @Test
    fun 登録の画面_登録されていない() = pair("pair_error_unauthorized", error = apiErrorText(ApiException(401, "unauthorized")))

    @Test
    fun 登録の画面_ほかの_HTTP_のエラー() = pair("pair_error_status", error = apiErrorText(ApiException(500, "internal error")))

    @Test
    fun 登録の画面_つながらない() = pair("pair_error_network", error = apiErrorText(Exception("connection refused")))

    @Test
    fun 登録の画面_URL_が正しくない() = pair("pair_error_server", server = "http://", error = PairText.BAD_SERVER)

    /** 入力済みの値（Web の見本と同じコードと名前）で描く。 */
    private fun pair(
        name: String,
        server: String = "http://100.64.0.1:7740",
        code: String = "ABCD-EFGH",
        busy: Boolean = false,
        error: String? = null,
    ) = capturePhoneScreen(name) {
        PairContent(TextFieldState(server), TextFieldState(code), TextFieldState("iPhone"), busy, error, onSubmit = {})
    }
}
