// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * ブラウザー（とアプリ）が Gasho サーバーに `/ws/client` で送るメッセージ（`ClientToHub`）。
 * class の名前は `type` の値から作る。working server への操作は [Command]、プラグインの操作は [Plugin] で包む。
 */
@Serializable(with = ClientToHub.Serializer::class)
sealed interface ClientToHub {
    @Serializable
    data class TranscriptGet(val machine: String, val sessionId: String, val before: RoundedInt? = null, val limit: RoundedInt) : ClientToHub

    /**
     * アプリが今表示している会話（100 件まで）。前に送った一覧と入れ替える。Gasho サーバーは、この会話の `transcript.append` だけを
     * 送る（gasho-hub 1.12.0 から。4rtofl/Gasho.Hub の docs/transcripts.md）。送らないあいだは、全部の会話の追記が届く。
     */
    @Serializable
    data class TranscriptWatch(val sessions: List<WatchedSession>) : ClientToHub

    @Serializable
    data class GitGraphGet(val machine: String, val sessionId: String, val repo: String? = null) : ClientToHub

    @Serializable
    data class DirGet(val machine: String, val sessionId: String, val path: String) : ClientToHub

    @Serializable
    data class FileGet(val machine: String, val sessionId: String, val path: String) : ClientToHub

    @Serializable
    data class NotificationRead(val ids: List<String>) : ClientToHub

    @Serializable
    data object LatestCheck : ClientToHub

    @Serializable
    data object TokenDaysGet : ClientToHub

    @Serializable
    data class UsageGet(
        val machine: String,
        val maxAgeMs: RoundedLong,
        val agent: UsageAgent? = null,
        val account: String? = null,
    ) : ClientToHub

    @Serializable
    data class HubUpdate(val requestId: String, val version: String) : ClientToHub

    @Serializable
    data class DefaultAgentSet(val requestId: String, val agent: AgentKind) : ClientToHub

    @Serializable
    data class DefaultEffortSet(val requestId: String, val effort: EffortLevel? = null) : ClientToHub

    @Serializable
    data class DefaultModelSet(val requestId: String, val model: SessionModel? = null) : ClientToHub

    @Serializable
    data class WorktreeName(val requestId: String, val machine: String, val path: String, val name: String? = null) : ClientToHub

    /** working server への操作（`{ requestId; machine } & SessionCommand`）。答えは `command.result`。 */
    data class Command(val requestId: String, val machine: String, val command: SessionCommand) : ClientToHub

    @Serializable
    data class PluginRequest(
        val requestId: String,
        val plugin: String,
        val machine: String,
        val sessionId: String? = null,
        val method: String,
        val params: JsonElement? = null,
        val summary: String? = null,
    ) : ClientToHub

    /** プラグインの操作（`{ requestId } & PluginCommand`）。答えは `plugin.result`。 */
    data class Plugin(val requestId: String, val command: PluginCommand) : ClientToHub

    @Serializable
    data class PluginCatalogGet(val refresh: Boolean? = null) : ClientToHub

    @Serializable
    data object Ping : ClientToHub

    @Serializable
    data class Presence(val visible: Boolean) : ClientToHub

    /**
     * どの画面もが受けるもののほかに受けるもの（[features]。`machine.sessions` を言うと、machine 全体の代わりに、変わった
     * セッションだけが届く）と、知っている Beta 機能の id（[beta]）。つないだときに言う。[beta] を言うと、Gasho サーバーが
     * `beta` を送る。古い Gasho サーバーは読まない（machine 全体を送り続ける）。
     */
    @Serializable
    data class Features(val features: List<ClientFeature>, val web: String? = null, val beta: List<String>? = null) : ClientToHub

    /** working server を `machine` で送り直してもらう（`machine.sessions` を 1 つ取りこぼした画面が）。 */
    @Serializable
    data class MachineGet(val machine: String) : ClientToHub

    @Serializable
    data class PushSubscribe(val subscription: PushSubscriptionInfo, val kinds: List<NotificationKind>) : ClientToHub

    @Serializable
    data class PushUnsubscribe(val endpoint: String) : ClientToHub

