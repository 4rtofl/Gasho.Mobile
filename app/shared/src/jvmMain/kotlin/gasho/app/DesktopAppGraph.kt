// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app

import com.russhwolf.settings.PreferencesSettings
import gasho.core.client.FileRegistrationStore
import gasho.core.state.AppBuild
import java.util.prefs.Preferences

/**
 * デスクトップのアプリの部品。登録は `~/.gasho-mobile/registration.json` に、端末の設定は Java の Preferences の
 * `gasho-mobile` に置く。ネットワークは見張らない。
 */
fun desktopAppGraph(): AppGraph =
    // 配らない手元の試しなので、版は無い。
    startApp(FileRegistrationStore(), PreferencesSettings(Preferences.userRoot().node("gasho-mobile")), AppBuild("デスクトップ", "不明"))
