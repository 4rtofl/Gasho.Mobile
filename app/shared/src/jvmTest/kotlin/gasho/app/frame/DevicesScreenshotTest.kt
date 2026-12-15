// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import gasho.core.protocol.AgentInfo
import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentStatus
import gasho.core.protocol.DaemonUpdateInfo
import gasho.core.protocol.DaemonUpdateStep
import gasho.core.protocol.HubUpdateInfo
import gasho.core.protocol.UpdateFailure
import gasho.core.protocol.UpdateRollback
import gasho.core.state.AppState
import gasho.core.state.Auth
import gasho.core.state.route.DevicesSection
import gasho.core.state.route.Route
import gasho.core.testing.FakeHub
import gasho.core.testing.SampleWorld
import gasho.core.testing.Screen
import java.io.IOException
import kotlin.test.Test

private const val NOW = SHOT_NOW

/**
 * 回 11 の端末の画面を、Web の見本と同じ大きさで描く（docs/screens.md の「11. 端末」）。
 * 見本: 60-devices、60-devices-scroll-1〜3、61-devices-code、64-devices-updates。更新の欄から開く・更新の途中と失敗・
 * 最初の snapshot の前・一覧を読めない・名前の変更・取り消し・更新の確認は、Web の見本が無いので、同じ画面の見本と並べる。
 */
@OptIn(ExperimentalTestApi::class)
class DevicesScreenshotTest {
    /** 幅の広い形（見本の 74-devices-ipad-land）。 */
    @Test
    fun 端末_iPad_横() = devices("devices_ipad_land", screen = Screen.TabletLand)

    @Test
    fun 端末() = devices("devices")

    @Test
    fun 端末を下へ_1() = devices("devices_scroll_1") { scrollDevices(1) }

    @Test
    fun 端末を下へ_2() = devices("devices_scroll_2") { scrollDevices(2) }

    @Test
    fun 端末を下へ_3() = devices("devices_scroll_3") { scrollDevices(3) }

    /** Web の見本と同じく、残りは 9 分 59 秒。 */
    @Test
    fun 登録コード() = devices("devices_code", hub = listed().apply { pairingCode = "XGZW-YG84"; pairingCodeExpiresAt = NOW + 599_000 }) {
        onNodeWithText("コードを発行").performClick()
    }

    /** gasho-daemon と Gasho サーバーの新しい版が公開されている（mac-studio だけ）。 */
    @Test
    fun 更新がある() = devices("devices_updates", SampleWorld.appState(NOW, updates = true))

    /** 設定の画面の版から開くと（`#/devices/updates`）、更新の欄を上に出す。 */
    @Test
    fun 更新の欄から開く() = devices("devices_updates_opened", SampleWorld.appState(NOW, updates = true), Route.Devices(DevicesSection.Updates))

    /**
     * Gasho サーバーは 0.29.0 から自動で戻した（前の版にも戻せる）、mac-studio は 0.42.0 を取り込んでいる途中で Claude Code に
     * ログインが要る、ubuntu-gpu は動かし直してから 3 分つながらない。
     */
    @Test
    fun 更新の途中と失敗() = devices("devices_updates_states", updating())

    /** Gasho.Web 62f81af の e2e と同じ、空白もハイフンも無い長いパスを含む失敗の文。欄の中で折り返す。 */
    @Test
    fun 更新に失敗した() = devices("devices_update_failed", failed())

    @Test
    fun 最初の_snapshot_の前() = devices("devices_before_snapshot", AppState(auth = Auth.Registered, connected = true, hub = SampleWorld.HUB))

    /** 一覧の答えの本文が途中で切れた（Gasho.Web 317c3ad）。ほかの欄は残し、一覧の所に失敗の文を出す。 */
    @Test
    fun 一覧を読めない() = devices("devices_error", hub = listed().apply { devicesError = IOException("connection reset") }) {
        onNodeWithText("Gasho サーバーにつながりません。").performScrollTo()
    }

    @Test
    fun 名前を変更() = devices("devices_rename") { onAllNodesWithText("名前を変更")[1].performScrollTo().performClick() }

    @Test
    fun 登録を取り消す() = devices("devices_revoke") { onAllNodesWithText("取り消す")[1].performScrollTo().performClick() }

    @Test
    fun gasho_daemon_を更新する() = devices("devices_update_confirm", SampleWorld.appState(NOW, updates = true)) {
        onNodeWithText("0.42.0 に更新").performScrollTo().performClick()
    }

    @Test
    fun すべて更新() = devices("devices_update_all_confirm", SampleWorld.appState(NOW, offline = true, updates = true)) {
        onNodeWithText("すべて更新（1）").performClick()
    }

