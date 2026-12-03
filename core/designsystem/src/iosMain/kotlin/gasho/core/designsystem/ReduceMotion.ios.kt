package gasho.core.designsystem

import androidx.compose.runtime.Composable
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

@Composable
internal actual fun platformReduceMotion(): Boolean = UIAccessibilityIsReduceMotionEnabled()
