package gasho.feature.home

import gasho.core.protocol.EffortLevel
import gasho.core.protocol.MachineHookEvent
import gasho.core.protocol.MachineMemory
import gasho.core.protocol.NotificationKind
import gasho.core.protocol.SessionStatus
import gasho.core.state.MAX_OPERATIONS
import gasho.core.state.format.MemoryLevel
import gasho.core.state.route.Route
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
        val tile = sentTile(ops, now, tokyo)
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
        assertNull(sentTile(full, now, tokyo).previous)
        // いちばん古いものが 48 時間より前なら、記録が満杯でも前の 24 時間はそろっている。
        val old = listOf(sent(now - 49 * hour)) + full.drop(1)
        assertEquals(0, sentTile(old, now, tokyo).previous)
        assertEquals(0, sentTile(emptyList(), now, tokyo).previous)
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
}
