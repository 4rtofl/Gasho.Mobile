// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.protocol.GashoJson
import gasho.core.protocol.GashoNotification
import gasho.core.protocol.GitGraph
import gasho.core.protocol.HubToClient
import gasho.core.protocol.MachineHookEvent
import gasho.core.protocol.MachineMemory
import gasho.core.protocol.NotificationKind
import gasho.core.protocol.TokenDay
import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptRole
import gasho.core.protocol.SessionStatus
import gasho.core.protocol.TokenUsage
import gasho.core.testing.FakeHub.Companion.machine
import gasho.core.testing.FakeHub.Companion.machineSessions
import gasho.core.testing.FakeHub.Companion.session
import gasho.core.testing.FakeHub.Companion.snapshot
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** 届いたメッセージで状態を変える決まり（Web の `lib/store.ts` の `handle()`）。 */
class ReduceTest {
    private val now = 1_765_000_000_000

    private fun event(i: Int, name: String = "PreToolUse") = MachineHookEvent(sessionId = "s1", event = name, at = i.toLong(), machine = "mac")

    private fun notification(i: Int) =
        GashoNotification(id = "n$i", machine = "mac", sessionId = "s1", at = i.toLong(), kind = NotificationKind.Done, title = "#$i", read = false)

    private fun entry(uuid: String) = TranscriptEntry(uuid = uuid, role = TranscriptRole.Assistant, blocks = listOf(TranscriptBlock.Text(uuid)))

    private fun graph(root: String) = GitGraph(root = root, branches = emptyList(), commits = emptyList(), truncated = false)

    @Test
    fun 最初の_snapshot_で一覧をそろえ_古い_Gasho_サーバーなら記録を_event_から拾う() {
        val events = (1..400).map { event(it, if (it % 100 == 0) "Gasho:session.launch" else "PreToolUse") }
        val s = reduce(AppState(), snapshot(machine("mac")).copy(events = events), now)

        assertEquals(true, s.synced)
        assertEquals(MAX_EVENTS, s.events.size)
        assertEquals(400L, s.events.last().at)
        assertEquals(listOf(100L, 200L, 300L, 400L), s.operations.map { it.at })
    }

    @Test
    fun 指示の時刻は_snapshot_で受け取り_そのあと届いた指示を足す_古い_Gasho_サーバーなら持たない() {
        val latest = listOf(event(5, "Gasho:session.rename"))
        var s = reduce(AppState(), snapshot(machine("mac")).copy(operations = latest, sentAt = listOf(1L, 2L)), now)
        assertEquals(listOf(1L, 2L), s.sent)
        s = reduce(s, HubToClient.Event(event(6, "Gasho:session.input")), now)
        s = reduce(s, HubToClient.Event(event(7, "Gasho:session.rename")), now)
        assertEquals(listOf(1L, 2L, 6L), s.sent)
        assertEquals(listOf(5L, 6L, 7L), s.operations.map { it.at })

        var old = reduce(AppState(), snapshot(machine("mac")).copy(operations = latest), now)
        old = reduce(old, HubToClient.Event(event(6, "Gasho:session.input")), now)
        assertEquals(null, old.sent)
        assertEquals(listOf(5L, 6L), old.operations.map { it.at })
    }

    @Test
    fun アカウントや知らない項目を載せた_working_server_も一覧に出す() {
        val json = """{"type":"snapshot","notifications":[],"events":[],"machines":[
            {"id":"b","name":"ubuntu","connected":true,"lastSeen":1,"sessions":[],"canManageAccounts":true,
             "accounts":{"claude":{"accounts":[{"id":"home","status":"available","email":"a@example.com","default":true}],
               "login":{"loginId":"l1","url":"https://claude.ai/oauth","needsCode":true,"startedAt":1}},
               "antigravity":{"accounts":[],"future":1}},"somethingNew":{"x":1}},
            {"id":"a","name":"Mac","connected":false,"lastSeen":1,"sessions":[]}
        ]}"""
        val s = reduce(AppState(), GashoJson.decodeFromString(HubToClient.serializer(), json), now)

        assertEquals(true, s.synced)
        assertEquals(listOf("ubuntu", "Mac"), s.machines.map { it.name })
        assertEquals("a@example.com", s.machines.first().accounts?.claude?.accounts?.single()?.email)
    }

    @Test
    fun working_server_は置き換えて名前の順に並べる() {
        var s = reduce(AppState(), snapshot(machine("b", "ubuntu"), machine("a", "Mac")), now)
        s = reduce(s, HubToClient.Machine(machine("b", "ubuntu", sessions = listOf(session("s9")))), now)
        s = reduce(s, HubToClient.Machine(machine("c", "linux")), now)

        assertEquals(listOf("linux", "Mac", "ubuntu"), s.machines.map { it.name })
        assertEquals(listOf("s9"), s.machines.last().sessions.map { it.sessionId })
    }

