// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import gasho.core.client.RegistrationStore
import gasho.core.client.downloadMedia
import gasho.core.client.gashoHttpClient
import gasho.feature.session.SentFileShare
import io.ktor.client.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

/**
 * 端末の共有シート。Android は `FileProvider` と `ACTION_SEND`、iOS は `UIActivityViewController`。デスクトップ（配らない）は、
 * 取ったファイルのあるフォルダーを開く。
 */
internal interface ShareSheet {
    /** 共有シートに渡すファイルを置く一時フォルダー。渡すたびに、前に渡したものを消す。 */
    val folder: Path

    /** [file] を共有シートに渡す。[type]: Gasho サーバーが言ったファイルの種類（無ければ null）。main thread で呼ぶ。 */
    fun show(file: Path, type: String?)
}

@Composable
internal expect fun rememberShareSheet(): ShareSheet

/** Claude が送ったファイルを、登録の Cookie を付けて一時フォルダーに取り、端末の共有シートに渡す（会話の画面の `SentFileShare`）。 */
@Composable
internal fun rememberSentFileShare(registrations: RegistrationStore?): SentFileShare {
    val sheet = rememberShareSheet()
    val scope = rememberCoroutineScope()
    return remember(sheet, registrations, scope) {
        SentFileShare(scope) { url, name -> shareMedia(registrations, sheet, url, name) }
    }
}

/**
 * [url] のファイルを [ShareSheet.folder] に [name] の名前で取り、共有シートに渡す。前に渡したファイルは、ここで消す（渡した先が
 * 読み終えるのを待てないので、次に渡すときまで残す）。
 */
internal suspend fun shareMedia(
    registrations: RegistrationStore?,
    sheet: ShareSheet,
    url: String,
    name: String,
    http: () -> HttpClient = ::gashoHttpClient,
) {
    val cookie = registrations?.read()?.cookieFor(url)
    val (file, type) = withContext(Dispatchers.IO) {
        clear(sheet.folder)
        SystemFileSystem.createDirectories(sheet.folder)
        val file = Path(sheet.folder, sharedFileName(name))
        file to http().use { downloadMedia(it, url, cookie, file) }
    }
    sheet.show(file, type)
}

/** 共有シートに出すファイルの名前。フォルダーの区切りと制御文字は `_` にし、名前にならないものは `file` にする。 */
internal fun sharedFileName(name: String): String {
    val safe = name.map { if (it == '/' || it == '\\' || it.code < 0x20 || it.code == 0x7f) '_' else it }.joinToString("").trim()
    return if (safe.isEmpty() || safe.all { it == '.' }) "file" else safe
}

/** [folder] の中身を消す（[folder] は残す）。 */
private fun clear(folder: Path) {
    if (!SystemFileSystem.exists(folder)) return
    for (child in SystemFileSystem.list(folder)) {
        if (SystemFileSystem.metadataOrNull(child)?.isDirectory == true) clear(child)
        SystemFileSystem.delete(child, mustExist = false)
    }
}
