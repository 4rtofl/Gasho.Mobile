// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** Senju（Beta 機能 senju、4rtofl/Gasho.Epic#782、4rtofl/Gasho.Mobile#56）の欄の付いたメッセージと、付いていないメッセージを読み書きできるか。 */
class SenjuTest {
    private fun read(json: String): HubToClient = GashoJson.decodeFromString(HubToClient.serializer(), json)

    private fun write(message: ClientToHub): String = GashoJson.encodeToString(ClientToHub.serializer(), message)

    private val dell = """{"id":"d1","name":"DELL-PC","connected":true,"lastSeen":1700000000000.6,"version":"0.1.0","platform":"windows",
        "screens":[{"id":"\\\\.\\DISPLAY1","name":"DELL U2723QE","primary":true,"width":2560,"height":1440,"scale":1.5}],
        "commands":["screenshot","click","type_text"],"policy":"ask",
        "operator":{"machine":"mac","sessionId":"s1","name":"画面の確かめ"}}"""

    private val ubuntu = """{"id":"d2","name":"ubuntu-x11","connected":false,"screens":[],"policy":"view","stopped":true,"needsHuman":"ロック画面です"}"""

    private fun machine(sessions: String) = """{"id":"mac","name":"mac","connected":true,"lastSeen":1,"sessions":[$sessions]}"""

    private fun session(extra: String) = """{"sessionId":"s1","cwd":"/w","status":"waiting","rcMode":"server","prLinks":[]$extra}"""

    @Test
    fun snapshot_の_senju_を読む() {
        val message = read("""{"type":"snapshot","machines":[],"notifications":[],"events":[],"senju":[$dell,$ubuntu]}""")

        val senju = assertIs<HubToClient.Snapshot>(message).senju!!
        val d = senju[0]
        assertEquals("DELL-PC", d.name)
        assertEquals(1700000000001, d.lastSeen)
        assertEquals(SenjuPlatform.Windows, d.platform)
        assertEquals(SenjuScreen(id = "\\\\.\\DISPLAY1", name = "DELL U2723QE", primary = true, width = 2560, height = 1440, scale = 1.5), d.screens.single())
        assertEquals(listOf(ScreenAction.Screenshot, ScreenAction.Click, ScreenAction.TypeText), d.commands)
        assertEquals(SenjuPolicy.Ask, d.policy)
        assertEquals(ScreenSession("mac", "s1", "画面の確かめ"), d.operator)
        assertNull(d.stopped)

        val u = senju[1]
        assertEquals(true, u.stopped)
        assertEquals("ロック画面です", u.needsHuman)
        assertEquals(emptyList(), u.screens)
        assertNull(u.platform)
        assertNull(u.commands)
        assertNull(u.operator)
    }

    @Test
    fun senju_の欄の無い_snapshot_も読む() {
        val message = read("""{"type":"snapshot","machines":[],"notifications":[],"events":[]}""")

        assertNull(assertIs<HubToClient.Snapshot>(message).senju)
    }

    @Test
    fun senju_の知らせを読む() {
        val message = read("""{"type":"senju","devices":[$ubuntu]}""")

        assertEquals("ubuntu-x11", assertIs<HubToClient.Senju>(message).devices.single().name)
    }

    @Test
    fun 知らない設定とデスクトップも落とさずに持つ() {
        val message = read("""{"type":"senju","devices":[{"id":"d3","name":"n","connected":true,"screens":[],"policy":"later","platform":"haiku"}]}""")

        val d = assertIs<HubToClient.Senju>(message).devices.single()
        assertEquals(SenjuPolicy("later"), d.policy)
        assertEquals(SenjuPlatform("haiku"), d.platform)
    }

    @Test
    fun セッションの画面の許可と_画面の問いを読む() {
        val ask = """{"id":"p1","toolName":"mcp__gasho__screenshot","input":"{}","at":1,"always":"このセッションのあいだ、画面を操作する",
            "screen":{"device":"d1","deviceName":"DELL-PC","level":"operate","holder":{"machine":"mac","sessionId":"s2"}}}"""
        val grants = """"screenGrants":[{"device":"d1","deviceName":"DELL-PC","level":"operate"},{"device":"d2","deviceName":"Mac mini","level":"view"}]"""
        val message = read("""{"type":"machine","machine":${machine(session(""",$grants,"permissionRequests":[$ask]"""))}}""")

        val s = assertIs<HubToClient.Machine>(message).machine.sessions.single()
        assertEquals(
            listOf(ScreenGrant("d1", "DELL-PC", ScreenLevel.Operate), ScreenGrant("d2", "Mac mini", ScreenLevel.View)),
            s.screenGrants,
        )
        val r = s.permissionRequests!!.single()
        assertEquals(ScreenAsk("d1", "DELL-PC", ScreenLevel.Operate, holder = ScreenSession("mac", "s2")), r.screen)
        assertEquals("このセッションのあいだ、画面を操作する", r.always)
    }

    @Test
    fun 画面の欄の無いセッションと問いも読む() {
        val ask = """{"id":"p1","toolName":"Bash","input":"ls","at":1}"""
        val message = read("""{"type":"machine","machine":${machine(session(""","permissionRequests":[$ask]"""))}}""")

        val s = assertIs<HubToClient.Machine>(message).machine.sessions.single()
        assertNull(s.screenGrants)
        assertNull(s.permissionRequests!!.single().screen)
    }

    @Test
    fun 許す_やめさせる_端末の設定を_protocol_の形で送る() {
        assertEquals(
            """{"type":"screen.grant","sessionId":"s1","device":"d1","level":"operate","requestId":"r1","machine":"mac"}""",
            write(ClientToHub.Command("r1", "mac", SessionCommand.ScreenGrant("s1", "d1", ScreenLevel.Operate))),
        )
        assertEquals(
            """{"type":"screen.revoke","sessionId":"s1","device":"d1","requestId":"r2","machine":"mac"}""",
            write(ClientToHub.Command("r2", "mac", SessionCommand.ScreenRevoke("s1", "d1"))),
        )
        assertEquals(
            """{"type":"senju.policy.set","requestId":"r3","device":"d1","policy":"off"}""",
            write(ClientToHub.SenjuPolicySet("r3", "d1", SenjuPolicy.Off)),
        )
    }

    @Test
    fun 画面の問いへの答えは_今までの_permission_answer_の形() {
        assertEquals(
            """{"type":"permission.answer","sessionId":"s1","permissionId":"p1","decision":"deny","message":"今は触らないで","requestId":"r1","machine":"mac"}""",
            write(ClientToHub.Command("r1", "mac", SessionCommand.PermissionAnswer("s1", "p1", PermissionDecision.Deny, message = "今は触らないで"))),
        )
    }
}
