package gasho.app.frame

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.russhwolf.settings.MapSettings
import gasho.app.AppGraph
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

/** 画面のテストの今（2026-12-04 12:00 日本時間）。見本の値（world.ts の `NOW` からの時刻）は、この時刻から作る。 */
internal const val SHOT_NOW = 1_796_353_200_000L

/** Web の見本の時間帯（shots.config.ts の `timezoneId`）。 */
private val ShotZone = TimeZone.of("Asia/Tokyo")

/**
 * 登録したあとの画面の枠を [state] と端末の設定 [settings] で描き、[before] の操作のあとを撮る。時刻は [clock] で止めた時計と、
 * Web の見本と同じ時間帯で数える（「3 分前」「昨日」が見本と同じになる）。[prepare] は、描く前にアプリの部品に置くもの
 * （working server から読んだスキルなど）。
 */
@OptIn(ExperimentalTestApi::class)
internal fun captureFrame(
    name: String,
    state: AppState,
    start: Route = Route.Home,
    settings: MapSettings = MapSettings(),
    clock: Long = SHOT_NOW,
    prepare: (AppGraph) -> Unit = {},
    before: ComposeUiTest.() -> Unit = {},
) {
    val graph = testGraph(CoroutineScope(Dispatchers.Unconfined), start = start, settings = settings)
    prepare(graph)
    val stopped = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(clock)
    }
    capturePhoneScreen(name, before) {
        CompositionLocalProvider(LocalClock provides stopped, LocalTimeZone provides ShotZone) {
            AppFrame(graph, state)
        }
    }
}
