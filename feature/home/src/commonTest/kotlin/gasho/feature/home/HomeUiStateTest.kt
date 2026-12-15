// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import gasho.core.client.PROMPT_TOOLS
import gasho.core.protocol.BetaFeature
import gasho.core.protocol.BetaInfo
import gasho.core.protocol.BetaStatus
import gasho.core.protocol.EffortLevel
import gasho.core.protocol.MachineHookEvent
import gasho.core.protocol.MachineMemory
import gasho.core.protocol.NotificationKind
import gasho.core.protocol.ReleaseChannel
import gasho.core.protocol.SessionStatus
import gasho.core.protocol.TokenDay
import gasho.core.protocol.TokenHour
import gasho.core.protocol.TokenUsage
import gasho.core.state.MAX_OPERATIONS
import gasho.core.state.format.MemoryLevel
import gasho.core.state.route.Route
import gasho.core.testing.SampleSenju
import gasho.core.testing.SampleWorld
import gasho.core.testing.SampleWorld.Ids
import gasho.core.testing.SampleWorld.MAC_STUDIO
import gasho.core.testing.SampleWorld.UBUNTU_GPU
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** ホームに出す値（[homeUiState]）を、Web の見本（11-home・10-home-empty）と同じ状態で確かめる。 */
class HomeUiStateTest {
    private val now = 1_796_353_200_000L
    private val tokyo = TimeZone.of("Asia/Tokyo")
    private val hour = 3_600_000L

    private fun ui(state: gasho.core.state.AppState = SampleWorld.appState(now, offline = true)) = homeUiState(state, now, tokyo)

    @Test
    fun 見出しの文は_台数とGashoから始めたセッションの数() {
        assertEquals("2 台の working server・9 セッション", ui().summary)
        assertEquals("0 台の working server・0 セッション", ui(SampleWorld.empty(now)).summary)
    }

    @Test
    fun 状態ごとの数は_つながっている台のセッションを数え_名前は2件までと残りの件数() {
        val ui = ui()
        assertEquals(StateTile(count = 1, names = "#42 ログイン画面のエラー表示", total = 8), ui.busy)
        assertEquals(StateTile(count = 3, names = "README を英語でも書く、#51 通知の設定 ほか 1 件", total = 8), ui.waiting)
        assertEquals(4, ui.idle.count)
        assertEquals(StateTile(count = 0, names = "なし", total = 0), ui(SampleWorld.empty(now)).busy)
    }

    @Test
    fun セッションは確認待ち_作業中_待機中の順で_オフラインの台のものは最後() {
        val cards = ui().sessions
        assertEquals(
            listOf(
                "README を英語でも書く", "#51 通知の設定", "#60 設定の画面を分ける", "#42 ログイン画面のエラー表示", "#38 一覧の並べ順",
                SampleWorld.LONG_NAME, "notes-gasho", "API の設計の相談", "学習のスクリプトを直す",
            ),
            cards.map { it.title },
        )
        assertEquals(listOf("3 分前", "8 分前", "12 分前", "たった今", "45 分前", "3 時間前", "4 時間前", "昨日", "たった今"), cards.map { it.time })
        val offline = cards.last()
        assertNull(offline.status, "オフラインの台のセッションは、状態の札の代わりに「オフライン」と書く")
        assertEquals("ml · main · ubuntu-gpu", offline.place)
        assertEquals(Route.Session(UBUNTU_GPU, Ids.OFFLINE), offline.open)
    }

    @Test
    fun カードの札と文() {
        val cards = ui().sessions.associateBy { it.title }
        val busy = cards.getValue("#42 ログイン画面のエラー表示")
        assertEquals(listOf(SessionChip("Opus 5.5"), SessionChip("High")), busy.chips)
        assertEquals("258万 トークン", busy.tokens)
        assertEquals("4rtofl/gasho-app · feat/42-login-error · mac-studio", busy.place)
        assertEquals("permission", cards.getValue("README を英語でも書く").waiting)
        assertEquals("質問への回答を待っています", cards.getValue("#51 通知の設定").waiting)
        assertEquals(listOf(SessionChip("送信待ち 1", ChipKind.Pending)), cards.getValue("#38 一覧の並べ順").chips)
        assertNull(busy.waiting)
    }

    @Test
    fun モデルの名前の_default_は外し_知らない_effort_は出さない() {
        val state = SampleWorld.appState(now).let { s ->
            s.copy(
                machines = s.machines.map { m ->
                    m.copy(
                        sessions = m.sessions.map {
                            if (it.sessionId == Ids.BUSY) it.copy(model = "Opus 5.5 (default)", effort = EffortLevel("ultra"), ultracode = true) else it
                        },
                    )
                },
            )
        }
        val busy = homeUiState(state, now, tokyo).sessions.first { it.open.sessionId == Ids.BUSY }
        assertEquals(listOf(SessionChip("Opus 5.5"), SessionChip("Ultracode", ChipKind.Ultracode)), busy.chips)
    }

