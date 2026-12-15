// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.CatalogPlugin
import gasho.core.protocol.DaemonUpdateInfo
import gasho.core.protocol.DaemonUpdateStep
import gasho.core.protocol.HubUpdateInfo
import gasho.core.protocol.HubUpdateStep
import gasho.core.protocol.LatestVersions
import gasho.core.protocol.PluginCatalog
import gasho.core.protocol.PluginInfo
import gasho.core.protocol.PermissionRequestInfo
import gasho.core.protocol.PluginManifest
import gasho.core.protocol.ServerInfo
import gasho.core.protocol.UpdateFailure
import gasho.core.protocol.UpdateRollback
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * ドロワーの「端末」と「プラグイン」の札と、端末の画面の更新の欄に使う計算。Web の `apps/web/test/daemon-update.test.ts`・
 * `server-update.test.ts`・`plugin-definition.test.ts` のうち、写した関数の分の写し。`plugin-catalog.ts` は Web にテストが
 * 無いので足した。
 */
class UpdatesTest {
    private fun m(daemonVersion: String? = null, update: DaemonUpdateInfo? = null, connected: Boolean = true) =
        machine("m", name = "ubuntu", connected = connected, daemonVersion = daemonVersion, update = update)

    @Test
    fun 版は部分ごとに数として比べる() {
        assertEquals(1, compareVersions("0.10.0", "0.9.9"))
        assertEquals(0, compareVersions("0.15.0", "0.15.0"))
        assertEquals(-1, compareVersions("0.14.2", "0.15.0"))
        assertEquals(0, compareVersions("1.0", "1.0.0"))
    }

    @Test
    fun 更新は新しい版だけを_つながっていて更新でき_更新の途中でない_gasho_daemon_に出す() {
        val latest = LatestVersions(daemon = "0.16.0", checkedAt = 1)
        val can = DaemonUpdateInfo(canUpdate = true)
        assertEquals("0.16.0", updateTo(m("0.15.0", can), latest))
        assertNull(updateTo(m("0.16.0", can), latest))
        assertNull(updateTo(m("0.17.0", can), latest))
        assertNull(updateTo(m("0.15.0", can, connected = false), latest))
        assertNull(updateTo(m("0.15.0", DaemonUpdateInfo(canUpdate = false)), latest))
        assertNull(updateTo(m("0.14.0"), latest))
        assertNull(updateTo(m("0.15.0", DaemonUpdateInfo(canUpdate = true, progress = DaemonUpdateInfo.Progress("0.16.0", DaemonUpdateStep.Check, 1))), latest))
        assertNull(updateTo(m("0.15.0", can), null))
        // 更新のあとの確かめの途中は、また更新できる。ひとりでに戻った版は出すが、知らせない。
        val trial = DaemonUpdateInfo(canUpdate = true, progress = DaemonUpdateInfo.Progress("0.15.0", DaemonUpdateStep.Trial, 1))
        assertEquals("0.16.0", updateTo(m("0.15.0", trial), latest))
        val back = DaemonUpdateInfo(canUpdate = true, rolledBack = UpdateRollback(from = "0.16.0", to = "0.15.0", at = 1))
        assertEquals("0.16.0", updateTo(m("0.15.0", back), latest))
        assertNull(updateToTell(m("0.15.0", back), latest))
        assertEquals("0.16.0", updateToTell(m("0.15.0", can), latest))
    }

    @Test
    fun 確かめるあいだの文は_gasho_daemon_が決めた長さを言う() {
        assertTrue("（1分ほど。" in trialLabel(60_000))
        assertTrue("（20秒ほど。" in trialLabel(20_000))
        // Gasho サーバーが伝えない長さ（1 時間を超える）は、違う長さを言わずに、長さを言わない。
        assertFalse("ほど" in trialLabel(null))
    }

    @Test
    fun 更新が触れる送る入力と権限の確認を数え_画面から読んだ質問は数えない() {
        fun request(id: String) = PermissionRequestInfo(id = id, toolName = "Bash", input = "{}", at = 1)
        val m = machine(
            "m",
            sessions = listOf(
                session("a", pendingInputs = 2).copy(permissionRequests = listOf(request("p1"))),
                session("b").copy(permissionRequests = listOf(request("question:1"))),
            ),
        )
        assertEquals(PendingWork(inputs = 2, requests = 1), pendingWork(m))
    }

