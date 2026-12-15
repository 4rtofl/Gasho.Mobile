// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import gasho.core.protocol.PermissionRequestInfo
import gasho.core.protocol.ScreenLevel
import gasho.core.protocol.ScreenSession
import gasho.core.state.route.Route
import gasho.core.testing.FakeHub
import gasho.core.testing.SampleSenju
import gasho.core.testing.SampleWorld
import gasho.core.testing.SampleWorld.Ids
import gasho.core.testing.SampleWorld.MAC_STUDIO
import gasho.core.testing.Screen
import kotlin.test.Test

private const val NOW = SHOT_NOW

/**
 * Senju（Beta 機能 senju、4rtofl/Gasho.Epic#782、4rtofl/Gasho.Mobile#56）の画面。本物の Gasho サーバーはまだ Senju のメッセージを
 * 送らないので、見本の状態（[SampleSenju]）で撮る。Web の見本は無く、Gasho.Web#271 の画面の形（言葉と並び）にそろえる。
 */
@OptIn(ExperimentalTestApi::class)
class SenjuScreenshotTest {
    private fun world(ask: PermissionRequestInfo? = SampleSenju.ask(NOW)) =
        SampleSenju.world(SampleWorld.appState(NOW, offline = true, readSessions = setOf(Ids.WAITING)), NOW, ask = ask)

    private fun session(name: String, ask: PermissionRequestInfo, before: ComposeUiTest.() -> Unit = {}) =
        captureFrame(name, world(ask), start = Route.Session(MAC_STUDIO, Ids.WAITING), before = before)

    /** 問いのカード「ubuntu-x11 の画面を見る」と、「今回だけ」「このセッションのあいだ」「断る」。 */
    @Test
    fun 見る問い() = session("senju_ask_view", SampleSenju.ask(NOW))

    /** ほかのセッション（#42）が操作しているときの問い。「今回だけ」を出さず、「このセッションに移す」と「断る」だけ。 */
    @Test
    fun ほかのセッションが操作している問い() =
        session("senju_ask_holder", SampleSenju.ask(NOW, level = ScreenLevel.Operate, holder = ScreenSession(MAC_STUDIO, Ids.BUSY)))

    /** 「断る」を押したあとの、エージェントに伝える文の欄と「断る」「戻る」。 */
    @Test
    fun 断る() = session("senju_ask_refuse", SampleSenju.ask(NOW)) { onNodeWithText("断る").performClick() }

    /** ホームのセッションのカード。許可のある #42 にだけ、「DELL-PC・操作する」「Mac mini・見る」と「画面を許す」の帯が出る。 */
    @Test
    fun セッションのカードの帯() = captureFrame("senju_home", world()) { scrollHomeTo(hasText("#42 ログイン画面のエラー表示")) }

    /** 「画面を許す」のダイアログ。端末（様子つき。「使わせない」の win-lab は選べない）と、できること。 */
    @Test
    fun 画面を許す() = captureFrame("senju_grant", world()) {
        scrollHomeTo(hasText("#42 ログイン画面のエラー表示"))
        onNodeWithText("画面を許す").performClick()
        waitForIdle()
        onNodeWithText("Mac mini").performClick()
    }

    /** 端末の画面の「Senju」の節。接続中で #42 が操作している DELL-PC と、人の操作が要る Mac mini。 */
    @Test
    fun 端末の画面() = captureFrame("senju_devices", world(), start = Route.Devices(), hub = listed()) {
        scrollDevicesTo("Senju")
    }

    /** 同じ節の続き。止まっている ubuntu-x11 と、オフラインで「使わせない」の win-lab。 */
    @Test
    fun 端末の画面の続き() = captureFrame("senju_devices_more", world(), start = Route.Devices(), hub = listed()) {
        scrollDevicesTo("ubuntu-x11")
    }

    /** 幅の広い形の端末の画面（iPad の横）。 */
    @Test
    fun 端末の画面_iPad_横() = captureFrame("senju_devices_ipad_land", world(), start = Route.Devices(), hub = listed(), screen = Screen.TabletLand) {
        scrollDevicesTo("Senju")
    }
}

/** 端末の画面を、[text] の文字の上端が、見えている所の上端から 12dp の所に来るまで動かす。 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.scrollDevicesTo(text: String) {
    val page = onNode(hasScrollAction() and hasAnyDescendant(hasText("Gasho サーバーに登録したブラウザと working server です。")))
    val node = onNode(hasText(text)).fetchSemanticsNode()
    val top = page.fetchSemanticsNode().boundsInRoot.top
    val margin = 12f * node.layoutInfo.density.density
    page.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, node.positionInRoot.y - top - margin) }
    waitForIdle()
}

/** 見本の端末を `/api/devices` で答える偽の hub。 */
private fun listed(): FakeHub = FakeHub().apply { devices = SampleWorld.devices(NOW, offline = true) }