    @Test
    fun Fast_の札は_prompt_tools_が有効なときだけ_Ultracode_の右に出す() {
        val base = SampleWorld.appState(now).let { s ->
            s.copy(
                machines = s.machines.map { m ->
                    m.copy(sessions = m.sessions.map { if (it.sessionId == Ids.BUSY) it.copy(model = "Opus 5.5", effort = null, ultracode = true, fast = true) else it })
                },
            )
        }
        fun chips(state: gasho.core.state.AppState) = homeUiState(state, now, tokyo).sessions.first { it.open.sessionId == Ids.BUSY }.chips
        assertEquals(listOf(SessionChip("Opus 5.5"), SessionChip("Ultracode", ChipKind.Ultracode)), chips(base))

        val feature = BetaFeature(
            id = PROMPT_TOOLS,
            name = "入力欄のツールのボタン（Ultracode と Fast）",
            description = "",
            epic = "4rtofl/Gasho.Epic#780",
            status = BetaStatus.Trial,
            default = false,
            requires = mapOf("web" to "1.70.0"),
            on = true,
            chosen = true,
            enabled = true,
            missing = emptyList(),
        )
        val on = base.copy(beta = BetaInfo(ReleaseChannel.Beta, listOf(feature), emptyList()))
        assertEquals(
            listOf(SessionChip("Opus 5.5"), SessionChip("Ultracode", ChipKind.Ultracode), SessionChip("Fast", ChipKind.Fast)),
            chips(on),
        )
    }

    @Test
    fun 画面の帯は_senju_が有効で許可のあるセッションにだけ出す() {
        fun strips(state: gasho.core.state.AppState) = homeUiState(state, now, tokyo).sessions.mapNotNull { it.screen }
        val on = SampleSenju.world(SampleWorld.appState(now), now)

        val strip = strips(on).single()
        assertEquals(ScreenStrip(MAC_STUDIO, Ids.BUSY, online = true, grants = listOf(
            GrantLine(SampleSenju.DELL, "DELL-PC", "DELL-PC・操作する"),
            GrantLine(SampleSenju.MAC_MINI, "Mac mini", "Mac mini・見る"),
        )), strip)
        // Senju があるだけでは出さない。Beta 機能が Off なら、許可があっても出さない。
        assertEquals(emptyList(), strips(SampleWorld.appState(now).copy(senju = SampleSenju.devices(now), beta = on.beta)))
        assertEquals(emptyList(), strips(SampleSenju.world(SampleWorld.appState(now), now, on = false)))
    }

    @Test
    fun 画面を許すの端末は_様子と_使わせない端末と_操作しているセッションを持つ() {
        val choices = ui(SampleSenju.world(SampleWorld.appState(now), now)).senju
        assertEquals(listOf("DELL-PC", "Mac mini", "ubuntu-x11", "win-lab"), choices.map { it.name })
        assertEquals(listOf("接続中", "人の操作が要ります", "止まっています", "端末の設定が「使わせない」です"), choices.map { it.note })
        assertEquals(listOf(false, false, false, true), choices.map { it.off })
        assertEquals("#42 ログイン画面のエラー表示（mac-studio）", choices[0].operatorName)
        assertEquals(emptyList(), ui(SampleSenju.world(SampleWorld.appState(now), now, on = false)).senju)
    }

    @Test
    fun 通知は読んでいないものだけを_種類の絵と一緒に出す() {
        val state = SampleWorld.appState(now, offline = true)
        val notes = ui(state).notifications
        assertEquals(state.notifications.count { !it.read }, notes.size)
        val kinds = state.notifications.filter { !it.read }.associate { it.id to it.kind }
        for (n in notes) {
            val expected = when (kinds.getValue(n.id)) {
                NotificationKind.Done -> NotificationType.Success
                NotificationKind.Permission, NotificationKind.Error -> NotificationType.Warning
                else -> NotificationType.Info
            }
            assertEquals(expected, n.type)
        }
        assertEquals("3 分前", notes.first().time)
        val read = state.copy(notifications = state.notifications.map { it.copy(read = true) })
        assertEquals(emptyList(), ui(read).notifications)
    }

    @Test
    fun working_server_の行() {
        assertEquals(
            listOf(
                MachineLine(MAC_STUDIO, "mac-studio", true, "接続中・セッション 8・gasho-daemon 0.41.0"),
                MachineLine(UBUNTU_GPU, "ubuntu-gpu", false, "オフライン・最後の接続 たった今"),
            ),
            ui().machines,
        )
        assertEquals(
            "接続中・セッション 8・gasho-daemon 0.41.0（更新できます）",
            ui(SampleWorld.appState(now, updates = true)).machines.first().text,
        )
    }

