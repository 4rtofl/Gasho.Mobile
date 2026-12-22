// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 4rtofl/Gasho.Mobile#2 の受ける側の決まり 3 つと、その完了の条件のテスト。 */
class ReceivingRulesTest {
    private fun read(json: String): HubToClient = GashoJson.decodeFromString(HubToClient.serializer(), json)

    private fun write(message: ClientToHub): String = GashoJson.encodeToString(ClientToHub.serializer(), message)

    private val session = """{"sessionId":"s1","cwd":"/repo","status":"idle","rcMode":"server","prLinks":[]}"""

    private fun machine(sessions: String = "[$session]") =
        """{"id":"m1","name":"mac","connected":true,"lastSeen":1700000000000,"sessions":$sessions}"""

    @Test
    fun 変わったセッションだけの_machine_sessions_と_machine_の_sessionsSeq_を読み_features_と_machine_get_を書く() {
        val diff = read("""{"type":"machine.sessions","machine":"m1","seq":42,"ids":["s0","s1"],"sessions":[$session]}""")

        val m = assertIs<HubToClient.MachineSessions>(diff)
        assertEquals("m1", m.machine)
        assertEquals(42L, m.seq)
        assertEquals(listOf("s0", "s1"), m.ids)
        assertEquals("s1", m.sessions.single().sessionId)
        val whole = read("""{"type":"machine","machine":${machine().dropLast(1)},"sessionsSeq":41}}""")
        assertEquals(41L, assertIs<HubToClient.Machine>(whole).machine.sessionsSeq)
        // 古い Gasho サーバーは sessionsSeq を送らない。
        assertNull(assertIs<HubToClient.Machine>(read("""{"type":"machine","machine":${machine()}}""")).machine.sessionsSeq)

        assertEquals("""{"type":"features","features":["machine.sessions"]}""", write(ClientToHub.Features(features = listOf(ClientFeature.MachineSessions))))
        assertEquals("""{"type":"machine.get","machine":"m1"}""", write(ClientToHub.MachineGet("m1")))
    }

    @Test
    fun 知らない_type_のメッセージを落とさずに読む() {
        val message = read("""{"type":"future.thing","machine":"m1","n":1}""")

        assertIs<HubToClient.Unknown>(message)
        assertEquals("future.thing", message.type)
        assertEquals(JsonPrimitive("m1"), message.json["machine"])
    }

    @Test
    fun type_の無いメッセージも落とさずに読む() {
        val message = read("""{"machine":"m1"}""")

        assertIs<HubToClient.Unknown>(message)
        assertNull(message.type)
    }

    @Test
    fun 知らない_type_の発言の塊を落とさずに読む() {
        val message = read(
            """{"type":"transcript.append","machine":"m1","sessionId":"s1","entries":[
                {"uuid":"u1","role":"assistant","blocks":[{"type":"text","text":"はい"},{"type":"thinking","text":"…"}]}
            ]}""",
        )

        val blocks = assertIs<HubToClient.TranscriptAppend>(message).entries.single().blocks
        assertEquals(TranscriptBlock.Text("はい"), blocks[0])
        assertEquals("thinking", assertIs<TranscriptBlock.Unknown>(blocks[1]).type)
    }

    @Test
    fun 返答の札に付いた_G2RUSL_の文を読み_付いていない返答と分ける() {
        val message = read(
            """{"type":"transcript.append","machine":"m1","sessionId":"s1","entries":[{"uuid":"u1","role":"assistant","blocks":[
                {"type":"text","text":"[g2:6tqf2d]","cards":[{"ticket":"6tqf2d","source":"<Card/>","words":"題\\n文","later":1}]},
                {"type":"text","text":"はい"}
            ]}]}""",
        )

        val blocks = assertIs<HubToClient.TranscriptAppend>(message).entries.single().blocks
        assertEquals(TranscriptBlock.Text("[g2:6tqf2d]", cards = listOf(ReplyCard(ticket = "6tqf2d", source = "<Card/>", words = "題\n文"))), blocks[0])
        assertNull(assertIs<TranscriptBlock.Text>(blocks[1]).cards)
    }

    @Test
    fun 知らない文字列の値をそのまま持つ() {
        val message = read("""{"type":"machine","machine":${machine("""[{"sessionId":"s1","cwd":"/repo","status":"sleeping","rcMode":"cloud","prLinks":[]}]""")}}""")

        val s = assertIs<HubToClient.Machine>(message).machine.sessions.single()
        assertEquals(SessionStatus("sleeping"), s.status)
        assertEquals("cloud", s.rcMode.value)
        assertTrue(s.status !in SessionStatus.known)
    }

    @Test
    fun 知っている_type_の知らないフィールドを読み飛ばす() {
        val message = read("""{"type":"machine.removed","id":"m1","reason":"gone"}""")

        assertEquals(HubToClient.MachineRemoved("m1"), message)
    }

