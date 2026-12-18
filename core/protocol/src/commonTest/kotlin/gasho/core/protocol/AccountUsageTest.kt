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

/** アカウントごとの使用量（4rtofl/Gasho.Epic#500）を載せたメッセージを読み書きできるか。 */
class AccountUsageTest {
    private fun read(json: String): HubToClient = GashoJson.decodeFromString(HubToClient.serializer(), json)

    @Test
    fun アカウントの_Claude_Code_の使用量を読む() {
        val message = read(
            """{"type":"machine.usage","machine":"m1","agent":"claude","account":"k3f9",
                "usage":{"usage":{"at":1700000000000,"available":true,"fiveHour":{"percent":12.5},"models":[],"account":"k3f9"}}}""",
        )

        val usage = assertIs<HubToClient.MachineUsage>(message)
        assertEquals(UsageAgent.Claude, usage.agent)
        assertEquals("k3f9", usage.account)
        assertEquals("k3f9", usage.usage?.usage?.account)
        assertEquals(12.5, usage.usage?.usage?.fiveHour?.percent)
    }

    @Test
    fun Codex_の使用量を_codex_で読む() {
        val message = read(
            """{"type":"machine.usage","machine":"m1","agent":"codex","account":"home","usage":{"codex":{
                "primary":{"percent":40,"minutes":300,"resetsAt":1700000300000},"secondary":{"percent":5.5},"plan":"plus","at":1700000000000}}}""",
        )

        val usage = assertIs<HubToClient.MachineUsage>(message)
        assertEquals(UsageAgent.Codex, usage.agent)
        assertNull(usage.usage?.usage)
        assertEquals(
            CodexLimits(
                primary = CodexLimitWindow(percent = 40.0, minutes = 300, resetsAt = 1700000300000),
                secondary = CodexLimitWindow(percent = 5.5),
                plan = "plus",
                at = 1700000000000,
            ),
            usage.usage?.codex,
        )
    }

    @Test
    fun Antigravity_の使用量を_antigravity_で読む() {
        val message = read(
            """{"type":"machine.usage","machine":"m1","agent":"antigravity","account":"a1","usage":{"antigravity":{
                "at":1700000000000,"groups":[
                  {"name":"Gemini Models","models":["Gemini 4 Neon"],"fiveHour":{"percent":12,"resetsAt":1700000300000},"weekly":{"percent":40}},
                  {"name":"Claude and GPT models","models":[]}]}}}""",
        )

        val usage = assertIs<HubToClient.MachineUsage>(message)
        assertEquals(UsageAgent.Antigravity, usage.agent)
        assertEquals(
            AntigravityUsage(
                at = 1700000000000,
                groups = listOf(
                    AntigravityUsageGroup(
                        name = "Gemini Models",
                        models = listOf("Gemini 4 Neon"),
                        fiveHour = PlanUsageWindow(percent = 12.0, resetsAt = 1700000300000),
                        weekly = PlanUsageWindow(percent = 40.0),
                    ),
                    AntigravityUsageGroup(name = "Claude and GPT models", models = emptyList()),
                ),
            ),
            usage.usage?.antigravity,
        )
    }

    @Test
    fun Antigravity_の使用量を読める_MachineInfo_を読む() {
        val message = read(
            """{"type":"machine","machine":{"id":"m1","name":"mac","connected":true,"lastSeen":1700000000000,"sessions":[],"canReadAntigravityUsage":true}}""",
        )

        assertEquals(true, assertIs<HubToClient.Machine>(message).machine.canReadAntigravityUsage)
    }

    @Test
    fun アカウントを言わない今までの使用量も読む() {
        val message = read(
            """{"type":"machine.usage","machine":"m1","usage":{"usage":{"at":1700000000000,"available":false,"models":[]}}}""",
        )

        val usage = assertIs<HubToClient.MachineUsage>(message)
        assertNull(usage.agent)
        assertNull(usage.account)
        assertNull(usage.usage?.usage?.account)
        assertNull(usage.usage?.codex)
        assertNull(usage.usage?.antigravity)
    }

    @Test
    fun アカウントの使用量を読める_MachineInfo_を読む() {
        val message = read(
            """{"type":"machine","machine":{"id":"m1","name":"mac","connected":true,"lastSeen":1700000000000,"sessions":[],"canReadAccountUsage":true}}""",
        )

        assertEquals(true, assertIs<HubToClient.Machine>(message).machine.canReadAccountUsage)
    }

    @Test
    fun usage_get_は_agent_と_account_を付けたときだけ書く() {
        fun fields(message: ClientToHub) =
            GashoJson.parseToJsonElement(GashoJson.encodeToString(ClientToHub.serializer(), message)).jsonObject

        val plain = fields(ClientToHub.UsageGet(machine = "m1", maxAgeMs = 30000))
        val account = ClientToHub.UsageGet(machine = "m1", maxAgeMs = 30000, agent = UsageAgent.Codex, account = "k3f9")

        assertEquals(setOf("type", "machine", "maxAgeMs"), plain.keys)
        assertEquals(JsonPrimitive("codex"), fields(account)["agent"])
        assertEquals(JsonPrimitive("k3f9"), fields(account)["account"])
        assertEquals(
            account,
            GashoJson.decodeFromString(ClientToHub.serializer(), GashoJson.encodeToString(ClientToHub.serializer(), account)),
        )
    }
}