    /** seq が 1 の mac（s1・s2・s3）と ubuntu。 */
    private fun withMac(): AppState = reduce(
        AppState(),
        snapshot(
            machine("mac", "Mac", sessions = listOf(session("s1"), session("s2"), session("s3"))).copy(sessionsSeq = 1),
            machine("b", "ubuntu").copy(sessionsSeq = 7),
        ),
        now,
    )

    @Test
    fun seq_が前の_1_つ先の_machine_sessions_は_変わったセッションだけを入れ替える() {
        val s0 = withMac()
        val before = s0.machines.first()
        val tokens = TokenUsage(input = 1, output = 2, cacheWrite = 3, cacheRead = 4)
        val after = before.copy(sessions = before.sessions.map { if (it.sessionId == "s2") it.copy(tokens = tokens) else it }, sessionsSeq = 2)

        val s1 = reduce(s0, machineSessions(after, "s2"), now)

        assertFalse(s0.missedSessions(machineSessions(after, "s2")))
        val mac = s1.machines.first()
        assertEquals(after, mac)
        assertEquals(2L, mac.sessionsSeq)
        assertSame(before.sessions[0], mac.sessions[0])
        assertNotSame(before.sessions[1], mac.sessions[1])
        assertEquals(tokens, mac.sessions[1].tokens)
        assertSame(before.sessions[2], mac.sessions[2])
        // ほかの working server はそのまま。
        assertSame(s0.machines[1], s1.machines[1])
    }

    @Test
    fun machine_sessions_は_ids_の順に並べ_足したセッションを入れ_無いセッションを消す() {
        val s0 = withMac()
        val before = s0.machines.first()
        val s4 = session("s4", status = SessionStatus.Busy)
        // s2 が消え、s4 が足され、s3 が先頭に来た。
        val after = before.copy(sessions = listOf(before.sessions[2], s4, before.sessions[0]), sessionsSeq = 2)

        val mac = reduce(s0, machineSessions(after, "s4"), now).machines.first()

        assertEquals(listOf("s3", "s4", "s1"), mac.sessions.map { it.sessionId })
        assertSame(before.sessions[2], mac.sessions[0])
        assertSame(before.sessions[0], mac.sessions[2])
        assertEquals(SessionStatus.Busy, mac.sessions[1].status)

        // 続けてもう 1 つ（seq 3）。全部消えた。
        val empty = reduce(reduce(s0, machineSessions(after, "s4"), now), machineSessions(after.copy(sessions = emptyList(), sessionsSeq = 3)), now)
        assertEquals(emptyList(), empty.machines.first().sessions)
        assertEquals(3L, empty.machines.first().sessionsSeq)
    }

    @Test
    fun 当てられない_machine_sessions_は捨て_もう持っているもののほかは取りこぼしとする() {
        val s0 = withMac()
        val mac = s0.machines.first()
        fun check(message: HubToClient.MachineSessions, missed: Boolean) {
            assertSame(s0, reduce(s0, message, now), "$message を当てた")
            assertEquals(missed, s0.missedSessions(message), "$message")
        }

        // seq が飛んだ。
        check(machineSessions(mac.copy(sessionsSeq = 3)), missed = true)
        // 知らないセッションの id が、変わったものに入っていない。
        check(machineSessions(mac.copy(sessions = mac.sessions + session("s9"), sessionsSeq = 2)), missed = true)
        // 知らない working server。
        check(machineSessions(machine("x").copy(sessionsSeq = 2)), missed = true)
        // 頼み直した machine が先に届いて、もう持っている。
        check(machineSessions(mac.copy(sessionsSeq = 1)), missed = false)
        check(machineSessions(mac.copy(sessionsSeq = 0)), missed = false)
        // 古い Gasho サーバーの machine（sessionsSeq が無い）には当てられない。
        val old = reduce(AppState(), snapshot(machine("mac", sessions = listOf(session("s1")))), now)
        assertTrue(old.missedSessions(machineSessions(machine("mac", sessions = listOf(session("s1"))).copy(sessionsSeq = 1))))
    }

    @Test
    fun machine_全体を受けたら_sessionsSeq_も置き換える() {
        var s = withMac()
        s = reduce(s, HubToClient.Machine(machine("mac", "Mac", sessions = listOf(session("s5"))).copy(sessionsSeq = 9)), now)
        assertEquals(9L, s.machines.first().sessionsSeq)
        assertEquals(listOf("s5"), s.machines.first().sessions.map { it.sessionId })

        // その次の 1 つ（seq 10）から当たる。
        val after = s.machines.first().copy(sessions = listOf(session("s5"), session("s6")), sessionsSeq = 10)
        s = reduce(s, machineSessions(after, "s6"), now)
        assertEquals(after, s.machines.first())

        // つなぎ直しの snapshot（gasho-hub が起動し直して、数え直した）。
        s = reduce(s, snapshot(machine("mac", "Mac").copy(sessionsSeq = 0)), now)
        assertEquals(0L, s.machines.single().sessionsSeq)
    }

