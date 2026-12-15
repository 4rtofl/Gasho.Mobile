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
import gasho.core.testing.FakeHub.Companion.machine
import gasho.core.testing.FakeHub.Companion.session
import gasho.core.testing.FakeHub.Companion.snapshot
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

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
