package gasho.app

import com.russhwolf.settings.SharedPreferencesSettings
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import gasho.core.client.KeystoreRegistrationStore

/** Android のアプリの部品。登録は Android Keystore の鍵で暗号化して置き、端末の設定は SharedPreferences に置く。 */
fun androidAppGraph(context: Context): AppGraph {
    val app = context.applicationContext
    val settings = SharedPreferencesSettings(app.getSharedPreferences("gasho", Context.MODE_PRIVATE))
    return startApp(KeystoreRegistrationStore(app), settings, AndroidNetworkWatcher(app))
}

/**
 * 端末の既定のネットワークが、見張り始めたときと違うものになったら知らせる（つながっていない状態から戻ったときと、
 * Wi-Fi とモバイル通信が切り替わったとき）。`ACCESS_NETWORK_STATE` の権限が要る。
 */
private class AndroidNetworkWatcher(context: Context) : NetworkWatcher {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    override fun start(onRestored: () -> Unit) {
        val main = Handler(Looper.getMainLooper())
        var current: Network? = connectivity.activeNetwork
        connectivity.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    main.post {
                        if (network != current) {
                            current = network
                            onRestored()
                        }
                    }
                }

                override fun onLost(network: Network) {
                    main.post { if (network == current) current = null }
                }
            },
        )
    }
}
