// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.testing

import gasho.core.protocol.GashoJson
import gasho.core.protocol.HubToClient
import gasho.core.protocol.NotificationKind
import gasho.core.protocol.TranscriptBlock
import gasho.core.state.AppState
import gasho.core.state.Auth
import gasho.core.state.SessionKey
import gasho.core.state.reduce
import gasho.core.testing.SampleWorld.Ids
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 見本のデータが、Web の見本を撮ったときと同じ数と決まりになっているか（tools/web-shots/world.ts）。 */
class SampleWorldTest {
    /** 2026-12-04T03:00:00.000Z（日本時間の 12 時）。 */
    private val now = 1_796_353_200_000

    /** Web の `App.tsx` のドロワーの「ホーム」の札: 読んでいない通知のうち、Gasho が始めたセッション（か、一覧に無いセッション）のもの。 */
    private fun homeBadge(state: AppState): Int = state.notifications.count { n ->
        val session = state.machines.find { it.id == n.machine }?.sessions?.find { it.sessionId == n.sessionId }
        !n.read && (session == null || session.managed == true)
    }

    @Test
    fun working_server_は_mac_studio_とオフラインの_ubuntu_gpu_の_2_台() {
        val s = SampleWorld.appState(now, offline = true)

        assertEquals(listOf("mac-studio", "ubuntu-gpu"), s.machines.map { it.name })
        assertEquals(listOf(true, false), s.machines.map { it.connected })
        val ubuntu = s.machines[1]
        // 切れたあとも、セッションと能力は残る。リポジトリは空の配列を送った。メモリは送っていない。
        assertEquals(listOf(Ids.OFFLINE), ubuntu.sessions.map { it.sessionId })
        assertEquals("0.40.2", ubuntu.daemonVersion)
        assertEquals(emptyList(), ubuntu.repos)
        assertEquals(true, ubuntu.canLaunch)
        assertEquals(setOf(SampleWorld.MAC_STUDIO), s.memory.keys)
        assertEquals(setOf(SampleWorld.MAC_STUDIO), s.tokenDays?.keys)
        // オフラインの working server の会話は、Web が頼まないので無い。
        assertTrue(s.transcripts.keys.none { it.machine == SampleWorld.UBUNTU_GPU })

        assertEquals(listOf("mac-studio"), SampleWorld.appState(now).machines.map { it.name })
    }

    @Test
    fun mac_studio_のセッションは_9_件で_Gasho_が始めたのは_8_件() {
        val sessions = SampleWorld.appState(now).machines.single().sessions

        assertEquals(9, sessions.size)
        assertEquals(8, sessions.count { it.managed == true })
        assertEquals(listOf(Ids.OUTSIDE), sessions.filter { it.managed != true }.map { it.sessionId })
    }

    @Test
    fun worktree_は_8_つで_セッションの無いものが_1_つ() {
        val mac = SampleWorld.appState(now).machines.single()
        val worktrees = mac.repos.orEmpty().single().worktrees.map { it.path }

        assertEquals(8, worktrees.size)
        assertEquals(8, mac.folderRepos?.single()?.worktreeCount)
        val withSession = mac.sessions.mapNotNull { it.worktree?.path }.toSet()
        assertEquals(7, withSession.size)
        assertEquals(listOf("${SampleWorld.REPO}-issue-80"), worktrees.filter { it !in withSession })
    }

    @Test
    fun 通知は_hook_から_gasho_hub_と同じ決まりで作り_ホームの札は_3() {
        val s = SampleWorld.appState(now)

        assertEquals(3, homeBadge(s))
        // 新しい順。
        assertEquals(
            listOf(
                Triple(NotificationKind.Permission, "README を英語でも書く が権限の確認を待っています", "git push origin main"),
                Triple(NotificationKind.Done, "#38 一覧の並べ順 の応答が終わりました", "新しい順に並べるように直しました。"),
                Triple(NotificationKind.Error, "${SampleWorld.LONG_NAME} がエラーで止まりました", "API Error: 529 Overloaded"),
            ),
            s.notifications.map { Triple(it.kind, it.title, it.body) },
        )
        // event は古い順。
        assertEquals(listOf("StopFailure", "Stop", "Notification"), s.events.map { it.event })
        assertEquals(emptyList(), s.operations)
    }

    @Test
    fun 開いたセッションの通知は既読になる() {
        assertEquals(2, homeBadge(SampleWorld.appState(now, readSessions = setOf(Ids.WAITING))))
        assertEquals(1, homeBadge(SampleWorld.appState(now, readSessions = setOf(Ids.IDLE, Ids.LONG))))
    }

