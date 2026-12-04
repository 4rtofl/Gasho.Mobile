package gasho.app.frame

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.russhwolf.settings.MapSettings
import gasho.app.testGraph
import gasho.core.state.AppState
import gasho.core.state.route.Route
import gasho.core.testing.capturePhoneScreen
import gasho.core.ui.LocalClock
import gasho.core.ui.LocalTimeZone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.datetime.TimeZone
import kotlin.time.Clock
import kotlin.time.Instant

/** Web の見本を撮った時刻（world.ts の `NOW`）。 */
internal const val SHOT_NOW = 1_796_353_200_000L

/** Web の見本を撮った時計（[SHOT_NOW] で止めた時計）と時間帯（shots.config.ts の `timezoneId`）。 */
private val ShotClock = object : Clock {
    override fun now(): Instant = Instant.fromEpochMilliseconds(SHOT_NOW)
}
private val ShotZone = TimeZone.of("Asia/Tokyo")

/**
 * 登録したあとの画面の枠を [state] と端末の設定 [settings] で描き、[before] の操作のあとを撮る。時刻は Web の見本と同じ時計と時間帯で数える
 * （「3 分前」「昨日」が見本と同じになる）。
 */
@OptIn(ExperimentalTestApi::class)
internal fun captureFrame(
    name: String,
    state: AppState,
    start: Route = Route.Home,
    settings: MapSettings = MapSettings(),
    before: ComposeUiTest.() -> Unit = {},
) {
    val graph = testGraph(CoroutineScope(Dispatchers.Unconfined), start = start, settings = settings)
    capturePhoneScreen(name, before) {
        CompositionLocalProvider(LocalClock provides ShotClock, LocalTimeZone provides ShotZone) {
            AppFrame(graph, state)
        }
    }
}
