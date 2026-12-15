// SPDX-FileCopyrightText: 2026 4rtofl
// SPDX-FileCopyrightText: 2026 Suraj Maurya
//
// SPDX-License-Identifier: MIT
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.icon

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Web の入力欄（`components/ui/prompt-input.tsx`。EasyUI の PromptInput）が自分で持つ絵（`P`）。lucide と同じ 24×24 の線の
 * 絵で、線の太さは Web が使う所の `sw` にそろえる。
 */
object PromptIcons {
    /** 添付のボタン（`P.clip`、`sw` 1.8）。 */
    val Clip: ImageVector by lazy {
        lucide("PromptClip", strokeWidth = 1.8f) { path("m21 11.5-8.6 8.6a5.5 5.5 0 0 1-7.8-7.8l8.6-8.6a3.7 3.7 0 0 1 5.2 5.2l-8.6 8.6a1.8 1.8 0 0 1-2.6-2.6l7.9-7.9") }
    }

    /** 送るボタン（`P.up`、`sw` 2.2）。 */
    val Up: ImageVector by lazy { lucide("PromptUp", strokeWidth = 2.2f) { path("M12 19V5M5.5 11.5 12 5l6.5 6.5") } }

    /** モデルのボタンの矢印（`P.chevron`、`sw` 2）。 */
    val Chevron: ImageVector by lazy { lucide("PromptChevron", strokeWidth = 2f) { path("m6 9 6 6 6-6") } }

    /** モデルのメニューの選んだ印（`P.check`、`sw` 2.2）。 */
    val Check: ImageVector by lazy { lucide("PromptCheck", strokeWidth = 2.2f) { path("M5 12.5l4.5 4.5L19 7.5") } }

    /** 添付を外すボタン（`P.x`、`sw` 2）。 */
    val X: ImageVector by lazy { lucide("PromptX", strokeWidth = 2f) { path("M6 6l12 12M18 6 6 18") } }

    /** 添付の種類の絵（`KIND_ICON`、`sw` 1.8）。画像は、見本を出せないときにこれを使う。 */
    val File: ImageVector by lazy { lucide("PromptFile", strokeWidth = 1.8f) { path("M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8ZM14 3v5h5") } }
    val Code: ImageVector by lazy { lucide("PromptCode", strokeWidth = 1.8f) { path("m9 8-4 4 4 4M15 8l4 4-4 4") } }
    val Table: ImageVector by lazy { lucide("PromptTable", strokeWidth = 1.8f) { path("M4 5h16v14H4zM4 10h16M10 5v14") } }
    val Archive: ImageVector by lazy { lucide("PromptArchive", strokeWidth = 1.8f) { path("M4 7h16v13H4zM3 4h18v3H3zM10 11h4") } }
    val Pdf: ImageVector by lazy {
        lucide("PromptPdf", strokeWidth = 1.8f) { path("M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8ZM14 3v5h5M8.5 15h1.8a1.2 1.2 0 0 0 0-2.4H8.5V17") }
    }
}
