// SPDX-FileCopyrightText: 2026 4rtofl
// SPDX-FileCopyrightText: 2026 Suraj Maurya
//
// SPDX-License-Identifier: MIT
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem

import androidx.compose.ui.graphics.Color

/**
 * 入力欄の後ろで、Claude が返事をしているあいだ光る色（EasyUI の PromptInput の `conic-gradient(from 180deg at 50% 50%,
 * #6d7cff55, #34d1bf55, #ffb44c44, #ff6b8b44, #6d7cff55)`）。
 */
val PromptGlowColors: List<Color> = listOf(
    Color(0x556D7CFF),
    Color(0x5534D1BF),
    Color(0x44FFB44C),
    Color(0x44FF6B8B),
    Color(0x556D7CFF),
)
