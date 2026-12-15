// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app

import androidx.compose.runtime.Composable
import kotlinx.io.files.Path
import kotlinx.io.files.SystemTemporaryDirectory
import java.awt.Desktop
import java.io.File

// デスクトップは手元の確認だけに使い、配らない。共有シートが無いので、取ったファイルのあるフォルダーを開く。
@Composable
internal actual fun rememberShareSheet(): ShareSheet = DesktopShareSheet

private object DesktopShareSheet : ShareSheet {
    override val folder: Path = Path(SystemTemporaryDirectory, "gasho-mobile-shared")

    override fun show(file: Path, type: String?) {
        runCatching { Desktop.getDesktop().open(File(file.toString()).parentFile) }
    }
}
