// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performSemanticsAction
import com.russhwolf.settings.MapSettings
import gasho.core.protocol.EffortLevel
import gasho.core.state.AppState
import gasho.core.state.prefs.CHAT_TEXT_KEY
import gasho.core.state.prefs.SETTINGS_OPEN_KEY
import gasho.core.state.route.Route
import gasho.core.testing.SampleWorld
import gasho.core.testing.Screen
import kotlin.test.Test

private const val NOW = SHOT_NOW

/**
 * 回 12 の設定の画面を、Web の見本と同じ大きさで描く（docs/screens.md の「12. 設定、プラグイン」）。
 * 見本: 62-settings、62-settings-scroll-1〜3（すべて畳んだまま）。欄を開いたものは、Web の見本が無いので、同じ画面の見本と並べる。
 */
@OptIn(ExperimentalTestApi::class)
class SettingsScreenshotTest {
    /** 幅の広い形（見本の 75-settings-ipad-land）。見本はオフラインの working server も入れて撮った（サイドバーに出る）。 */
    @Test
    fun 設定_iPad_横() = settings("settings_ipad_land", state = SampleWorld.appState(NOW, offline = true), screen = Screen.TabletLand)

    @Test
    fun 設定() = settings("settings")

    @Test
    fun 設定を下へ_1() = settings("settings_scroll_1") { scrollSettings(1) }

    @Test
    fun 設定を下へ_2() = settings("settings_scroll_2") { scrollSettings(2) }

    @Test
    fun 設定を下へ_3() = settings("settings_scroll_3") { scrollSettings(3) }

    /** 会話の文字の大きさを 16px にして、欄を開いた（「標準に戻す」と、見本の会話）。 */
    @Test
    fun 会話の文字の大きさ() = settings("settings_chat_text", open = listOf("chat-text"), chatText = 16)

    /** 既定のエージェント・モデル・Effort を開いた。Effort は High。 */
    @Test
    fun 既定のエージェントとモデルと_Effort() = settings(
        "settings_defaults",
        state = SampleWorld.appState(NOW).let { it.copy(server = it.server!!.copy(defaultEffort = EffortLevel.High)) },
        open = listOf("default-agent", "default-model", "default-effort"),
    ) { scrollSettings(1) }

    /** 版の欄を開いた。Gasho サーバーと mac-studio の gasho-daemon に、新しい版が公開されている。 */
    @Test
    fun バージョン() = settings("settings_versions", state = SampleWorld.appState(NOW, offline = true, updates = true), open = listOf("versions")) { scrollSettings(3) }
}

private fun settings(
    name: String,
    state: AppState = SampleWorld.appState(NOW),
    open: List<String> = emptyList(),
    chatText: Int? = null,
    screen: Screen = Screen.Phone,
    before: ComposeUiTest.() -> Unit = {},
) {
    val prefs = MapSettings()
    if (open.isNotEmpty()) prefs.putString(SETTINGS_OPEN_KEY, open.joinToString(",", "[", "]") { "\"$it\"" })
    chatText?.let { prefs.putString(CHAT_TEXT_KEY, it.toString()) }
    captureFrame(name, state, start = Route.Settings(), settings = prefs, screen = screen, before = before)
}

/** Web の見本と同じく、設定の画面を、見えている高さの 0.85 × [times] だけ下へ動かす（62-settings-scroll-N）。 */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.scrollSettings(times: Int) {
    val page = onNode(hasScrollAction() and hasAnyDescendant(hasText("この端末で使う設定です。スマホと PC で別々に決められます。")))
    val height = page.fetchSemanticsNode().size.height
    page.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, height * 0.85f * times) }
}