    @Test
    fun メモリは_つながっている台だけ割合を出し_送らない台は未対応() {
        assertEquals(
            listOf(
                MemoryLine(MAC_STUDIO, "mac-studio", MemoryMeter(64, MemoryLevel.Normal, "41.0 / 64.0 GB"), note = null),
                MemoryLine(UBUNTU_GPU, "ubuntu-gpu", meter = null, note = "オフライン"),
            ),
            ui().memory,
        )
        val unknown = SampleWorld.appState(now).copy(memory = emptyMap())
        assertEquals(MemoryLine(MAC_STUDIO, "mac-studio", meter = null, note = "未対応"), ui(unknown).memory.single())
        val full = SampleWorld.appState(now).copy(memory = mapOf(MAC_STUDIO to MachineMemory(total = 64L shl 30, used = 60L shl 30)))
        assertEquals(MemoryLevel.Warning, ui(full).memory.single().meter?.level)
    }

    private fun sent(at: Long) = MachineHookEvent(sessionId = Ids.BUSY, event = "Gasho:session.input", at = at, machine = MAC_STUDIO)

    @Test
    fun 送った指示は_過去24時間を2時間ごとに数え_時間帯の名前は日本時間() {
        val ops = listOf(
            sent(now - 47 * hour),
            sent(now - 25 * hour),
            sent(now - 23 * hour),
            sent(now - 30 * 60_000L),
            sent(now - 60_000L),
            MachineHookEvent(sessionId = Ids.BUSY, event = "Stop", at = now - 60_000L, machine = MAC_STUDIO),
        )
        val tile = sentTile(ops, null, now, tokyo)
        assertEquals(3, tile.total)
        assertEquals(listOf(1) + List(10) { 0 } + listOf(2), tile.trend)
        // NOW は日本時間の 12 月 4 日 12:00。
        assertEquals("12:00〜14:00", tile.labels.first())
        assertEquals("10:00〜12:00", tile.labels.last())
        assertEquals(2, tile.previous)
    }

    @Test
    fun 前の24時間は_操作の記録が48時間前まで届いていなければ数えない() {
        val full = List(MAX_OPERATIONS) { sent(now - 10 * hour + it) }
        assertNull(sentTile(full, null, now, tokyo).previous)
        // いちばん古いものが 48 時間より前なら、記録が満杯でも前の 24 時間はそろっている。
        val old = listOf(sent(now - 49 * hour)) + full.drop(1)
        assertEquals(0, sentTile(old, null, now, tokyo).previous)
        assertEquals(0, sentTile(emptyList(), null, now, tokyo).previous)
        // Gasho サーバーが送った指示の時刻でも同じ。
        val times = full.map { it.at }
        assertNull(sentTile(emptyList(), times, now, tokyo).previous)
        assertEquals(0, sentTile(emptyList(), times.drop(1), now, tokyo).previous)
    }

    @Test
    fun 送った指示は_Gasho_サーバーが送った時刻から数えても_48時間分の操作の記録から数えた値と同じ() {
        // 前の 24 時間に 1 件、過去 24 時間に 5 件。ほかの操作に混ざっている。
        val inputs = listOf(30 * hour, 23 * hour + 30 * 60_000L, 21 * hour, 15 * hour, 9 * hour, hour).map { now - it }
        val ops = (inputs.map { sent(it) } + List(30) { MachineHookEvent(sessionId = Ids.BUSY, event = "Gasho:session.rename", at = now - 50 * 60_000L + it * 60_000L, machine = MAC_STUDIO) })
            .sortedBy { it.at }
        val latest = ops.takeLast(20)
        assertEquals(listOf(1, 1, 0, 0, 1, 0, 0, 1, 0, 0, 0, 1), sentTile(ops, null, now, tokyo).trend)
        // 時計が進むと区切りも動く。それでも同じ。
        for (t in listOf(now, now + 90 * 60_000L, now + 5 * hour, now + 25 * hour)) {
            assertEquals(sentTile(ops, null, t, tokyo), sentTile(latest, inputs, t, tokyo))
        }
        val state = SampleWorld.appState(now)
        assertEquals(ui(state.copy(operations = ops)).sent, ui(state.copy(operations = latest, sent = inputs)).sent)
    }

