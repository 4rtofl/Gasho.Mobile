// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app

import com.russhwolf.settings.Settings
import gasho.core.client.KtorHubTransport
import gasho.core.client.RegistrationStore
import gasho.core.client.gashoHttpClient
import gasho.core.state.AppBuild
import gasho.core.state.AppStore
import gasho.core.state.composer.Composer
import gasho.core.state.files.FileDrafts
import gasho.core.state.prefs.BackgroundListPrefs
import gasho.core.state.prefs.ChatTextPrefs
import gasho.core.state.prefs.DevicePrefs
import gasho.core.state.prefs.HomeTilePrefs
import gasho.core.state.prefs.OutsideDismissedPrefs
import gasho.core.state.prefs.PanelPrefs
import gasho.core.state.prefs.SessionHeaderPrefs
import gasho.core.state.prefs.SessionTabPrefs
import gasho.core.state.prefs.SettingsSectionPrefs
import gasho.core.state.prefs.WorktreeListPrefs
import gasho.core.state.route.Navigator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * アプリの部品を、プロセスに 1 つずつ持つ（docs/architecture.md の「つなぎ合わせ」）。端末ごとの入り口
 * （Android の `GashoApplication`・iOS の `MainViewController`・デスクトップの `main`）が、起動したときに [startApp] で 1 回作る。
 * Android で Activity が作り直されても、状態と開いている画面はここに残る。テストは、偽の hub の上の [store] を渡して作る。
 */
class AppGraph(
    val store: AppStore,
    val navigator: Navigator,
    /** 端末の設定（Web の localStorage）。キーごとの読み書きは、次のものが受け持つ。 */
    prefs: DevicePrefs,
    /** この端末の登録。Claude が送った画像を Gasho サーバーから読むときに、Cookie を付ける（テストでは null）。 */
    val registrations: RegistrationStore? = null,
    /** 動いているアプリの端末と版（設定の画面の版の欄）。 */
    val build: AppBuild,
) {
    /** ドロワーの worktree の一覧のために端末に置く値。 */
    val worktreeList = WorktreeListPrefs(prefs)

    /** ホームのタイルの並び。 */
    val homeTiles = HomeTilePrefs(prefs)

    /** worktree ごとのセッションのタブの並び。 */
    val sessionTabs = SessionTabPrefs(prefs)

    /** 会話の文字の大きさ。 */
    val chatText = ChatTextPrefs(prefs)

    /** 設定の画面で開いている欄。 */
    val settingsSections = SettingsSectionPrefs(prefs)

    /** 「Gasho の外で…」の帯を閉じた会話。 */
    val outsideDismissed = OutsideDismissedPrefs(prefs)

    /** 入力欄の上の「バックグラウンドで実行中」の一覧を出すか。 */
    val backgroundList = BackgroundListPrefs(prefs)

    /** ファイルのパネルで選んだ折り返しと出し方、ブランチのグラフのブランチの一覧を開くか。 */
    val panels = PanelPrefs(prefs)

    /** セッションごとの入力欄の中身と、ここから送った発言。送る処理は、画面を離れても続く。 */
    val composer = Composer(store)

    /** ファイルのパネルで書いているファイル。ほかの画面へ行っても残す。 */
    val fileDrafts = FileDrafts()

    /** セッションの画面のヘッダーを出すか（広い窓では端末に置き、スマホではセッションの画面を開くたびに閉じる）。 */
    val sessionHeader = SessionHeaderPrefs(prefs)

    /** worktree ごとに最後に開いたセッション（`rememberOpened`。Web と同じく保存しない）。セッションの画面（回 5）が書く。 */
    val lastOpened = MutableStateFlow<Map<String, String>>(emptyMap())

    /** 画面の上のお知らせ（Web の `lib/notice.ts`）。閉じるまで出し、新しいものは前のものを置き換える。 */
    val notice = MutableStateFlow<String?>(null)
}

/**
 * アプリの部品を作って動かし始める。登録は [registrations] に、端末の設定は [settings] に置く。[build] は動いているアプリの端末と版。
 * [network] があれば、ネットワークが戻ったときにすぐつなぎ直す。
 */
fun startApp(registrations: RegistrationStore, settings: Settings, build: AppBuild, network: NetworkWatcher? = null): AppGraph {
    // 画面の thread で動かす（`AppStore` は 1 本の thread で動かす）。届いた JSON は裏の thread で読む。
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val store = AppStore(registrations, KtorHubTransport(gashoHttpClient()), scope, decodeContext = Dispatchers.Default)
    val graph = AppGraph(store, Navigator(), DevicePrefs(settings), registrations, build)
    store.start()
    network?.start { store.retryNow() }
    return graph
}

/** ネットワークが戻ったら、画面の thread で知らせる（Web の `online`）。 */
fun interface NetworkWatcher {
    fun start(onRestored: () -> Unit)
}
