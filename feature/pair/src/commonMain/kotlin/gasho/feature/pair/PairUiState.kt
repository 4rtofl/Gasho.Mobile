// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.pair

import gasho.core.client.GashoServer
import gasho.core.state.AppState

/** 登録の画面に初めに入れておく値。 */
data class PairUiState(
    /** Gasho サーバーの URL。前につないだ Gasho サーバーがあれば、その URL（「接続先を変える」で開いたときなど）。 */
    val server: String,
    /** 端末の名前。機種の名前（Web の `guessDeviceName()`）。 */
    val name: String,
)

/** [deviceName] は [guessDeviceName] の値。 */
fun pairUiState(state: AppState, deviceName: String): PairUiState =
    PairUiState(server = state.hub?.let(::serverText).orEmpty(), name = deviceName)

/** 欄に出す URL。末尾の `/` は付けない。 */
internal fun serverText(server: GashoServer): String = server.toString().removeSuffix("/")

/** 送れるか（Web と同じく、空白だけの欄があれば送れない。送っている間も送れない）。 */
internal fun canSubmit(server: CharSequence, code: CharSequence, name: CharSequence, busy: Boolean): Boolean =
    !busy && server.isNotBlank() && code.isNotBlank() && name.isNotBlank()