    /**
     * Senju の端末の設定を変える（`SenjuInfo.policy`。Beta 機能 senju）。答えは `server.result`。ほかのブラウザーと
     * gasho-daemon には `senju` が届き直す。古い Gasho サーバーは答えない。
     */
    @Serializable
    data class SenjuPolicySet(val requestId: String, val device: String, val policy: SenjuPolicy) : ClientToHub

    /** 知らない `type` のメッセージ（偽の hub が読むときだけ）。 */
    data class Unknown(val type: String?, val json: JsonObject) : ClientToHub

    object Serializer : TaggedUnionSerializer<ClientToHub>(
        serialName = "gasho.ClientToHub",
        cases = listOf(
            tagged("transcript.get", TranscriptGet.serializer()),
            tagged("transcript.watch", TranscriptWatch.serializer()),
            tagged("git.graph.get", GitGraphGet.serializer()),
            tagged("dir.get", DirGet.serializer()),
            tagged("file.get", FileGet.serializer()),
            tagged("notification.read", NotificationRead.serializer()),
            tagged("latest.check", LatestCheck.serializer()),
            tagged("token.days.get", TokenDaysGet.serializer()),
            tagged("usage.get", UsageGet.serializer()),
            tagged("hub.update", HubUpdate.serializer()),
            tagged("defaultAgent.set", DefaultAgentSet.serializer()),
            tagged("defaultEffort.set", DefaultEffortSet.serializer()),
            tagged("defaultModel.set", DefaultModelSet.serializer()),
            tagged("worktree.name", WorktreeName.serializer()),
            CommandCase,
            tagged("plugin.request", PluginRequest.serializer()),
            PluginCase,
            tagged("plugin.catalog.get", PluginCatalogGet.serializer()),
            tagged("ping", Ping.serializer()),
            tagged("presence", Presence.serializer()),
            tagged("features", Features.serializer()),
            tagged("machine.get", MachineGet.serializer()),
            tagged("push.subscribe", PushSubscribe.serializer()),
            tagged("push.unsubscribe", PushUnsubscribe.serializer()),
            tagged("senju.policy.set", SenjuPolicySet.serializer()),
        ),
        unknown = ::Unknown,
        unknownJson = { (it as? Unknown)?.json },
    )
}

/** [ClientToHub.TranscriptWatch] の会話。 */
@Serializable
data class WatchedSession(val machine: String, val sessionId: String)

/** [ClientToHub.Command]: [SessionCommand] の JSON に `requestId` と `machine` を足して読み書きする。 */
private object CommandCase : TaggedCase<ClientToHub> {
    override val types: Set<String> = SessionCommand.Serializer.types

    override fun owns(value: Any): Boolean = value is ClientToHub.Command

    override fun decode(json: Json, key: String, type: String, value: JsonObject): ClientToHub = ClientToHub.Command(
        requestId = value.string("requestId"),
        machine = value.string("machine"),
        command = SessionCommand.Serializer.fromJson(json, JsonObject(value - "requestId" - "machine")),
    )

    override fun encode(json: Json, key: String, value: ClientToHub): JsonObject {
        val command = value as ClientToHub.Command
        val fields = SessionCommand.Serializer.toJson(json, command.command)
        return JsonObject(fields + mapOf("requestId" to JsonPrimitive(command.requestId), "machine" to JsonPrimitive(command.machine)))
    }
}

/** [ClientToHub.Plugin]: [PluginCommand] の JSON に `requestId` を足して読み書きする。 */
private object PluginCase : TaggedCase<ClientToHub> {
    override val types: Set<String> = PluginCommand.Serializer.types

    override fun owns(value: Any): Boolean = value is ClientToHub.Plugin

    override fun decode(json: Json, key: String, type: String, value: JsonObject): ClientToHub = ClientToHub.Plugin(
        requestId = value.string("requestId"),
        command = PluginCommand.Serializer.fromJson(json, JsonObject(value - "requestId")),
    )

    override fun encode(json: Json, key: String, value: ClientToHub): JsonObject {
        val plugin = value as ClientToHub.Plugin
        return JsonObject(PluginCommand.Serializer.toJson(json, plugin.command) + mapOf("requestId" to JsonPrimitive(plugin.requestId)))
    }
}

private fun JsonObject.string(name: String): String =
    (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: throw SerializationException("$name が文字列ではありません")
