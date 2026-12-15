// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 端末の「動きを減らす」設定（iOS の「視差効果を減らす」、Android の「アニメーションを削除」）。
 * Web が `prefers-reduced-motion` で止める動き（状態の点の波紋、ベルの揺れ、チェックの描き方など）を止める（docs/screens.md）。
 */
@Composable
internal expect fun platformReduceMotion(): Boolean

internal val LocalReduceMotion = staticCompositionLocalOf { false }
