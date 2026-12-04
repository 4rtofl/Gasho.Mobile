package gasho.core.state.composer

import java.text.Normalizer

internal actual fun String.normalizeNfc(): String = Normalizer.normalize(this, Normalizer.Form.NFC)
