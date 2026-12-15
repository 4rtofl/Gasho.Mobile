// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.pair

/** 端末の名前の初期値。機種の名前にする（Web の `guessDeviceName()`。iPhone・iPad・Android、デスクトップは OS の名前）。 */
expect fun guessDeviceName(): String
