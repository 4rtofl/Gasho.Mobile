package gasho.app

import com.russhwolf.settings.PreferencesSettings
import java.util.prefs.Preferences
import gasho.core.client.FileRegistrationStore

/**
 * デスクトップのアプリの部品。登録は `~/.gasho-mobile/registration.json` に、端末の設定は Java の Preferences の
 * `gasho-mobile` に置く。ネットワークは見張らない。
 */
fun desktopAppGraph(): AppGraph = startApp(FileRegistrationStore(), PreferencesSettings(Preferences.userRoot().node("gasho-mobile")))
