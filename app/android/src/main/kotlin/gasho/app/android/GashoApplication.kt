package gasho.app.android

import android.app.Application
import gasho.app.AppGraph
import gasho.app.androidAppGraph

/** アプリの部品をプロセスに 1 つ持つ。Activity が作り直されても残る。 */
class GashoApplication : Application() {
    val graph: AppGraph by lazy { androidAppGraph(this) }
}