    @Test
    fun 消えた_working_server_のものはすべて忘れる() {
        var s = AppState(
            machines = listOf(machine("mac"), machine("ubuntu")),
            memory = mapOf("mac" to MachineMemory(total = 1, used = 1), "ubuntu" to MachineMemory(total = 2, used = 1)),
            tokenDays = mapOf("mac" to emptyList(), "ubuntu" to emptyList()),
            transcripts = mapOf(SessionKey("mac", "s1") to TranscriptState(), SessionKey("ubuntu", "s1") to TranscriptState()),
            files = mapOf(FileKey("mac", "s1", "a.md") to FileState()),
        )
        s = reduce(s, HubToClient.MachineRemoved("mac"), now)

        assertEquals(listOf("ubuntu"), s.machines.map { it.id })
        assertEquals(setOf("ubuntu"), s.memory.keys)
        assertEquals(setOf("ubuntu"), s.tokenDays?.keys)
        assertEquals(setOf(SessionKey("ubuntu", "s1")), s.transcripts.keys)
        assertEquals(emptyMap(), s.files)
    }

    @Test
    fun 届いた発言は_開いている会話にだけ_まだ無いものを足す() {
        val key = SessionKey("mac", "s1")
        var s = AppState(transcripts = mapOf(key to TranscriptState(listOf(entry("u1")), start = 0, total = 1)))
        s = reduce(s, HubToClient.TranscriptAppend("mac", "s1", listOf(entry("u1"), entry("u2"))), now)
        s = reduce(s, HubToClient.TranscriptAppend("mac", "other", listOf(entry("u3"))), now)

        assertEquals(listOf("u1", "u2"), s.transcripts[key]?.entries?.map { it.uuid })
        assertEquals(2, s.transcripts[key]?.total)
        assertEquals(setOf(key), s.transcripts.keys)
    }

    @Test
    fun 会話を読めなかったら_読み込んである発言を理由と一緒に出し続ける() {
        val key = SessionKey("mac", "s1")
        val s = reduce(
            AppState(transcripts = mapOf(key to TranscriptState(listOf(entry("u1")), start = 0, total = 1, loading = true))),
            HubToClient.TranscriptPage("mac", "s1", entries = emptyList(), start = 0, total = 0, error = "working server が答えません"),
            now,
        )

        assertEquals(TranscriptState(listOf(entry("u1")), start = 0, total = 1, loading = false, error = "working server が答えません"), s.transcripts[key])
    }

    @Test
    fun ブランチのグラフを読めなかったら_前のグラフを理由と一緒に出し続ける() {
        val key = GraphKey("mac", "s1")
        var s = reduce(AppState(), HubToClient.GitGraph("mac", "s1", graph = graph("/w")), now)
        assertEquals(GraphState(graph = graph("/w"), at = now), s.graphs[key])

        s = reduce(s, HubToClient.GitGraph("mac", "s1", repo = ""), now + 1)
        assertEquals(GraphState(graph = graph("/w"), error = READ_FAILED, at = now), s.graphs[key])
    }

    @Test
    fun 日ごとのトークンは_ホームの画面が頼むまで足さない() {
        val update = HubToClient.TokenDaysUpdate("mac", listOf(TokenDay("2026-12-04", 9)))
        assertEquals(AppState(), reduce(AppState(), update, now))

        var s = reduce(AppState(), HubToClient.TokenDays(mapOf("mac" to listOf(TokenDay("2026-12-03", 5))), reported = false), now)
        s = reduce(s, update, now)
        assertEquals(listOf(TokenDay("2026-12-03", 5), TokenDay("2026-12-04", 9)), s.tokenDays?.get("mac"))
        assertEquals(true, s.tokenDaysReported)
    }

    @Test
    fun 通知は新しい順に_200_件まで持ち_読んだ印はすべての端末でそろえる() {
        var s = AppState(notifications = (1..MAX_NOTIFICATIONS).map(::notification).reversed())
        s = reduce(s, HubToClient.Notification(notification(201)), now)
        s = reduce(s, HubToClient.NotificationRead(listOf("n201", "n200")), now)

        assertEquals(MAX_NOTIFICATIONS, s.notifications.size)
        assertEquals(listOf("n201", "n200", "n199"), s.notifications.take(3).map { it.id })
        assertEquals(listOf(true, true, false), s.notifications.take(3).map { it.read })
        assertEquals("n2", s.notifications.last().id)
    }

    @Test
    fun 知らないメッセージと答えは_状態を変えない() {
        val s = AppState(synced = true)

        assertSame(s, reduce(s, HubToClient.Unknown("hub.future", JsonObject(emptyMap())), now))
        assertSame(s, reduce(s, HubToClient.Pong, now))
    }
}
