package gasho.app

import gasho.core.client.KtorHubTransport
import gasho.core.client.RegistrationStore
import gasho.core.client.gashoHttpClient
import gasho.core.state.AppStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * アプリの部品を、プロセスに 1 つずつ作って渡す（docs/architecture.md の「つなぎ合わせ」）。端末ごとの入り口
 * （Android の `GashoApplication`・iOS の `MainViewController`・デスクトップの `main`）が、起動したときに 1 回作る。
 * Android で Activity が作り直されても、状態はここに残る。
 */
class AppGraph(registrations: RegistrationStore, network: NetworkWatcher? = null) {
    private val http = gashoHttpClient()

    /** 画面の thread で動かす（`AppStore` は 1 本の thread で動かす）。届いた JSON は裏の thread で読む。 */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val store = AppStore(registrations, KtorHubTransport(http), scope, decodeContext = Dispatchers.Default)

    init {
        store.start()
        network?.start { store.retryNow() }
    }
}

/** ネットワークが戻ったら、画面の thread で知らせる（Web の `online`）。 */
fun interface NetworkWatcher {
    fun start(onRestored: () -> Unit)
}