    @Test
    fun 変更は0_xなら_Gasho_Legacy_の_1_x_からはそれぞれのリポジトリの_またぐなら新しい方のリリース() {
        assertEquals("https://github.com/4rtofl/Gasho.Legacy/compare/daemon-v0.40.0...daemon-v0.41.0", changesUrl("0.40.0", "0.41.0"))
        assertEquals("https://github.com/4rtofl/Gasho.Daemon/compare/daemon-v1.0.2...daemon-v1.1.0", changesUrl("1.0.2", "1.1.0"))
        assertEquals("https://github.com/4rtofl/Gasho.Daemon/compare/daemon-v1.1.0...daemon-v1.0.2", changesUrl("1.1.0", "1.0.2"))
        assertEquals("https://github.com/4rtofl/Gasho.Daemon/releases/tag/daemon-v1.0.2", changesUrl("0.41.0", "1.0.2"))
        assertEquals("https://github.com/4rtofl/Gasho.Daemon/releases/tag/daemon-v1.0.2", changesUrl("1.0.2", "0.41.0"))
        assertEquals("https://github.com/4rtofl/Gasho.Hub/compare/hub-v1.0.0...hub-v1.1.0", hubChangesUrl("1.0.0", "1.1.0"))
        assertEquals("https://github.com/4rtofl/Gasho.Hub/releases/tag/hub-v1.0.0", hubChangesUrl("0.28.1", "1.0.0"))
        assertEquals("https://github.com/4rtofl/Gasho.Legacy/compare/hub-v0.28.0...hub-v0.28.1", hubChangesUrl("0.28.0", "0.28.1"))
    }

    @Test
    fun すべて更新は_新しい版を動かすか_失敗するか_working_server_が無くなるまで待つ() {
        fun progress(step: DaemonUpdateStep) = DaemonUpdateInfo(canUpdate = true, progress = DaemonUpdateInfo.Progress("0.16.0", step, 1))
        val can = DaemonUpdateInfo(canUpdate = true)
        // 様子が始めたと言うより前に答えが来た: まだ。
        assertEquals(UpdateOutcome.Running, updateOutcome(m("0.15.0", can), "0.16.0", null, seen = false))
        assertEquals(UpdateOutcome.Running, updateOutcome(m("0.15.0", progress(DaemonUpdateStep.Install)), "0.16.0", null, seen = true))
        // 動かし直している: つながり直すまで。
        assertEquals(UpdateOutcome.Running, updateOutcome(m("0.15.0", progress(DaemonUpdateStep.Restart), connected = false), "0.16.0", null, seen = true))
        // 新しい版で戻った（確かめている途中か、そのあと）。
        assertEquals(UpdateOutcome.Done, updateOutcome(m("0.16.0", progress(DaemonUpdateStep.Trial)), "0.16.0", null, seen = true))
        assertEquals(UpdateOutcome.Done, updateOutcome(m("0.16.0", can), "0.16.0", null, seen = false))
        // 進み具合を見たあと、それが消えた（ひとりでに戻ったときなど）。
        assertEquals(UpdateOutcome.Done, updateOutcome(m("0.15.0", can), "0.16.0", null, seen = true))
        // 始めてからの失敗。前から出ていた失敗は数えない。
        val failed = DaemonUpdateInfo(canUpdate = true, failed = UpdateFailure(version = "0.16.0", error = "npm error", at = 5))
        assertEquals(UpdateOutcome.Failed, updateOutcome(m("0.15.0", failed), "0.16.0", null, seen = false))
        assertEquals(UpdateOutcome.Running, updateOutcome(m("0.15.0", failed), "0.16.0", 5, seen = false))
        assertEquals(UpdateOutcome.Gone, updateOutcome(null, "0.16.0", null, seen = true))
    }

    private fun server(version: String = "0.1.0", update: HubUpdateInfo = HubUpdateInfo(canUpdate = true)) =
        ServerInfo(version = version, web = "hub-0.1.0", update = update)

    @Test
    fun Gasho_サーバーの更新は新しい版だけを_更新でき_途中でないときに出す() {
        val latest = LatestVersions(hub = "0.2.0", checkedAt = 1)
        assertEquals("0.2.0", hubUpdateTo(server(), latest))
        assertNull(hubUpdateTo(server("0.2.0"), latest))
        assertNull(hubUpdateTo(server("0.3.0"), latest))
        assertNull(hubUpdateTo(server(update = HubUpdateInfo(canUpdate = false, reason = "clone")), latest))
        assertNull(hubUpdateTo(server(update = HubUpdateInfo(canUpdate = true, progress = HubUpdateInfo.Progress("0.2.0", HubUpdateStep.Drain, 1))), latest))
        // 確かめの途中は、もっと新しい版に更新できる。
        assertEquals("0.2.0", hubUpdateTo(server(update = HubUpdateInfo(canUpdate = true, progress = HubUpdateInfo.Progress("0.1.0", HubUpdateStep.Trial, 1))), latest))
        assertNull(hubUpdateTo(server(), LatestVersions(checkedAt = 1)))
        assertNull(hubUpdateTo(null, latest))

        // ひとりでに戻った版は出すが、ドロワーは知らせない。
        val back = server(update = HubUpdateInfo(canUpdate = true, rolledBack = UpdateRollback(from = "0.2.0", to = "0.1.0", at = 1, error = "boom")))
        assertEquals("0.2.0", hubUpdateTo(back, latest))
        assertNull(hubUpdateToTell(back, latest))
        assertEquals("0.2.1", hubUpdateToTell(back, LatestVersions(hub = "0.2.1", checkedAt = 1)))
        assertEquals("0.2.0", hubUpdateToTell(server(), latest))
    }

