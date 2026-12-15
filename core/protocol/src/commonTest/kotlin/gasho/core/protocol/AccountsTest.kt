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

/**
 * working server のアカウント（4rtofl/Gasho.Epic#161、4rtofl/Gasho.Mobile#22、4rtofl/Gasho.Epic#498、4rtofl/Gasho.Epic#777）を
 * 載せたメッセージを読めるか。
 */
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
        assertNull(m.canPickAccount)
        assertNull(m.canPickCodexAccount)
        assertNull(m.canManageAntigravityAccounts)
        assertNull(m.canPickAntigravityAccount)
        assertNull(m.canAddApiAccount)
        assertNull(m.accounts(AgentKind.Antigravity))
    }

    @Test
    fun Antigravity_のアカウントと_API_接続を載せた_MachineInfo_を読む() {
        val accounts = """{
            "claude":{"accounts":[
                {"id":"home","status":"available","plan":"max","default":true},
                {"id":"a7c2","status":"available","default":false,"api":{"name":"社内の LLM","model":"qwen3-coder"}}
            ]},
            "antigravity":{"accounts":[{"id":"home","status":"available","email":"you@gmail.com","default":true}],
            "login":{"loginId":"l3","url":"https://accounts.google.com/o/oauth2/auth?x=1","needsCode":true,"startedAt":1700000000002}}
        }"""
        val message = read(
            """{"type":"machine","machine":${machine(
                ""","accounts":$accounts,"canManageAccounts":true,"canManageAntigravityAccounts":true,
                    "canPickAntigravityAccount":false,"canAddApiAccount":true""",
            )}}""",
        )

        val m = assertIs<HubToClient.Machine>(message).machine
        assertEquals(true, m.canManageAntigravityAccounts)
        assertEquals(false, m.canPickAntigravityAccount)
        assertEquals(true, m.canAddApiAccount)

        val antigravity = m.accounts(AgentKind.Antigravity)!!
        assertEquals(
            listOf(AgentAccount(id = "home", status = AgentStatus.Available, email = "you@gmail.com", default = true)),
            antigravity.accounts,
        )
        assertEquals(true, antigravity.login?.needsCode)
        assertNull(antigravity.login?.userCode)

        val claude = m.accounts(AgentKind.Claude)!!.accounts
        assertNull(claude.first().api)
        assertEquals(AgentAccount.Api(name = "社内の LLM", model = "qwen3-coder"), claude.last().api)
    }

    @Test
    fun アカウントを選べる_MachineInfo_とセッションのアカウントを読む() {
        val session = """{"sessionId":"s1","cwd":"/repo","status":"idle","rcMode":"server","prLinks":[],"account":"k3f9"}"""
        val message = read(
            """{"type":"machine","machine":{"id":"m1","name":"mac","connected":true,"lastSeen":1700000000000,"sessions":[$session],
                "canPickAccount":true,"canPickCodexAccount":false}}""",
        )

        val m = assertIs<HubToClient.Machine>(message).machine
        assertEquals(true, m.canPickAccount)
        assertEquals(false, m.canPickCodexAccount)
        assertEquals("k3f9", m.sessions.single().account)
    }

    @Test
    fun 知らないエージェントは読み飛ばし_知らない状態と項目のアカウントを落とさずに読む() {
        val future = """{
            "cursor":{"accounts":[{"id":"home","status":"available","default":true}]},
            "claude":{"accounts":[{"id":"home","status":"expired","default":true,"org":"acme"}],"pending":2}
        }"""

        val snapshot = assertIs<HubToClient.Snapshot>(
            read("""{"type":"snapshot","machines":[${machine(""","accounts":$future""")}],"notifications":[],"events":[]}"""),
        )

        val m = snapshot.machines.single()
        assertEquals(listOf("mac"), snapshot.machines.map { it.name })
        assertNull(m.accounts?.get(AgentKind("cursor")))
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
    fun セッションが使っていてログアウトしなかった答えの_inUse_を読む() {
        val message = read("""{"type":"command.result","requestId":"r3","machine":"m1","result":{"ok":false,"inUse":["s1","s2"]}}""")

        assertEquals(listOf("s1", "s2"), assertIs<HubToClient.CommandResult>(message).result.inUse)
    }

    @Test
    fun API_接続を足した答えの_account_を読む() {
        val message = read("""{"type":"command.result","requestId":"r4","machine":"m1","result":{"ok":true,"account":"a7c2"}}""")

        assertEquals("a7c2", assertIs<HubToClient.CommandResult>(message).result.account)
    }

    @Test
    fun API_接続を足す操作は_contextTokens_を省けて_キーを_toString_に出さない() {
        val withTokens = SessionCommand.AccountApiAdd(
            name = "社内の LLM", url = "https://llm.example.com/v1", model = "qwen3-coder", contextTokens = 131072, key = "sk-secret",
        )
        val withoutTokens = withTokens.copy(contextTokens = null)

        val json = GashoJson.encodeToString(
            ClientToHub.serializer(), ClientToHub.Command(requestId = "r1", machine = "m1", command = withoutTokens),
        )
        assertEquals(false, "contextTokens" in GashoJson.parseToJsonElement(json).jsonObject.keys, json)
        assertEquals(false, "sk-secret" in withTokens.toString(), withTokens.toString())
    }

    @Test
    fun アカウントの操作を_type_で書き_同じ形に読み戻す() {
        val commands = mapOf(
            "account.login.start" to SessionCommand.AccountLoginStart(AgentKind.Codex),
            "account.login.code" to SessionCommand.AccountLoginCode(loginId = "l1", code = "abc#def"),
            "account.login.cancel" to SessionCommand.AccountLoginCancel(loginId = "l1"),
            "account.logout" to SessionCommand.AccountLogout(AgentKind.Claude, account = "k3f9", force = true),
            "account.default.set" to SessionCommand.AccountDefaultSet(AgentKind.Claude, account = "home"),
            "account.api.add" to SessionCommand.AccountApiAdd(
                name = "社内の LLM", url = "http://100.64.0.5:8000/v1", model = "qwen3-coder", contextTokens = 131072, key = "sk-1",
            ),
            "session.launch" to SessionCommand.SessionLaunch(cwd = "/repo", agent = AgentKind.Claude, account = "k3f9"),
            "session.fork" to SessionCommand.SessionFork(sessionId = "s1", account = "k3f9"),
            "session.resume" to SessionCommand.SessionResume(sessionId = "s1", account = "home"),
        )

        for ((type, command) in commands) {
            val message = ClientToHub.Command(requestId = "r1", machine = "m1", command = command)
            val json = GashoJson.encodeToString(ClientToHub.serializer(), message)

            assertEquals(JsonPrimitive(type), GashoJson.parseToJsonElement(json).jsonObject["type"])
            assertEquals(message, GashoJson.decodeFromString(ClientToHub.serializer(), json))
        }
    }

    @Test
    fun アカウントを選ばない操作は_account_も_force_も書かない() {
        val commands = listOf(
            SessionCommand.SessionLaunch(cwd = "/repo"),
            SessionCommand.SessionFork(sessionId = "s1"),
            SessionCommand.SessionResume(sessionId = "s1"),
            SessionCommand.AccountLogout(AgentKind.Claude, account = "k3f9"),
        )

        for (command in commands) {
            val json = GashoJson.encodeToString(ClientToHub.serializer(), ClientToHub.Command(requestId = "r1", machine = "m1", command = command))
            val fields = GashoJson.parseToJsonElement(json).jsonObject.keys

            assertEquals(false, "force" in fields, json)
            assertEquals(command is SessionCommand.AccountLogout, "account" in fields, json)
        }
    }
}
