// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.sqrt

/**
 * framer-motion のばね（`stiffness`・`damping`・`mass`）を、同じ動きの Compose のばねにする。
 * Compose のばねは重さを 1 とするので、固さを重さで割り、減衰を臨界減衰（2√(固さ×重さ)）との比にする。
 */
fun <T> webSpring(stiffness: Float, damping: Float, mass: Float = 1f, visibilityThreshold: T? = null): SpringSpec<T> =
    spring(
        dampingRatio = damping / (2f * sqrt(stiffness * mass)),
        stiffness = stiffness / mass,
        visibilityThreshold = visibilityThreshold,
    )