    @Test
    fun 更新がある見本では_npm_の最新が動かしている版より新しい() {
        val plain = SampleWorld.appState(now)
        assertEquals(plain.machines.single().daemonVersion, plain.latest?.daemon)
        assertEquals(plain.server?.version, plain.latest?.hub)
        assertEquals(false, plain.server?.update?.canUpdate)

        val updates = SampleWorld.appState(now, updates = true)
        assertEquals("0.42.0", updates.latest?.daemon)
        assertEquals("0.29.0", updates.latest?.hub)
        assertEquals("0.41.0", updates.machines.single().daemonVersion)
        assertEquals(true, updates.machines.single().update?.canUpdate)
    }

    @Test
    fun カタログの見本は_3_つのプラグインと_2_つのジャンル() {
        assertEquals(emptyList(), SampleWorld.appState(now).catalog?.plugins)

        val catalog = SampleWorld.appState(now, catalog = true).catalog
        assertEquals(listOf("github", "kanban", "theme-sakura"), catalog?.plugins?.map { it.id })
        assertEquals(listOf("workflow", "view"), catalog?.genres?.map { it.id })
        assertEquals(listOf(true, false, false), catalog?.plugins?.map { it.daemon })
    }

    @Test
    fun 接続が切れたあとも一覧は残る() {
        val s = SampleWorld.appState(now, connected = false)

        assertEquals(false, s.connected)
        assertEquals(true, s.synced)
        assertEquals(SampleWorld.appState(now).copy(connected = false), s)
    }

    @Test
    fun working_server_が無い見本() {
        val s = SampleWorld.empty(now)

        assertEquals(emptyList(), s.machines)
        assertEquals(0, homeBadge(s))
        assertEquals(emptyMap(), s.tokenDays)
        assertEquals(false, s.tokenDaysReported)
        assertEquals(true, s.synced)
    }

    @Test
    fun snapshot_を_reduce_に渡すと_appState_と同じ一覧になる() {
        val base = AppState(auth = Auth.Registered, me = SampleWorld.me(now), hub = SampleWorld.HUB, connected = true)
        val reduced = reduce(base, SampleWorld.snapshot(now, offline = true, updates = true, catalog = true), now)
        val expected = SampleWorld.appState(now, offline = true, updates = true, catalog = true)

        assertEquals(
            expected.copy(usage = emptyMap(), tokenDays = null, tokenDaysReported = false, transcripts = emptyMap(), graphs = emptyMap(), dirs = emptyMap(), files = emptyMap()),
            reduced,
        )
    }

    @Test
    fun snapshot_は_JSON_にしても同じに読める() {
        val snapshot = SampleWorld.snapshot(now, offline = true, updates = true, catalog = true)
        val json = GashoJson.encodeToString(HubToClient.serializer(), snapshot)

        assertEquals<HubToClient>(snapshot, GashoJson.decodeFromString(HubToClient.serializer(), json))
    }

