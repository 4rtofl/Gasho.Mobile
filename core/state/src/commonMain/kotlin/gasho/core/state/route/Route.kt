// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.route

import gasho.core.state.route.UriEncoding.decodeComponent
import gasho.core.state.route.UriEncoding.encodeComponent

/**
 * アプリの画面。Web の `lib/route.ts` の `Route` と 1 対 1 にし、Web の URL（`#/s/…`）と行き来できる（[parseHash]・[hrefOf]）。
 * `machine` は working server の id。
 */
sealed interface Route {
    data object Home : Route

    /** [section]: 出たときにスクロールする欄（`#/devices/updates`）。 */
    data class Devices(val section: DevicesSection? = null) : Route

    /** [plugin]: 開いてスクロールするプラグインの欄（`#/settings/p/<plugin>`）。 */
    data class Settings(val plugin: String? = null) : Route

    data object Plugins : Route

    /** プラグインのページ（`#/p/<plugin>/<page>?<params>`）。[panel] があれば、その横のパネル。 */
    data class PluginPage(
        val plugin: String,
        val page: String,
        val params: Map<String, String> = emptyMap(),
        val panel: PagePanel? = null,
    ) : Route

    /** セッション（`#/s/<machine>/<sessionId>`）。[panel] があれば、スマホではセッションの代わりにパネルを出す。 */
    data class Session(val machine: String, val sessionId: String, val panel: SessionPanel? = null) : Route

    /** セッションを開いていない worktree（`#/w/<machine>/<一番上のフォルダー>`）。[view] はプラグインのタブの画面。 */
    data class Worktree(val machine: String, val path: String, val view: WorktreeView? = null) : Route
}

enum class DevicesSection(val segment: String) { Updates("updates") }

/** セッションのパネル。 */
sealed interface SessionPanel {
    /** ブランチのグラフ。[repo]: セッションのフォルダーがリポジトリでないときの、中のリポジトリ。 */
    data class Graph(val repo: String? = null) : SessionPanel

    /** フォルダー。[path]: セッションのフォルダーからの `/` 区切りの場所（フォルダーそのものは null か空）。 */
    data class Files(val path: String? = null) : SessionPanel

    /** ファイル。[path]: セッションのフォルダーからの `/` 区切りの場所。 */
    data class File(val path: String) : SessionPanel

    /** プラグインのパネル。 */
    data class Plugin(val plugin: String, val id: String, val params: Map<String, String> = emptyMap()) : SessionPanel
}

/** プラグインのタブが worktree に開く画面。 */
data class WorktreeView(val plugin: String, val id: String, val params: Map<String, String> = emptyMap())

/** プラグインのページの横のパネル。 */
data class PagePanel(val id: String, val params: Map<String, String> = emptyMap())

private val PLUGIN_ID = Regex("[a-z][a-z0-9-]{1,31}")
private val SETTINGS = Regex("#/settings/p/([^/?]+)")
private val WORKTREE = Regex("#/w/([^/]+)/([^/]+)(?:/p/([^/]+)/([^/]+))?")
private val PAGE = Regex("#/p/([^/]+)/([^/]+)(?:/p/([^/]+)(?:/([^/]+))?)?")
private val SESSION_PLUGIN = Regex("#/s/([^/]+)/([^/]+)/p/([^/]+)/([^/]+)")
private val SESSION_FILES = Regex("#/s/([^/]+)/([^/]+)/(files|file)(?:/(.+))?")
private val SESSION = Regex("#/s/([^/]+)/([^/]+)(?:/(graph|issues|pulls)(?:/([^/]+))?|/(issue|pull)/([1-9]\\d{0,8})(?:/([^/]+))?)?")
private val OLD_GITHUB_LINK = Regex("#/s/[^/]+/[^/]+/(issues|pulls|issue|pull)(/.*)?", RegexOption.DOT_MATCHES_ALL)

