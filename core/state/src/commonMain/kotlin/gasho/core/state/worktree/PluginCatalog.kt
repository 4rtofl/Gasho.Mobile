// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.CatalogPlugin
import gasho.core.protocol.PluginCatalog
import gasho.core.protocol.PluginInfo

// Web の `apps/web/src/lib/plugin-catalog.ts` の写しと、それが使う `apps/web/src/plugins/definition.ts` の `apiSupported`
// （Gasho.Web 26464e6）。GashoPlugins のカタログ（docs/plugins.md、P10）に新しい版がある、または載っていない入れたプラグイン。
// ドロワーの「プラグイン」の札に使う。

/**
 * Web の画面が動かせるプラグインの API の版（Web の `@gasho/plugin-sdk` の `PLUGIN_API`、26464e6 の値）。
 * Web はこれと比べて、自分が読み込めるプラグインだけを数える。アプリはプラグインを動かさないので、比べる版は [apiSupported]・
 * [updateCount] の引数で変えられる。
 */
const val PLUGIN_API = "1.21"

private val API = Regex("(\\d+)\\.(\\d+)")

/** [api] 向けに書いたプラグインを動かせるか: [pluginApi] と major が同じで、minor が [pluginApi] の minor 以下（数として比べる）。 */
fun apiSupported(api: String, pluginApi: String = PLUGIN_API): Boolean {
    // Web の `PLUGIN_API.split(".").map(Number)` と `minor ?? 0`: 2 つ目が無ければ 0、数でなければ何とも合わない。
    val own = pluginApi.split('.').map { it.toDoubleOrNull() ?: Double.NaN }
    val major = own[0]
    val minor = own.getOrNull(1) ?: 0.0
    // Web の `/^(\d+)\.(\d+)$/`。Kotlin の `$` は最後の改行の前でも合うので、全体が合うかで見る。
    val m = API.matchEntire(api) ?: return false
    return m.groupValues[1].toDouble() == major && m.groupValues[2].toDouble() <= minor
}

private val PLUGIN_VERSION = Regex("^(\\d+)\\.(\\d+)\\.(\\d+)(?:-([0-9A-Za-z.-]+))?")

private class PluginVersion(val nums: List<Double>, val pre: String?)

private fun parsePluginVersion(v: String): PluginVersion {
    val m = PLUGIN_VERSION.find(v) ?: return PluginVersion(listOf(0.0, 0.0, 0.0), null)
    return PluginVersion((1..3).map { m.groupValues[it].toDouble() }, m.groups[4]?.value)
}

/**
 * プラグインの版（`1.2.0`、`1.2.0-beta.1`）を比べる。[a] が [b] より古ければ負（Gasho サーバーと同じ比べ方）。Web の名前は
 * `compareVersions` だが、gasho-daemon の版を比べる [compareVersions] と同じパッケージに置くので名前を変えた。
 */
fun comparePluginVersions(a: String, b: String): Int {
    val x = parsePluginVersion(a)
    val y = parsePluginVersion(b)
    for (i in 0 until 3) if (x.nums[i] != y.nums[i]) return if (x.nums[i] < y.nums[i]) -1 else 1
    if (x.pre == y.pre) return 0
    if (x.pre == null) return 1
    if (y.pre == null) return -1
    return if (x.pre < y.pre) -1 else 1
}

/** 入れたプラグインのうち、カタログに新しい版があるものを、id ごとに。作っている途中のプラグイン（リンク）は、カタログから更新しないので除く。 */
fun updatesOf(infos: List<PluginInfo>, catalog: PluginCatalog?): Map<String, CatalogPlugin> {
    val out = LinkedHashMap<String, CatalogPlugin>()
    for (info in infos) {
        if (info.dev) continue
        val newer = catalog?.plugins?.firstOrNull { it.id == info.id } ?: continue
        val version = info.manifest.version.truthy()
        if (version == null || comparePluginVersions(newer.version, version) > 0) out[info.id] = newer
    }
    return out
}

/** 今、更新できる入れたプラグインの数: 新しい版があり、それを [pluginApi] で動かせるもの。 */
fun updateCount(infos: List<PluginInfo>, catalog: PluginCatalog?, pluginApi: String = PLUGIN_API): Int =
    updatesOf(infos, catalog).values.count { apiSupported(it.api, pluginApi) }

/**
 * カタログに載っていない入れたプラグイン（GashoPlugins で名前が変わった、または消えた）の id。カタログを最後に読んだのが
 * うまくいったときだけ。作っている途中のプラグインは除く。これで消すことはしない（Gasho サーバーは、形の違うカタログの項目を
 * 除くので、使っているプラグインが一緒に消えてしまう）。
 */
fun notInCatalog(infos: List<PluginInfo>, catalog: PluginCatalog?): Set<String> {
    if (catalog == null || (catalog.checkedAt ?: 0L) == 0L || catalog.error.truthy() != null) return emptySet()
    val listed = catalog.plugins.mapTo(HashSet()) { it.id }
    return infos.filter { !it.dev && it.id !in listed }.mapTo(LinkedHashSet()) { it.id }
}