    @Test
    fun 会話は_world_ts_と同じ順と時刻で作る() {
        val transcripts = SampleWorld.transcriptsOfMac(now)
        val busy = transcripts.getValue(Ids.BUSY)

        assertEquals("shot-1", busy.first().uuid)
        assertEquals("2026-12-04T02:30:20.000Z", busy.first().ts)
        // node で world.ts の transcriptsOfMac() を同じ NOW で流した値（会話ごとの数と、最後の発言の uuid と時刻）。
        assertEquals(
            listOf(
                Triple(17, "shot-21", "2026-12-04T02:37:00.000Z"),
                Triple(4, "shot-26", "2026-12-04T02:38:40.000Z"),
                Triple(2, "shot-28", "2026-12-04T02:39:20.000Z"),
                Triple(2, "shot-30", "2026-12-04T02:40:00.000Z"),
                Triple(2, "shot-32", "2026-12-04T02:40:40.000Z"),
                Triple(2, "shot-34", "2026-12-04T02:41:20.000Z"),
                Triple(6, "shot-40", "2026-12-04T02:43:20.000Z"),
                Triple(0, null, null),
            ),
            transcripts.values.map { Triple(it.size, it.lastOrNull()?.uuid, it.lastOrNull()?.ts) },
        )
        assertEquals(listOf(Ids.BUSY, Ids.WAITING, Ids.QUESTION, Ids.PLAN, Ids.IDLE, Ids.HIBERNATED, Ids.LONG, Ids.EMPTY), transcripts.keys.toList())
        val write = transcripts.getValue(Ids.WAITING)[1].blocks.single() as TranscriptBlock.ToolUse
        assertEquals("{\n  \"file_path\": \"/Users/me/work/gasho-app/README.en.md\",\n  \"content\": \"# Gasho App\\n...\"\n}", write.input)
        // 撮るときに、これが出るまで待った。
        val last = busy.last().blocks.single() as TranscriptBlock.Text
        assertTrue(last.text.startsWith("設定の画面とプロフィールの画面にも"))
        // ツールの呼び出しと結果は、同じ id でつながる。
        val uses = busy.flatMap { it.blocks }.filterIsInstance<TranscriptBlock.ToolUse>()
        val results = busy.flatMap { it.blocks }.filterIsInstance<TranscriptBlock.ToolResult>()
        assertEquals(listOf("Read", "Bash", "Edit", "Grep"), uses.map { it.name })
        assertEquals(listOf("toolu_shot_3", "toolu_shot_6", "toolu_shot_10", "toolu_shot_18"), uses.map { it.id })
        assertEquals(uses.map { it.id }, results.map { it.toolUseId })
        assertEquals(listOf(false, true, false, false), results.map { it.isError })
        assertEquals("{\n  \"pattern\": \"catch \\\\{\\\\}\",\n  \"path\": \"src\"\n}", uses.last().input)
        // uuid はどの会話でも重ならない。
        val uuids = transcripts.values.flatten().map { it.uuid }
        assertEquals(uuids.size, uuids.toSet().size)
        assertEquals(emptyList(), transcripts.getValue(Ids.EMPTY))

        val state = SampleWorld.appState(now).transcripts.getValue(SessionKey(SampleWorld.MAC_STUDIO, Ids.BUSY))
        assertEquals(busy, state.entries)
        assertEquals(0, state.start)
        assertEquals(busy.size, state.total)
    }

    @Test
    fun 日ごとのトークンは_world_ts_と同じ日と量() {
        val days = SampleWorld.tokenDays(now)

        // node で world.ts の tokenDays() を同じ NOW で流した値。
        assertEquals(96, days.size)
        assertEquals("2026-08-07" to 91_281L, days.first().day to days.first().tokens)
        assertEquals("2026-12-03" to 559_468L, days.last().day to days.last().tokens)
        assertEquals(47_016_990L, days.sumOf { it.tokens })
        assertEquals(days.sortedBy { it.day }, days)
    }

    @Test
    fun 時刻は_JavaScript_の_toISOString_と同じ形で書く() {
        assertEquals("1970-01-01T00:00:00.000Z", isoString(0))
        assertEquals("1969-12-31T23:59:59.999Z", isoString(-1))
        assertEquals("2000-02-29T00:00:00.123Z", isoString(951_782_400_123))
        assertEquals("2026-12-04T03:00:00.000Z", isoString(now))
        assertEquals("2026-12-04", jstDay(now))
    }

    @Test
    fun ファイルの中身は_world_ts_と同じ() {
        val readme = SampleWorld.file(now, "README.md")
        assertEquals(97L, readme.size)
        assertEquals(readme.text?.length?.toLong(), readme.size)
        assertEquals("image/png", SampleWorld.file(now, "logo.png").image?.mime)
        assertEquals(listOf("login.tsx", "settings.tsx"), SampleWorld.dir(now, "src").entries.map { it.name })
        assertEquals(5, SampleWorld.graph(now).commits.size)
    }

    @Test
    fun 変わったセッションだけを受けても_machine_全体を受けたときと同じ状態になる() {
        val s0 = SampleWorld.appState(now, offline = true).let { s -> s.copy(machines = s.machines.map { it.copy(sessionsSeq = 41) }) }
        val mac = s0.machines.first { it.id == SampleWorld.MAC_STUDIO }
        // 作業中のセッションのトークンだけが増えた。
        val after = mac.copy(
            sessions = mac.sessions.map { s -> if (s.sessionId == Ids.BUSY) s.copy(tokens = s.tokens?.let { it.copy(output = it.output + 1_000) }) else s },
            sessionsSeq = 42,
        )
        val whole = HubToClient.Machine(after)
        val diff = FakeHub.machineSessions(after, Ids.BUSY)

        assertEquals(reduce(s0, whole, now), reduce(s0, diff, now))
        // 1 通は、全部のセッションを載せた machine より、ずっと小さい。
        val wholeBytes = GashoJson.encodeToString(HubToClient.serializer(), whole).encodeToByteArray().size
        val diffBytes = GashoJson.encodeToString(HubToClient.serializer(), diff).encodeToByteArray().size
        assertTrue(diffBytes * 2 < wholeBytes, "machine.sessions $diffBytes B、machine $wholeBytes B")
    }
}