    @Test
    fun プラグインは_API_の_major_が同じで_minor_が自分以下のものを動かせる() {
        val (major, minor) = PLUGIN_API.split('.').map { it.toInt() }
        assertTrue(apiSupported(PLUGIN_API))
        assertTrue(apiSupported("$major.0"))
        assertTrue(apiSupported("$major.${maxOf(0, minor - 1)}"))
        // 1.9 は 1.10 より古い（文字としては "9" が "10" の後ろでも）。
        assertEquals(minor >= 9, apiSupported("$major.9"))
        assertFalse(apiSupported("$major.${minor + 1}"))
        assertFalse(apiSupported("${major + 1}.0"))
        assertFalse(apiSupported("${major - 1}.$minor"))
        for (odd in listOf("$major", "$major.$minor.0", "$major.x", "", " $PLUGIN_API")) assertFalse(apiSupported(odd), odd)
        // 比べる版を変えられる。
        assertTrue(apiSupported("2.3", pluginApi = "2.5"))
        assertFalse(apiSupported("2.3", pluginApi = "2"))
        assertTrue(apiSupported("2.0", pluginApi = "2"))
    }

    private fun installed(id: String, version: String, dev: Boolean = false) = PluginInfo(
        id = id,
        manifest = PluginManifest(id = id, name = id, version = version, api = PLUGIN_API),
        dev = dev,
        enabled = true,
        values = emptyMap(),
        shared = emptyMap(),
    )

    private fun listed(id: String, version: String, api: String = PLUGIN_API) =
        CatalogPlugin(id = id, name = id, version = version, api = api, daemon = false, release = "r", file = "f", sha256 = "s", size = 1)

    private fun catalog(vararg plugins: CatalogPlugin, checkedAt: Long? = 1, error: String? = null) =
        PluginCatalog(repo = "4rtofl/GashoPlugins", checkedAt = checkedAt, plugins = plugins.toList(), error = error)

    @Test
    fun プラグインの版は数を比べ_同じならプレリリースの無いものが新しい() {
        assertTrue(comparePluginVersions("1.10.0", "1.9.0") > 0)
        assertTrue(comparePluginVersions("1.2.0-beta.1", "1.2.0") < 0)
        assertTrue(comparePluginVersions("1.2.0", "1.2.0-beta.1") > 0)
        assertTrue(comparePluginVersions("1.2.0-beta.2", "1.2.0-beta.1") > 0)
        assertEquals(0, comparePluginVersions("1.2.0", "1.2.0"))
        // 形の違う版は 0.0.0。
        assertEquals(0, comparePluginVersions("x", "0.0.0"))
    }

    @Test
    fun 札の数は更新できるプラグインとカタログに載っていないプラグインを数える() {
        val infos = listOf(installed("notes", "1.0.0"), installed("git", "2.0.0"), installed("future", "1.0.0"), installed("mine", "0.1.0", dev = true), installed("gone", "1.0.0"))
        val cat = catalog(listed("notes", "1.1.0"), listed("git", "2.0.0"), listed("future", "1.1.0", api = "9.0"), listed("mine", "9.9.9"))
        assertEquals(listOf("notes", "future"), updatesOf(infos, cat).keys.toList())
        // この画面で動かせない API の版は数えない。
        assertEquals(1, updateCount(infos, cat))
        assertEquals(setOf("gone"), notInCatalog(infos, cat))
        // カタログを読めていない、または最後に読むのに失敗したときは、載っていないとは言わない。
        assertEquals(emptySet<String>(), notInCatalog(infos, catalog(checkedAt = null)))
        assertEquals(emptySet<String>(), notInCatalog(infos, catalog(error = "403")))
        assertEquals(emptySet<String>(), notInCatalog(infos, null))
        assertEquals(0, updateCount(infos, null))
    }
}