    /**
     * Antigravity（4rtofl/Gasho.Mobile#18）。Web の見本は無い。mac-studio は agy にログインしていない（直し方のコマンドを出す）。
     * ubuntu-gpu は Antigravity を知る gasho-daemon（1.23.2）だが、agy が見つからない。
     */
    @Test
    fun Antigravity_にログインしていない_agy_が見つからない() = devices("devices_antigravity", antigravityStates(), Route.Devices(DevicesSection.Updates))

    @Test
    fun Gasho_サーバーを戻す() = devices("devices_server_back_confirm", updating()) {
        onNodeWithText("0.28.0 に戻す").performScrollTo().performClick()
    }
}

/** 見本の端末（この端末・mac-studio・ubuntu-gpu）を `/api/devices` で答える偽の hub。 */
private fun listed(): FakeHub = FakeHub().apply { devices = SampleWorld.devices(NOW, offline = true) }

private fun devices(
    name: String,
    state: AppState = SampleWorld.appState(NOW, offline = true),
    start: Route = Route.Devices(),
    hub: FakeHub = listed(),
    screen: Screen = Screen.Phone,
    before: ComposeUiTest.() -> Unit = {},
) = captureFrame(name, state, start = start, hub = hub, screen = screen, before = before)

/** 端末の画面の縦の一覧（説明の文を持つ、動かせる所）。 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.devicesScroll(): SemanticsNodeInteraction =
    onNode(hasScrollAction() and hasAnyDescendant(hasText("Gasho サーバーに登録したブラウザと working server です。")))

/** Web の見本と同じく、端末の画面を、見えている高さの 0.85 × [times] だけ下へ動かす（60-devices-scroll-N）。 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.scrollDevices(times: Int) {
    val page = devicesScroll()
    val height = page.fetchSemanticsNode().size.height
    page.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, height * 0.85f * times) }
}

/** [更新の途中と失敗] の状態。 */
private fun updating(): AppState {
    val state = SampleWorld.appState(NOW, offline = true, updates = true)
    val server = state.server!!
    return state.copy(
        server = server.copy(
            update = HubUpdateInfo(
                canUpdate = true,
                previous = "0.28.0",
                rolledBack = UpdateRollback(from = "0.29.0", to = "0.28.1", error = "起動してすぐに止まりました。", at = NOW - 5 * 60_000),
            ),
        ),
        machines = state.machines.map { m ->
            when (m.id) {
                SampleWorld.MAC_STUDIO -> m.copy(
                    update = DaemonUpdateInfo(canUpdate = true, progress = DaemonUpdateInfo.Progress("0.42.0", DaemonUpdateStep.Install, NOW)),
                    agents = m.agents.orEmpty() + (AgentKind.Claude.value to AgentInfo(status = AgentStatus.LoginRequired, version = "3.4.1")),
                )
                SampleWorld.UBUNTU_GPU -> m.copy(
                    update = DaemonUpdateInfo(canUpdate = true, progress = DaemonUpdateInfo.Progress("0.42.0", DaemonUpdateStep.Restart, NOW - 3 * 60_000)),
                )
                else -> m
            }
        },
    )
}

/** [Antigravity_にログインしていない_agy_が見つからない] の状態。ubuntu-gpu は、オフラインの見本をつながったことにする。 */
private fun antigravityStates(): AppState {
    val state = SampleWorld.appState(NOW, offline = true)
    return state.copy(
        machines = state.machines.map { m ->
            when (m.id) {
                SampleWorld.MAC_STUDIO -> m.copy(
                    agents = m.agents.orEmpty() + (AgentKind.Antigravity.value to AgentInfo(status = AgentStatus.LoginRequired, version = "1.5.26", canLaunch = true)),
                )
                SampleWorld.UBUNTU_GPU -> m.copy(connected = true, lastSeen = NOW, daemonVersion = "1.23.2")
                else -> m
            }
        },
    )
}

/** [更新に失敗した] の状態。mac-studio の 0.99.0 への更新が失敗した。 */
private fun failed(): AppState {
    val state = SampleWorld.appState(NOW, offline = true)
    val error = "Error: Cannot find module '/Users/me/.nvm/versions/node/v24.11.1/lib/node_modules/@4rtofl/gasho_daemon_cli/dist/cli.js'"
    return state.copy(
        machines = state.machines.map { m ->
            if (m.id != SampleWorld.MAC_STUDIO) m else m.copy(update = DaemonUpdateInfo(canUpdate = true, failed = UpdateFailure(version = "0.99.0", error = error, at = NOW)))
        },
    )
}