    @Test
    fun 裏で作業している待機中のセッションは作業中と数え_休止の状態は札に渡す() {
        val state = SampleWorld.appState(now).let { s ->
            s.copy(
                machines = s.machines.map { m ->
                    m.copy(sessions = m.sessions.map { if (it.sessionId == Ids.BUSY) it.copy(status = SessionStatus.Idle) else it })
                },
            )
        }
        val ui = homeUiState(state, now, tokyo)
        val cards = ui.sessions.associateBy { it.open.sessionId }
        // Ids.BUSY は裏の作業（開発サーバー）を持つ。
        assertEquals(SessionStatus.Busy, cards.getValue(Ids.BUSY).status)
        assertEquals(1, ui.busy.count)
        assertEquals(gasho.core.protocol.Hibernation.Hibernated, cards.getValue(Ids.HIBERNATED).hibernation)
    }
    /** mac-studio のセッションに、1 時間ごとのトークン（[byId]。時刻は [now] から何時間前か）を持たせる。ほかのセッションは持たない。 */
    private fun withHours(byId: Map<String, List<Pair<Int, TokenUsage>>>): gasho.core.state.AppState {
        val s = SampleWorld.appState(now)
        return s.copy(
            machines = s.machines.map { m ->
                m.copy(
                    sessions = m.sessions.map { x ->
                        x.copy(tokenHours = byId[x.sessionId]?.map { (ago, u) -> TokenHour(now - ago * hour, u) })
                    },
                )
            },
        )
    }

    @Test
    fun トークンは過去24時間を2時間ごとに数え_種類ごとの割合と_セッションごとに多い順() {
        val state = withHours(
            mapOf(
                Ids.BUSY to listOf(
                    0 to TokenUsage(input = 10, output = 20, cacheWrite = 30, cacheRead = 40),
                    23 to TokenUsage(input = 1, output = 1, cacheWrite = 1, cacheRead = 1),
                    // その前の 24 時間。
                    24 to TokenUsage(input = 5, output = 5, cacheWrite = 5, cacheRead = 5),
                    // 48 時間前は数えない。
                    48 to TokenUsage(input = 1_000, output = 0, cacheWrite = 0, cacheRead = 0),
                ),
                Ids.WAITING to listOf(1 to TokenUsage(input = 0, output = 0, cacheWrite = 0, cacheRead = 300)),
            ),
        )
        val t = ui(state).tokens
        assertEquals(404, t.total)
        assertEquals(listOf(4L) + List(10) { 0L } + listOf(400L), t.trend)
        // NOW は日本時間の 12 月 4 日 12:00。今の時（12 時台）とその前の 23 時間。
        assertEquals("13時〜15時", t.labels.first())
        assertEquals("11時〜13時", t.labels.last())
        assertEquals(
            listOf(
                TokenKindLine(TokenKind.Input, 11, "11", "2.7%"),
                TokenKindLine(TokenKind.Output, 21, "21", "5.2%"),
                TokenKindLine(TokenKind.CacheWrite, 31, "31", "7.7%"),
                TokenKindLine(TokenKind.CacheRead, 341, "341", "84.4%"),
            ),
            t.kinds,
        )
        assertEquals(listOf("$MAC_STUDIO/${Ids.WAITING}", "$MAC_STUDIO/${Ids.BUSY}"), t.sessions.map { it.key })
        assertEquals(listOf(300L, 104L), t.sessions.map { it.total })
        assertEquals(20, t.previous)
    }

    @Test
    fun トークンを使っていなければ_割合は_0_で_前の24時間は出さない() {
        val t = ui(withHours(emptyMap())).tokens
        assertEquals(0, t.total)
        assertEquals(listOf("0%", "0%", "0%", "0%"), t.kinds.map { it.share })
        assertEquals(emptyList(), t.sessions)
        assertNull(t.previous)
    }

    @Test
    fun ヒートマップは_答え待ち_送る_gasho_daemon_が無い_0件_日ごとの量を分ける() {
        val base = SampleWorld.appState(now)
        assertEquals(TokenHeatmapState.Loading, ui(base.copy(tokenDays = null)).heatmap)
        assertEquals(TokenHeatmapState.NotReported, ui(base.copy(tokenDays = emptyMap(), tokenDaysReported = false)).heatmap)
        assertEquals(TokenHeatmapState.Empty, ui(base.copy(tokenDays = mapOf(MAC_STUDIO to emptyList()), tokenDaysReported = true)).heatmap)
        val days = mapOf(
            MAC_STUDIO to listOf(TokenDay("2026-12-03", 5)),
            UBUNTU_GPU to listOf(TokenDay("2026-12-03", 7), TokenDay("2026-12-01", 1)),
        )
        // 送る gasho-daemon が無いと言われていても、量が届いていれば出す。今日は日本時間で数える。
        assertEquals(
            TokenHeatmapState.Days(listOf(TokenDay("2026-12-01", 1), TokenDay("2026-12-03", 12)), "2026-12-04"),
            ui(base.copy(tokenDays = days, tokenDaysReported = false)).heatmap,
        )
    }
}
