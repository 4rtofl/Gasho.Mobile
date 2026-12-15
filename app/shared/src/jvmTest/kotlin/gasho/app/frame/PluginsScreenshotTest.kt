// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import gasho.core.protocol.PluginDaemonInfo
import gasho.core.protocol.PluginDaemonState
import gasho.core.protocol.PluginInfo
import gasho.core.protocol.PluginManifest
import gasho.core.protocol.PluginPermission
import gasho.core.protocol.PluginSettingScope
import gasho.core.protocol.PluginSettingSpec
import gasho.core.protocol.PluginWebFiles
import gasho.core.state.AppState
import gasho.core.state.route.Route
import gasho.core.state.route.SessionPanel
import gasho.core.state.route.WorktreeView
import gasho.core.state.worktree.PLUGIN_API
import gasho.core.testing.SampleWorld
import gasho.core.testing.Screen
import kotlin.test.Test

private const val NOW = SHOT_NOW

/**
 * 回 12 のプラグインの画面を、Web の見本と同じ大きさで描く（docs/screens.md の「12. 設定、プラグイン」）。
 * 見本: 63-plugins（何も入れていない・カタログが空）、63-plugins-catalog（カタログに 3 つ）。入れたプラグインとダイアログは、
 * Web の見本が無いので、同じ画面の見本と並べる。
 */
@OptIn(ExperimentalTestApi::class)
class PluginsScreenshotTest {
    /** 幅の広い形（見本の 76-plugins-ipad-land）。見本はオフラインの working server も入れて撮った（サイドバーに出る）。 */
    @Test
    fun プラグイン_iPad_横() = plugins("plugins_ipad_land", SampleWorld.appState(NOW, offline = true), screen = Screen.TabletLand)

    @Test
    fun プラグイン() = plugins("plugins", SampleWorld.appState(NOW))

    @Test
    fun カタログ() = plugins("plugins_catalog", SampleWorld.appState(NOW, catalog = true))

    /** 入れたもの: 更新できる GitHub（daemon の部分が mac-studio で動き、ubuntu-gpu はオフライン）、有効なテーマが 2 つ、作っている途中のもの、無効なもの。 */
    @Test
    fun 入れたもの() = plugins("plugins_installed", installed())

    @Test
    fun 入れたものを下へ() = plugins("plugins_installed_scroll", installed()) { onNodeWithText("GashoPlugins にあるもの").performScrollTo() }

    @Test
    fun 追加() = plugins("plugins_add", SampleWorld.appState(NOW, catalog = true)) { onAllNodesWithText("追加")[0].performClick() }

    @Test
    fun 外す() = plugins("plugins_remove", installed()) { onNodeWithContentDescription("GitHub を外す").performClick() }

    @Test
    fun すべて更新() = plugins("plugins_update_all", installed()) { onNodeWithText("すべて更新（1）").performClick() }

    /** プラグインのページ。アプリはプラグインを動かさないので、ブラウザーで開くボタンを出す。 */
    @Test
    fun プラグインのページ() = captureFrame("plugin_page", installed(), start = Route.PluginPage("github", "issues"))

    /** 入っていないプラグインのページ（Web の `unavailable`）。 */
    @Test
    fun 入っていないプラグインのページ() = captureFrame("plugin_page_missing", SampleWorld.appState(NOW), start = Route.PluginPage("github", "issues"))

    /** セッションのプラグインのパネル。見出しを上のバーに出す。 */
    @Test
    fun プラグインのパネル() = captureFrame(
        "plugin_panel",
        installed(),
        start = Route.Session(SampleWorld.MAC_STUDIO, SampleWorld.Ids.BUSY, SessionPanel.Plugin("github", "pr")),
    )

    /** worktree の画面のプラグインの画面。タブの下の本文の代わりに出す。 */
    @Test
    fun worktree_のプラグインの画面() = captureFrame(
        "plugin_worktree_view",
        installed(),
        start = Route.Worktree(SampleWorld.MAC_STUDIO, SampleWorld.REPO, WorktreeView("github", "issues")),
    )
}

private fun plugins(name: String, state: AppState, screen: Screen = Screen.Phone, before: ComposeUiTest.() -> Unit = {}) =
    captureFrame(name, state, start = Route.Plugins, screen = screen, before = before)

/** 入れたプラグインのある状態（カタログに 3 つ。ubuntu-gpu はオフライン）。 */
private fun installed(): AppState {
    val base = SampleWorld.appState(NOW, offline = true, catalog = true)
    return base.copy(
        plugins = listOf(
            plugin(
                "github",
                "GitHub",
                "1.3.0",
                "Issue と PR をセッションの横に出します。",
                genre = "workflow",
                permissions = listOf(PluginPermission.SessionInput),
                daemon = mapOf(
                    SampleWorld.MAC_STUDIO to PluginDaemonInfo(PluginDaemonState.Running),
                    SampleWorld.UBUNTU_GPU to PluginDaemonInfo(PluginDaemonState.Offline),
                ),
                settings = true,
            ),
            plugin("theme-sakura", "桜のテーマ", "1.0.0", "画面の色を桜の色にします。", theme = true),
            plugin("theme-yoru", "夜のテーマ", "0.2.0", "画面の色を夜の色にします。", theme = true),
            plugin("my-tool", "作っているツール", "0.0.1", "手元で作っているプラグインです。", dev = true),
            plugin("old-notes", "メモ", "2.1.0", "セッションにメモを残します。", enabled = false),
        ),
    )
}

private fun plugin(
    id: String,
    name: String,
    version: String,
    description: String,
    genre: String? = null,
    permissions: List<PluginPermission>? = null,
    daemon: Map<String, PluginDaemonInfo>? = null,
    settings: Boolean = false,
    theme: Boolean = false,
    dev: Boolean = false,
    enabled: Boolean = true,
) = PluginInfo(
    id = id,
    manifest = PluginManifest(
        id = id,
        name = name,
        version = version,
        description = description,
        genre = genre,
        api = PLUGIN_API,
        web = PluginWebFiles("web.js"),
        daemon = daemon?.let { PluginManifest.DaemonFiles("daemon.js") },
        permissions = permissions,
        settings = if (settings) mapOf("token" to PluginSettingSpec.StringSpec(label = "トークン", scope = PluginSettingScope.Server)) else null,
        theme = if (theme) mapOf("background" to "#fff") else null,
    ),
    dev = dev,
    enabled = enabled,
    hash = "0".repeat(8),
    web = PluginWebFiles("web.js"),
    values = emptyMap(),
    shared = emptyMap(),
    daemon = daemon,
)
