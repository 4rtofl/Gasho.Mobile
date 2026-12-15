// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.composer

import java.text.Normalizer

internal actual fun String.normalizeNfc(): String = Normalizer.normalize(this, Normalizer.Form.NFC)
