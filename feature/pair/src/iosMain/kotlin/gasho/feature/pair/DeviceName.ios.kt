// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.pair

import platform.UIKit.UIDevice
import platform.UIKit.UIUserInterfaceIdiomPad

actual fun guessDeviceName(): String =
    if (UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPad) "iPad" else "iPhone"
