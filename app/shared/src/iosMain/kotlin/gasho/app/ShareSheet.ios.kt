// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.io.files.Path
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

/**
 * iOS の共有シート（`UIActivityViewController`）。アプリの一時フォルダーの `gasho-shared/` に取ったファイルの URL を渡す。
 * 「"ファイル"に保存」があり、画像・動画なら「画像を保存」「ビデオを保存」も出る（写真ライブラリーへの許しは要らない）。
 */
@Composable
internal actual fun rememberShareSheet(): ShareSheet {
    val controller = LocalUIViewController.current
    return remember(controller) { IosShareSheet(controller) }
}

private class IosShareSheet(private val controller: UIViewController) : ShareSheet {
    override val folder: Path = Path(NSTemporaryDirectory(), "gasho-shared")

    @OptIn(ExperimentalForeignApi::class)
    override fun show(file: Path, type: String?) {
        val sheet = UIActivityViewController(activityItems = listOf(NSURL.fileURLWithPath(file.toString())), applicationActivities = null)
        // ほかの画面（ファイルを選ぶ画面など）を出しているときは、その上に出す。
        var top = controller
        while (true) top = top.presentedViewController ?: break
        // iPad では、共有シートを画面の真ん中から吹き出しで出す（どこから出すかを決めないと落ちる）。
        sheet.popoverPresentationController?.let { popover ->
            val view = top.view
            popover.sourceView = view
            popover.sourceRect = view.bounds.useContents { CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
            popover.permittedArrowDirections = 0uL
        }
        top.presentViewController(sheet, animated = true, completion = null)
    }
}
