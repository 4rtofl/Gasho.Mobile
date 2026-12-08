package gasho.core.protocol

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** working server のアカウント（4rtofl/Gasho.Epic#161、4rtofl/Gasho.Mobile#22）を載せたメッセージを読めるか。 */
class AccountsTest {
    private fun read(json: String): HubToClient = GashoJson.decodeFromString(HubToClient.serializer(), json)

    private val accounts = """{
        "claude":{"accounts":[
            {"id":"home","status":"available","email":"a@example.com","plan":"max","default":false},
            {"id":"k3f9","status":"loginRequired","default":true}
        ],"login":{"loginId":"l1","url":"https://claude.ai/oauth/authorize?x=1","needsCode":true,"startedAt":1700000000000.4}},
        "codex":{"accounts":[{"id":"home","status":"unknown","plan":"plus","default":true}],
        "login":{"loginId":"l2","url":"https://auth.openai.com/codex/device","userCode":"ABCD-EFGH","needsCode":false,"startedAt":1700000000001,"error":"expired"}}
    }"""

    private fun machine(extra: String) =
        """{"id":"m1","name":"mac","connected":true,"lastSeen":1700000000000,"sessions":[],
            "claudeSubscriptionType":"max","agents":{"claude":{"status":"available"}}$extra}"""

    @Test
    fun アカウントを載せた_MachineInfo_を読む() {
        val message = read("""{"type":"machine","machine":${machine(""","accounts":$accounts,"canManageAccounts":true""")}}""")

        val m = assertIs<HubToClient.Machine>(message).machine
        assertEquals(true, m.canManageAccounts)
        assertEquals("max", m.claudeSubscriptionType)
        assertEquals(AgentStatus.Available, m.agent(AgentKind.Claude)?.status)

        val claude = m.accounts(AgentKind.Claude)!!
        assertEquals(
            listOf(
                AgentAccount(id = "home", status = AgentStatus.Available, email = "a@example.com", plan = "max", default = false),
                AgentAccount(id = "k3f9", status = AgentStatus.LoginRequired, default = true),
            ),
            claude.accounts,
        )
        assertEquals(
            AccountLogin(loginId = "l1", url = "https://claude.ai/oauth/authorize?x=1", needsCode = true, startedAt = 1700000000000),
            claude.login,
        )

        val codex = m.accounts(AgentKind.Codex)!!
        assertEquals(AgentStatus.Unknown, codex.accounts.single().status)
        assertEquals("ABCD-EFGH", codex.login?.userCode)
        assertEquals(false, codex.login?.needsCode)
        assertEquals("expired", codex.login?.error)
    }

    @Test
    fun アカウントを送らない_gasho_daemon_の_MachineInfo_も今までどおり読む() {
        val m = assertIs<HubToClient.Machine>(read("""{"type":"machine","machine":${machine("")}}""")).machine

        assertNull(m.accounts)
        assertNull(m.canManageAccounts)
        assertNull(m.accounts(AgentKind.Claude))
    }

    @Test
    fun 知らないエージェントと状態と項目のアカウントを落とさずに読む() {
        val future = """{
            "antigravity":{"accounts":[{"id":"home","status":"available","default":true}]},
            "claude":{"accounts":[{"id":"home","status":"expired","default":true,"org":"acme"}],"pending":2}
        }"""

        val snapshot = assertIs<HubToClient.Snapshot>(
            read("""{"type":"snapshot","machines":[${machine(""","accounts":$future""")}],"notifications":[],"events":[]}"""),
        )

        val m = snapshot.machines.single()
        assertEquals(listOf("mac"), snapshot.machines.map { it.name })
        assertEquals("home", m.accounts?.get("antigravity")?.accounts?.single()?.id)
        val home = m.accounts(AgentKind.Claude)!!.accounts.single()
        assertEquals(AgentStatus("expired"), home.status)
        assertNull(m.accounts(AgentKind.Claude)!!.login)
    }

    @Test
    fun ログインを始めた答えの_login_を読む() {
        val message = read(
            """{"type":"command.result","requestId":"r1","machine":"m1","result":{"ok":true,
                "login":{"loginId":"l1","url":"https://claude.ai/oauth/authorize","needsCode":true,"startedAt":1700000000000}}}""",
        )

        val result = assertIs<HubToClient.CommandResult>(message).result
        assertEquals("l1", result.login?.loginId)
        assertEquals(true, result.login?.needsCode)
    }

    @Test
    fun 既定を切り替えた答えの止まったターンの数を読む() {
        val message = read("""{"type":"command.result","requestId":"r2","machine":"m1","result":{"ok":true,"stoppedTurns":2.0}}""")

        assertEquals(2, assertIs<HubToClient.CommandResult>(message).result.stoppedTurns)
    }

    @Test
    fun アカウントの操作を_type_で書き_同じ形に読み戻す() {
        val commands = mapOf(
            "account.login.start" to SessionCommand.AccountLoginStart(AgentKind.Codex),
            "account.login.code" to SessionCommand.AccountLoginCode(loginId = "l1", code = "abc#def"),
            "account.login.cancel" to SessionCommand.AccountLoginCancel(loginId = "l1"),
            "account.logout" to SessionCommand.AccountLogout(AgentKind.Claude, account = "k3f9"),
            "account.default.set" to SessionCommand.AccountDefaultSet(AgentKind.Claude, account = "home"),
        )

        for ((type, command) in commands) {
            val message = ClientToHub.Command(requestId = "r1", machine = "m1", command = command)
            val json = GashoJson.encodeToString(ClientToHub.serializer(), message)

            assertEquals(JsonPrimitive(type), GashoJson.parseToJsonElement(json).jsonObject["type"])
            assertEquals(message, GashoJson.decodeFromString(ClientToHub.serializer(), json))
        }
    }
}
