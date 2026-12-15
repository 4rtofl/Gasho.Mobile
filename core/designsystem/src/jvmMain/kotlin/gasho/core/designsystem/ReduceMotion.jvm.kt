// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem

import androidx.compose.runtime.Composable

/** デスクトップには設定が無い。画面のテストは GashoTheme の reduceMotion で決める。 */
@Composable
internal actual fun platformReduceMotion(): Boolean = false