    @Test
    fun 省けるフィールドの無いと空の配列を分けて読む() {
        val absent = read("""{"type":"machine","machine":${machine()}}""")
        val empty = read("""{"type":"machine","machine":${machine("""[{"sessionId":"s1","cwd":"/repo","status":"idle","rcMode":"server","prLinks":[],"previousSessionIds":[],"background":[]}]""")}}""")

        val a = assertIs<HubToClient.Machine>(absent).machine.sessions.single()
        val e = assertIs<HubToClient.Machine>(empty).machine.sessions.single()
        assertNull(a.previousSessionIds)
        assertNull(a.background)
        assertEquals(emptyList(), e.previousSessionIds)
        assertEquals(emptyList(), e.background)
    }

    @Test
    fun 省けるフィールドの無いと空を分けて書く() {
        val withoutFiles = write(ClientToHub.Command("r1", "m1", SessionCommand.SessionInput("s1", "やって")))
        val withNoFiles = write(ClientToHub.Command("r1", "m1", SessionCommand.SessionInput("s1", "やって", files = emptyList())))

        assertEquals(
            """{"type":"session.input","sessionId":"s1","text":"やって","requestId":"r1","machine":"m1"}""",
            withoutFiles,
        )
        assertEquals(
            """{"type":"session.input","sessionId":"s1","text":"やって","files":[],"requestId":"r1","machine":"m1"}""",
            withNoFiles,
        )
    }

    @Test
    fun 小数の整数を四捨五入して読む() {
        val message = read(
            """{"type":"machine","machine":{"id":"m1","name":"mac","connected":true,"lastSeen":1700000000000.4,"sessions":[
                {"sessionId":"s1","cwd":"/repo","status":"busy","rcMode":"server","prLinks":[{"number":12.5,"url":"u","repository":"o/r"}],
                 "pid":4242.5,"pendingInputs":1.49,"costUSD":0.125,
                 "tokens":{"input":10.5,"output":2.4,"cacheWrite":0,"cacheRead":1e3},
                 "tokenHours":[[1699999200000.6,{"input":1,"output":2,"cacheWrite":3,"cacheRead":4.5}]]}
            ]}}""",
        )

        val m = assertIs<HubToClient.Machine>(message).machine
        val s = m.sessions.single()
        assertEquals(1700000000000L, m.lastSeen)
        assertEquals(4243, s.pid)
        assertEquals(1, s.pendingInputs)
        assertEquals(13, s.prLinks.single().number)
        assertEquals(0.125, s.costUSD)
        assertEquals(TokenUsage(input = 11, output = 2, cacheWrite = 0, cacheRead = 1000), s.tokens)
        assertEquals(TokenHour(1699999200001L, TokenUsage(1, 2, 3, 5)), s.tokenHours?.single())
    }

    @Test
    fun 小数の整数を含む日ごとのトークンを読む() {
        val message = read("""{"type":"token.days","days":{"m1":[["2026-12-03",1200.5],["2026-12-04",7]]},"reported":true}""")

        assertEquals(
            HubToClient.TokenDays(mapOf("m1" to listOf(TokenDay("2026-12-03", 1201), TokenDay("2026-12-04", 7))), reported = true),
            message,
        )
    }

    @Test
    fun 知らない_type_のメッセージを読んだまま書き戻す() {
        val json = """{"type":"future.thing","n":1}"""

        assertEquals(json, GashoJson.encodeToString(HubToClient.serializer(), read(json)))
    }

    @Test
    fun working_server_への操作に_requestId_と_machine_を足して書き_同じ形に読み戻す() {
        val command = ClientToHub.Command(
            requestId = "r1",
            machine = "m1",
            command = SessionCommand.PermissionAnswer(
                sessionId = "s1",
                permissionId = "p1",
                decision = PermissionDecision.Allow,
                answers = listOf(QuestionAnswer(picked = listOf(0, 2), text = "ほか")),
            ),
        )

        val json = write(command)

        assertEquals("permission.answer", GashoJson.parseToJsonElement(json).jsonObject["type"].let { (it as JsonPrimitive).content })
        assertEquals(command, GashoJson.decodeFromString(ClientToHub.serializer(), json))
    }

    @Test
    fun 中身の無いメッセージを_type_だけで書く() {
        assertEquals("""{"type":"ping"}""", write(ClientToHub.Ping))
        assertEquals(HubToClient.Pong, read("""{"type":"pong"}"""))
    }

    @Test
    fun プラグインの操作に_requestId_を足して書く() {
        val json = write(ClientToHub.Plugin("r2", PluginCommand.PluginEnable("github", enabled = false)))

        assertEquals("""{"type":"plugin.enable","plugin":"github","enabled":false,"requestId":"r2"}""", json)
    }
}
