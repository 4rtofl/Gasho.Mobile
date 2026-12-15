// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import gasho.core.client.apiErrorText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

// Claude が送ったファイルの保存（Web の、ただのファイルの `<a download>` と、ビューアーの「保存」）の代わりに、アプリは端末の
// 共有シートに渡す（4rtofl/Gasho.Epic#73 で決めた）。iOS の共有シートには「"ファイル"に保存」があり、画像・動画なら「画像を保存」
// 「ビデオを保存」も出る。ただのファイルは、アプリの中では開かない。

/** 共有シートに渡せなかったファイル（[url]）と、画面に出す理由。 */
data class ShareFailure(val url: String, val message: String)

/**
 * 送られたファイルを共有シートに渡す。[action] は、Gasho サーバーの `/media/…`（`url`）から一時フォルダーに取り、`name` の
 * 名前で共有シートに渡す（端末ごと。`app/shared`）。失敗したら例外を出す。
 * 取るのは 1 つずつ。取っているあいだに押したものは無視する。会話の行が画面から外れても取り続けるよう、[scope] はアプリの枠のものを使う。
 */
class SentFileShare(private val scope: CoroutineScope, private val action: suspend (url: String, name: String) -> Unit) {
    /** 取っている途中のファイルの URL。 */
    var busy: String? by mutableStateOf(null)
        private set

    /** 最後に渡せなかったファイル。次に押したら消す。 */
    var failure: ShareFailure? by mutableStateOf(null)
        private set

    fun share(url: String, name: String) {
        if (busy != null) return
        busy = url
        failure = null
        scope.launch {
            try {
                action(url, name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                failure = ShareFailure(url, apiErrorText(e))
            } finally {
                busy = null
            }
        }
    }
}

/** 送られたファイルを共有シートに渡す所。無ければ（設定の画面の会話の見本など）、渡す操作を出さない。 */
val LocalSentFileShare = staticCompositionLocalOf<SentFileShare?> { null }
