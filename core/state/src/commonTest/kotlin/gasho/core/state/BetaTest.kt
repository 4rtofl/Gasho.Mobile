package gasho.core.state

import gasho.core.client.BETA_FEATURES
import gasho.core.client.REPLY_VISUALS
import gasho.core.protocol.BetaFeature
import gasho.core.protocol.BetaInfo
import gasho.core.protocol.BetaMissing
import gasho.core.protocol.BetaMissingReason
import gasho.core.protocol.BetaPart
import gasho.core.protocol.BetaStatus
import gasho.core.protocol.ClientToHub
import gasho.core.protocol.GashoJson
import gasho.core.protocol.HubToClient
import gasho.core.protocol.ReleaseChannel
import gasho.core.testing.FakeHub.Companion.machine
import gasho.core.testing.FakeHub.Companion.snapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Beta 機能の状態の読み取り（Gasho.Web の `betaEnabled`・Gasho.GPUI の `beta_enabled`）。 */
class BetaTest {
    private val now = 1_765_000_000_000

    private fun feature(
        id: String = REPLY_VISUALS,
        on: Boolean = true,
        enabled: Boolean = false,
        missing: List<BetaMissing> = emptyList(),
    ) = BetaFeature(
        id = id,
        name = "返答の図",
        description = "",
        epic = "4rtofl/Gasho.Epic#647",
        status = BetaStatus.Trial,
        default = false,
        requires = mapOf("web" to "1.60.0"),
        on = on,
        chosen = true,
        enabled = enabled,
        missing = missing,
    )

    private val webMissing = BetaMissing(BetaPart.Web, need = "1.60.0", reason = BetaMissingReason.Version)
    private val daemonMissing = BetaMissing(BetaPart.Daemon, need = "1.2.0", reason = BetaMissingReason.Undeclared, have = "1.1.0", machine = "mac")

    private fun info(vararg features: BetaFeature, channel: ReleaseChannel = ReleaseChannel.Beta) =
        BetaInfo(channel = channel, features = features.toList(), concluded = emptyList())

    @Test
    fun 申告するのは_reply_visuals_だけ_features_の形で送る() {
        assertEquals(listOf("reply-visuals"), BETA_FEATURES)
        val json = GashoJson.encodeToString(ClientToHub.serializer(), ClientToHub.Features(features = emptyList(), beta = BETA_FEATURES))
        assertEquals("""{"type":"features","features":[],"beta":["reply-visuals"]}""", json)
    }

    @Test
    fun snapshot_と_beta_の知らせで_Beta_機能を覚える() {
        var s = reduce(AppState(), snapshot(machine("mac")), now)
        assertNull(s.beta)
        assertFalse(s.betaEnabled(REPLY_VISUALS))

        s = reduce(s, snapshot(machine("mac")).copy(beta = info(feature(missing = listOf(webMissing)))), now)
        assertTrue(s.betaEnabled(REPLY_VISUALS))

        s = reduce(s, HubToClient.Beta(info(feature(on = false, missing = listOf(webMissing)))), now)
        assertFalse(s.betaEnabled(REPLY_VISUALS))
    }

    @Test
    fun beta_の知らせを_JSON_から読む() {
        val text = """{"type":"beta","beta":{"channel":"beta","features":[{"id":"reply-visuals","name":"n","description":"d",""" +
            """"epic":"4rtofl/Gasho.Epic#647","status":"trial","default":false,"requires":{"web":"1.60.0","daemon":"1.2.0"},""" +
            """"on":true,"chosen":false,"enabled":false,"missing":[{"part":"web","need":"1.60.0","reason":"version"}]}],"concluded":[]}}"""
        val message = GashoJson.decodeFromString(HubToClient.serializer(), text)
        val s = reduce(AppState(), message, now)
        assertTrue(s.betaEnabled(REPLY_VISUALS))
    }

    @Test
    fun 有効なのは_Beta_のチャネルで_On_で_gasho_web_のほかがそろうときだけ() {
        // gasho-hub が有効と言うもの。
        assertTrue(info(feature(enabled = true)).betaEnabled(REPLY_VISUALS))
        // アプリは gasho-web が配ったものではないので、足りないのが web だけなら有効。
        assertTrue(info(feature(missing = listOf(webMissing))).betaEnabled(REPLY_VISUALS))
        // gasho-daemon が足りない。
        assertFalse(info(feature(missing = listOf(webMissing, daemonMissing))).betaEnabled(REPLY_VISUALS))
        // Off。
        assertFalse(info(feature(on = false)).betaEnabled(REPLY_VISUALS))
        // Stable のチャネル。
        assertFalse(info(feature(enabled = true), channel = ReleaseChannel.Stable).betaEnabled(REPLY_VISUALS))
        // 知らせに無い機能と、知らせが無いとき（古い Gasho サーバー）。
        assertFalse(info(feature(id = "session-paging", enabled = true)).betaEnabled(REPLY_VISUALS))
        assertFalse((null as BetaInfo?).betaEnabled(REPLY_VISUALS))
    }
}
