// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.russhwolf.settings.MapSettings
import gasho.app.AppGraph
import gasho.app.testGraph
import gasho.core.client.MemoryRegistrationStore
import gasho.core.client.Registration
import gasho.core.protocol.ClientToHub
import gasho.core.protocol.CommandResult
import gasho.core.protocol.HubToClient
import gasho.core.protocol.SessionCommand
import gasho.core.state.AppState
import gasho.core.state.AppStore
import gasho.core.state.route.Route
import gasho.core.testing.FakeHub
import gasho.core.testing.Screen
import gasho.core.testing.capturePhoneScreen
import gasho.core.ui.LocalClock
import gasho.core.ui.LocalTimeZone
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.datetime.TimeZone

/** 画面のテストの今（2026-12-04 12:00 日本時間）。見本の値（world.ts の `NOW` からの時刻）は、この時刻から作る。 */
internal const val SHOT_NOW = 1_796_353_200_000L

/** Gasho.Web の e2e が、折り返しを確かめるのに使う、空白の無い長いパス（c59fe76・60a3f3e・548c86f）。 */
internal const val LONG_PATH = "/Users/me/.local/share/gasho/worktrees/gasho/feature_with_a_very_long_name_that_has_no_spaces_or_hyphens_in_it_at_all"

/** Web の見本の時間帯（shots.config.ts の `timezoneId`）。 */
private val ShotZone = TimeZone.of("Asia/Tokyo")

/**
 * 登録したあとの画面の枠を [state] と端末の設定 [settings] で描き、[before] の操作のあとを撮る。時刻は [clock] で止めた時計と、
 * Web の見本と同じ時間帯で数える（「3 分前」「昨日」が見本と同じになる）。[prepare] は、描く前にアプリの部品に置くもの
 * （working server から読んだスキルなど）。
 *
 * [answer] があれば、偽の hub（[hub]）につないで描き、画面が working server に送った操作に、それが返すもので答える
 * （null なら答えない）。画面に出すのは、つないでも [state] のまま。`AppStore` には [state] の working server を snapshot で送る
 * （操作の処理が、今の working server を `AppStore` から読むため）。どちらでも、`AppStore` は [hub] に登録してある（端末の画面が
 * `/api/devices` を読む）。[reduceMotion]・[then]・[screen] は `capturePhoneScreen` と同じ。
 */
@OptIn(ExperimentalTestApi::class)
internal fun captureFrame(
    name: String,
    state: AppState,
    start: Route = Route.Home,
    settings: MapSettings = MapSettings(),
    clock: Long = SHOT_NOW,
    prepare: (AppGraph) -> Unit = {},
    hub: FakeHub = FakeHub(),
    answer: ((SessionCommand) -> CommandResult?)? = null,
    reduceMotion: Boolean = true,
    then: List<Pair<String, ComposeUiTest.() -> Unit>> = emptyList(),
    screen: Screen = Screen.Phone,
    before: ComposeUiTest.() -> Unit = {},
) {
    val stopped = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(clock)
    }
    val registered = MemoryRegistrationStore(Registration(hub.server, hub.cookie))
    if (answer == null) {
        val unconfined = CoroutineScope(Dispatchers.Unconfined)
        val graph = testGraph(unconfined, hub, start = start, settings = settings, store = AppStore(registered, hub, unconfined))
        prepare(graph)
        capturePhoneScreen(name, before, reduceMotion, then, screen) {
            CompositionLocalProvider(LocalClock provides stopped, LocalTimeZone provides ShotZone) { AppFrame(graph, state) }
        }
        return
    }
    hub.answers = { m -> (m as? ClientToHub.Command)?.let { answer(it.command) } }
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val store = AppStore(registered, hub, scope)
    val graph = testGraph(scope, hub, start = start, settings = settings, store = store)
    prepare(graph)
    val connect: ComposeUiTest.() -> Unit = {
        runOnUiThread { store.start() }
        waitUntil(timeoutMillis = 5_000) { runOnUiThread { hub.socket != null } }
        runOnUiThread { hub.say(HubToClient.Snapshot(machines = state.machines, notifications = state.notifications, events = emptyList())) }
        waitUntil(timeoutMillis = 5_000) { runOnUiThread { store.state.value.synced } }
        before()
    }
    try {
        capturePhoneScreen(name, connect, reduceMotion, then, screen) {
            CompositionLocalProvider(LocalClock provides stopped, LocalTimeZone provides ShotZone) { AppFrame(graph, state) }
        }
    } finally {
        scope.cancel()
    }
}
