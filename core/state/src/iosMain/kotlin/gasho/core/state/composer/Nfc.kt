package gasho.core.state.composer

import kotlinx.cinterop.BetaInteropApi
import platform.Foundation.NSString
import platform.Foundation.create
import platform.Foundation.precomposedStringWithCanonicalMapping

@OptIn(BetaInteropApi::class)
internal actual fun String.normalizeNfc(): String = NSString.create(string = this).precomposedStringWithCanonicalMapping