/** Web の URL のハッシュを画面にする。読めないものはホーム。 */
fun parseHash(hash: String): Route {
    when (hash) {
        "#/devices" -> return Route.Devices()
        "#/devices/updates" -> return Route.Devices(DevicesSection.Updates)
        "#/settings" -> return Route.Settings()
        "#/plugins" -> return Route.Plugins
    }
    SETTINGS.matchEntire(hash)?.let { m ->
        val plugin = m.groupValues[1]
        return if (PLUGIN_ID.matches(plugin)) Route.Settings(plugin) else Route.Home
    }
    // JavaScript の `hash.split("?", 2)` と同じく、2 つ目の `?` から後ろは捨てる。
    val parts = hash.split('?')
    val where = parts[0]
    val query = parts.getOrNull(1)

    WORKTREE.matchEntire(where)?.let { m ->
        return orHome {
            val machine = decodeComponent(m.groupValues[1])
            val path = decodeComponent(m.groupValues[2])
            val plugin = m.group(3)
            val id = m.group(4)
            if (plugin == null || id == null) return@orHome Route.Worktree(machine, path)
            val pluginId = decodeComponent(plugin)
            if (!PLUGIN_ID.matches(pluginId)) return@orHome Route.Home
            Route.Worktree(machine, path, WorktreeView(pluginId, decodeComponent(id), paramsOf(query)))
        }
    }
    PAGE.matchEntire(where)?.let { m ->
        return orHome {
            val plugin = decodeComponent(m.groupValues[1])
            if (!PLUGIN_ID.matches(plugin)) return@orHome Route.Home
            val page = Route.PluginPage(plugin, decodeComponent(m.groupValues[2]), paramsOf(query))
            val panel = m.group(3) ?: return@orHome page
            page.copy(panel = PagePanel(decodeComponent(panel), paramsOf(m.group(4))))
        }
    }
    SESSION_PLUGIN.matchEntire(where)?.let { m ->
        return orHome {
            val plugin = decodeComponent(m.groupValues[3])
            if (!PLUGIN_ID.matches(plugin)) return@orHome Route.Home
            Route.Session(
                machine = decodeComponent(m.groupValues[1]),
                sessionId = decodeComponent(m.groupValues[2]),
                panel = SessionPanel.Plugin(plugin, decodeComponent(m.groupValues[4]), paramsOf(query)),
            )
        }
    }
    // セッションのフォルダーのファイル: …/files（フォルダーそのもの）、…/files/<フォルダー>、…/file/<ファイル>。パスは `/` を残す。
    SESSION_FILES.matchEntire(hash)?.let { m ->
        return orHome {
            val machine = decodeComponent(m.groupValues[1])
            val sessionId = decodeComponent(m.groupValues[2])
            val encoded = m.group(4)
            val path = encoded?.let { decodePath(it) ?: return@orHome Route.Home }
            if (m.groupValues[3] == "file") {
                if (path == null) Route.Home else Route.Session(machine, sessionId, SessionPanel.File(path))
            } else {
                Route.Session(machine, sessionId, SessionPanel.Files(path))
            }
        }
    }
    // …/graph（/<repo> 付き）。git プラグインの前に Gasho が持っていた …/issues・…/pulls・…/issue/<番号>・…/pull/<番号>
    // （/<repo> 付き）のリンクは、git プラグインのパネルを開く。
    SESSION.matchEntire(hash)?.let { m ->
        return orHome {
            val machine = decodeComponent(m.groupValues[1])
            val sessionId = decodeComponent(m.groupValues[2])
            val repo = (m.group(4) ?: m.group(7))?.let { decodeComponent(it) }
            val where = if (repo != null) mapOf("repo" to repo) else emptyMap()
            val list = m.group(3)
            val item = m.group(5)
            val number = m.group(6)
            when {
                list == "graph" -> Route.Session(machine, sessionId, SessionPanel.Graph(repo))
                list != null -> Route.Session(machine, sessionId, SessionPanel.Plugin("git", "list", mapOf("kind" to list) + where))
                item != null && number != null -> {
                    val kind = if (item == "issue") "issues" else "pulls"
                    Route.Session(machine, sessionId, SessionPanel.Plugin("git", "item", mapOf("kind" to kind, "number" to number) + where))
                }
                else -> Route.Session(machine, sessionId)
            }
        }
    }
    return Route.Home
}

/** git プラグインの前の、Gasho の issue と pull request へのリンク（[parseHash] はプラグインのパネルを開く）。 */
fun isOldGitHubLink(hash: String): Boolean = OLD_GITHUB_LINK.matches(hash)

