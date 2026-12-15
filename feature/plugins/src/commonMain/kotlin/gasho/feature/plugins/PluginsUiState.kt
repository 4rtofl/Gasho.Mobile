// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.plugins

import gasho.core.protocol.CatalogPlugin
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.PluginCatalog
import gasho.core.protocol.PluginGenre
import gasho.core.protocol.PluginInfo
import gasho.core.protocol.PluginPermission
import gasho.core.state.AppState
import gasho.core.state.NAME_ORDER
import gasho.core.state.worktree.PLUGIN_API
import gasho.core.state.worktree.apiSupported
import gasho.core.state.worktree.notInCatalog
import gasho.core.state.worktree.updatesOf

// Web の `apps/web/src/views/plugins.tsx` の、何を出すかを決める所と、`lib/plugin-genres.ts` の写し（Gasho.Web de26cba）。
// アプリはプラグインを動かさないので、Web の読み込み中・読み込めなかった理由と、セッションの一覧を決めるプラグインの注意は無い。

/** プラグインの画面に出す値。 */
data class PluginsUiState(
    val connected: Boolean,
    /** 最初の `snapshot` が届いたか。届くまでは、入っているものが分からない。 */
    val synced: Boolean,
    val machines: List<MachineInfo>,
    val catalog: PluginCatalog?,
    /** 入れたプラグイン（名前の順）。 */
    val installed: List<InstalledPlugin>,
    /** カタログにあって入れていないもの（名前の順）。 */
    val available: List<CatalogPlugin>,
    /** [available] をジャンルごとに分けたもの。カタログがジャンルを持たなければ null（分けずに並べる）。 */
    val groups: List<GenreGroup>?,
    /** 「すべて更新」が更新するもの（更新できる新しい版があるもの）。 */
    val updatable: List<InstalledPlugin>,
    /** Gasho サーバーが配る画面のプラグインの API（それより新しい API のプラグインは、追加も更新もできない）。 */
    val pluginApi: String,
)

/**
 * 入れたプラグイン 1 つ: [genre] はそのジャンルの名前、[update] はカタログにある新しい版（[canUpdate] はそれを動かせるか）、
 * [missing] はカタログに載っていないか、[note] は有効でも使われていない理由（テーマが 2 つ以上有効）。
 */
data class InstalledPlugin(
    val info: PluginInfo,
    val genre: String?,
    val update: CatalogPlugin?,
    val canUpdate: Boolean,
    val missing: Boolean,
    val note: String?,
)

/** ジャンルと、そのカタログのプラグイン。[genre] が null なら、カタログが載せていないジャンルのもの。 */
data class GenreGroup(val genre: PluginGenre?, val plugins: List<CatalogPlugin>)

fun pluginsUiState(state: AppState): PluginsUiState {
    val infos = state.plugins
    val catalog = state.catalog
    val pluginApi = state.server?.pluginApi ?: PLUGIN_API
    val updates = updatesOf(infos, catalog)
    val missing = notInCatalog(infos, catalog)
    val themes = enabledThemes(infos)
    val inUse = themes.firstOrNull()
    val installed = infos.sortedWith(compareBy(NAME_ORDER) { it.manifest.name }).map { info ->
        val update = updates[info.id]
        InstalledPlugin(
            info = info,
            genre = genreName(catalog, genreOf(info, catalog)),
            update = update,
            canUpdate = update != null && apiSupported(update.api, pluginApi),
            missing = info.id in missing,
            note = if (inUse != null && themes.drop(1).any { it.id == info.id }) {
                "テーマが2つ以上有効です。当てているのは ${inUse.manifest.name} です。使わないテーマを無効にしてください。"
            } else {
                null
            },
        )
    }
    val ids = infos.mapTo(HashSet()) { it.id }
    val available = catalog?.plugins.orEmpty().filter { it.id !in ids }.sortedWith(compareBy(NAME_ORDER) { it.name })
    return PluginsUiState(
        connected = state.connected,
        synced = state.synced,
        machines = state.machines,
        catalog = catalog,
        installed = installed,
        available = available,
        groups = byGenre(available, catalog?.genres),
        updatable = installed.filter { it.canUpdate },
        pluginApi = pluginApi,
    )
}

/** 有効なテーマ（id の順）。Web は最初の 1 つを当てる。 */
private fun enabledThemes(infos: List<PluginInfo>): List<PluginInfo> =
    infos.filter { it.enabled && !it.hash.isNullOrEmpty() && it.manifest.theme != null }.sortedBy { it.id }

/** 入れたプラグインのジャンル: 自分の（gasho-plugin.json）か、無ければカタログのその版の。 */
fun genreOf(info: PluginInfo, catalog: PluginCatalog?): String? =
    info.manifest.genre ?: catalog?.plugins?.firstOrNull { it.id == info.id }?.genre

/** ジャンルの名前（カタログが付けたもの）。カタログが載せていないジャンルなら null。 */
fun genreName(catalog: PluginCatalog?, id: String?): String? =
    id?.let { g -> catalog?.genres?.firstOrNull { it.id == g }?.name }

/**
 * カタログのプラグインを、カタログのジャンルの順に分ける。それぞれ渡した順のまま。プラグインの無いジャンルは除き、カタログが載せて
 * いないジャンルのものは最後にまとめる。カタログがジャンルを載せていなければ null。
 */
fun byGenre(plugins: List<CatalogPlugin>, genres: List<PluginGenre>?): List<GenreGroup>? {
    if (genres.isNullOrEmpty()) return null
    val known = genres.mapTo(HashSet()) { it.id }
    val groups = genres.map { g -> GenreGroup(g, plugins.filter { it.genre == g.id }) } +
        GenreGroup(null, plugins.filter { it.genre == null || it.genre !in known })
    return groups.filter { it.plugins.isNotEmpty() }
}

/** 権限の名前（Web の `PERMISSION_NAMES`）。知らないものは、そのまま。 */
private fun permissionName(p: PluginPermission): String = when (p) {
    PluginPermission.SessionInput -> "セッションに発言を送る"
    PluginPermission.SessionLaunch -> "セッションを起動する"
    PluginPermission.SessionRemove -> "セッションを削除する"
    else -> p.value
}

/** 「権限：…」の文。権限が無ければ null。 */
internal fun permissionsText(permissions: List<PluginPermission>?): String? =
    permissions?.takeIf { it.isNotEmpty() }?.let { list -> "権限：${list.joinToString("、", transform = ::permissionName)}" }

/** プラグインの API が新しすぎて追加できない理由。 */
internal fun needsApi(api: String): String = "この Gasho では使えません（プラグインの API $api が要ります）。"
