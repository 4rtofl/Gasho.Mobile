// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.io.files.Path
import java.io.File

/**
 * Android の共有シート。アプリの cache の `shared/` に取ったファイルを、`FileProvider`（`app/android` の AndroidManifest.xml の
 * `<applicationId>.files`）の URI にし、`ACTION_SEND` の選ぶ画面で渡す。渡した先には、読む許しだけを与える。
 */
@Composable
internal actual fun rememberShareSheet(): ShareSheet {
    val context = LocalContext.current
    return remember(context) { AndroidShareSheet(context) }
}

private class AndroidShareSheet(private val context: Context) : ShareSheet {
    // app/android の res/xml/shared_files.xml の `cache-path` と同じ所。
    override val folder: Path = Path(File(context.cacheDir, "shared").path)

    override fun show(file: Path, type: String?) {
        val f = File(file.toString())
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            setType(androidMimeType(type, f.extension))
            putExtra(Intent.EXTRA_STREAM, uri)
            // 選ぶ画面にもファイルを見せ（名前と小さい絵）、渡した先が読めるようにする。
            clipData = ClipData.newRawUri(f.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, null)
        if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }
}

/**
 * 渡すファイルの種類。working server は画像・動画でないファイルを `application/octet-stream` と言うので、そのときは拡張子から
 * 決める（`.pdf` なら PDF を読むアプリが選べる）。決まらなければ `application/octet-stream`。
 */
private fun androidMimeType(type: String?, extension: String): String =
    type?.takeIf { it.isNotEmpty() && it != "application/octet-stream" }
        ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase())
        ?: "application/octet-stream"
