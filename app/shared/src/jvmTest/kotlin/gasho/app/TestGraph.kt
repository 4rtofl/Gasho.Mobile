// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app

import com.russhwolf.settings.MapSettings
import gasho.core.client.MemoryRegistrationStore
import gasho.core.state.AppBuild
import gasho.core.state.AppStore
import gasho.core.state.prefs.DevicePrefs
import gasho.core.state.route.Navigator
import gasho.core.state.route.Route
import gasho.core.testing.FakeHub
import kotlinx.coroutines.CoroutineScope

/** テストのアプリの部品。端末の設定はメモリーに置く。[store] を渡さなければ、動かさない `AppStore` を作る（画面の画像だけを撮るとき）。 */
internal fun testGraph(
    scope: CoroutineScope,
    hub: FakeHub = FakeHub(),
    start: Route = Route.Home,
    settings: MapSettings = MapSettings(),
    store: AppStore = AppStore(MemoryRegistrationStore(), hub, scope),
): AppGraph = AppGraph(store, Navigator(start), DevicePrefs(settings), build = AppBuild("iOS", "0.1.0"))