/** 画面の Web の URL のハッシュ。 */
fun hrefOf(route: Route): String = when (route) {
    Route.Home -> "#/"
    is Route.Devices -> route.section?.let { "#/devices/${it.segment}" } ?: "#/devices"
    is Route.Settings -> route.plugin?.let { "#/settings/p/${encodeComponent(it)}" } ?: "#/settings"
    Route.Plugins -> "#/plugins"
    is Route.PluginPage -> {
        val page = "#/p/${encodeComponent(route.plugin)}/${encodeComponent(route.page)}"
        // パネルの params は 1 つの区切りに入れる（クエリの中に `/` は入らない）。
        val panel = route.panel?.let { p ->
            val query = queryOf(p.params).removePrefix("?")
            "/p/${encodeComponent(p.id)}" + if (query.isNotEmpty()) "/$query" else ""
        } ?: ""
        page + panel + queryOf(route.params)
    }
    is Route.Worktree -> {
        // フォルダーは 1 つの区切りにし、`/` も符号化する。
        val base = "#/w/${encodeComponent(route.machine)}/${encodeComponent(route.path)}"
        route.view?.let { "$base/p/${encodeComponent(it.plugin)}/${encodeComponent(it.id)}${queryOf(it.params)}" } ?: base
    }
    is Route.Session -> {
        val base = "#/s/${encodeComponent(route.machine)}/${encodeComponent(route.sessionId)}"
        when (val panel = route.panel) {
            null -> base
            is SessionPanel.Plugin -> "$base/p/${encodeComponent(panel.plugin)}/${encodeComponent(panel.id)}${queryOf(panel.params)}"
            is SessionPanel.Files -> "$base/files" + (panel.path?.takeIf { it.isNotEmpty() }?.let { "/${encodePath(it)}" } ?: "")
            is SessionPanel.File -> "$base/file" + (panel.path.takeIf { it.isNotEmpty() }?.let { "/${encodePath(it)}" } ?: "")
            // "org/app" のようなリポジトリのパスは 1 つの区切りにし、`/` も符号化する。
            is SessionPanel.Graph -> "$base/graph" + (panel.repo?.takeIf { it.isNotEmpty() }?.let { "/${encodeComponent(it)}" } ?: "")
        }
    }
}

/** 画面が出すページ。横のパネルとスクロールする欄は除く。別のページは一番上から出す。 */
fun pageOf(route: Route): String = when (route) {
    is Route.Devices -> hrefOf(Route.Devices())
    is Route.PluginPage -> hrefOf(route.copy(panel = null))
    is Route.Session -> hrefOf(route.copy(panel = null))
    else -> hrefOf(route)
}

/** プラグインのページとパネルの params を、URL のクエリから読む。 */
private fun paramsOf(query: String?): Map<String, String> {
    if (query.isNullOrEmpty()) return emptyMap()
    val out = LinkedHashMap<String, String>()
    for ((k, v) in UriEncoding.decodeForm(query)) out[k] = v
    return out
}

/** プラグインのページとパネルのクエリ。1 つの場所が 1 つの URL になるよう、params を名前の順に並べる。 */
private fun queryOf(params: Map<String, String>): String {
    if (params.isEmpty()) return ""
    // Kotlin の文字列の比べ方は、JavaScript の `<` と同じく UTF-16 の単位で比べる。
    return "?" + UriEncoding.encodeForm(params.entries.sortedBy { it.key }.map { it.key to it.value })
}

/** URL の中のセッションのフォルダーの中のパス（名前ごとに符号化したもの）を読む。パスでなければ null。 */
private fun decodePath(encoded: String): String? = try {
    val path = encoded.split('/').joinToString("/") { decodeComponent(it) }
    // 名前に符号化した `/` があっても、パスの書き方の 1 つとみなす。見るのは、できた名前。
    if (path.split('/').all { it.isNotEmpty() && it != "." && it != ".." }) path else null
} catch (e: Exception) {
    null
}

/** セッションのフォルダーの中のパスを URL にする。名前は符号化し、`/` は残す。 */
private fun encodePath(path: String): String = path.split('/').joinToString("/") { encodeComponent(it) }

private fun MatchResult.group(index: Int): String? = groups[index]?.value

/** JavaScript の try/catch と同じく、URL の符号が崩れていればホームにする。 */
private inline fun orHome(block: () -> Route): Route = try {
    block()
} catch (e: Exception) {
    Route.Home
}
