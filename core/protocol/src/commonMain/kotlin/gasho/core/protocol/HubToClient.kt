// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Gasho サーバーがブラウザー（とアプリ）に `/ws/client` で送るメッセージ（`HubToClient`）。
 * class の名前は `type` の値から作る。知らない `type` は [Unknown] で受け、落とさない（受ける側の決まり 1）。
 *
 * 中の class の名前がデータの型と同じもの（`MachineUsage` など）は、データの型を `gasho.core.protocol.` から書く。
 */
@Serializable(with = HubToClient.Serializer::class)
sealed interface HubToClient {
    @Serializable
    data class Snapshot(
        val machines: List<MachineInfo>,
        val notifications: List<GashoNotification>,
        val events: List<MachineHookEvent>,
        val operations: List<MachineHookEvent>? = null,
        val sentAt: List<RoundedLong>? = null,
        val plugins: List<PluginInfo>? = null,
        val catalog: gasho.core.protocol.PluginCatalog? = null,
        val pluginEvents: List<gasho.core.protocol.PluginEvent>? = null,
        val latest: LatestVersions? = null,
        val server: ServerInfo? = null,
        val push: PushInfo? = null,
        val heartbeat: Boolean? = null,
        val memory: Map<String, gasho.core.protocol.MachineMemory>? = null,
        val usage: Map<String, gasho.core.protocol.MachineUsage>? = null,
        /** Senju（Beta 機能 senju。Off のあいだと、古い Gasho サーバーからは無い）。 */
        val senju: List<SenjuInfo>? = null,
        /** Beta 機能（古い Gasho サーバーは送らない）。`features` で申告するまでは、画面の要る機能は足りないものとして届く。 */
        val beta: BetaInfo? = null,
    ) : HubToClient

    @Serializable
    data class Machine(val machine: MachineInfo) : HubToClient

    /**
     * working server のセッションの変わったところ。`features` で `machine.sessions` を言った画面に、[Machine] の代わりに届く。
     * [ids] は一覧の順の全部のセッションの id（無いものは消えた）、[sessions] は足されたか変わったもの。[seq] は、当てたあとの
     * `MachineInfo.sessionsSeq`。1 つ飛んだら、画面は machine を頼み直す（`machine.get`）。
     */
    @Serializable
    data class MachineSessions(val machine: String, val seq: RoundedLong, val ids: List<String>, val sessions: List<SessionInfo>) : HubToClient

    @Serializable
    data class MachineUsage(
        val machine: String,
        val usage: gasho.core.protocol.MachineUsage? = null,
        val agent: UsageAgent? = null,
        val account: String? = null,
    ) : HubToClient

    @Serializable
    data class MachineMemory(val machine: String, val memory: gasho.core.protocol.MachineMemory? = null) : HubToClient

    /** `token.days.get` の答え。machine の id ごとの、去年からの日ごとのトークン。 */
    @Serializable
    data class TokenDays(val days: Map<String, List<TokenDay>>, val reported: Boolean) : HubToClient

    @Serializable
    data class TokenDaysUpdate(val machine: String, val days: List<TokenDay>) : HubToClient

    /** Beta 機能。`features` で申告したあと、知らせることが変わるたびに届く。 */
    @Serializable
    data class Beta(val beta: BetaInfo) : HubToClient

    @Serializable
    data class Server(val server: ServerInfo) : HubToClient

    @Serializable
    data class ServerResult(val requestId: String, val result: gasho.core.protocol.CommandResult) : HubToClient

    @Serializable
    data class Latest(val latest: LatestVersions) : HubToClient

    @Serializable
    data class MachineRemoved(val id: String) : HubToClient

    /** 会話の 1 ページ（`{ machine; sessionId } & TranscriptPage`）。 */
    @Serializable
    data class TranscriptPage(
        val machine: String,
        val sessionId: String,
        val entries: List<TranscriptEntry>,
        val start: RoundedInt,
        val total: RoundedInt,
        val error: String? = null,
    ) : HubToClient {
        val page: gasho.core.protocol.TranscriptPage get() = gasho.core.protocol.TranscriptPage(entries, start, total, error)
    }

    @Serializable
    data class TranscriptAppend(val machine: String, val sessionId: String, val entries: List<TranscriptEntry>) : HubToClient

    @Serializable
    data class Notification(val notification: GashoNotification) : HubToClient

    @Serializable
    data class NotificationRead(val ids: List<String>) : HubToClient

    @Serializable
    data class Event(val event: MachineHookEvent) : HubToClient

    @Serializable
    data class CommandResult(val requestId: String, val machine: String, val result: gasho.core.protocol.CommandResult) : HubToClient

    @Serializable
    data class GitGraph(
        val machine: String,
        val sessionId: String,
        val repo: String? = null,
        val graph: gasho.core.protocol.GitGraph? = null,
        val error: String? = null,
    ) : HubToClient

    @Serializable
    data class Dir(
        val machine: String,
        val sessionId: String,
        val path: String,
        val dir: DirListing? = null,
        val error: String? = null,
    ) : HubToClient

    @Serializable
    data class File(
        val machine: String,
        val sessionId: String,
        val path: String,
        val file: FileContent? = null,
        val error: String? = null,
    ) : HubToClient

    @Serializable
    data class Plugins(val plugins: List<PluginInfo>) : HubToClient

    @Serializable
    data class PluginResponse(val requestId: String, val result: JsonElement? = null, val error: String? = null) : HubToClient

    @Serializable
    data class PluginResult(val requestId: String, val result: gasho.core.protocol.CommandResult) : HubToClient

    @Serializable
    data class PluginCatalog(val catalog: gasho.core.protocol.PluginCatalog) : HubToClient

    @Serializable
    data class PluginEvent(val event: gasho.core.protocol.PluginEvent) : HubToClient

    @Serializable
    data class Push(val push: PushInfo) : HubToClient

    @Serializable
    data object Pong : HubToClient

    /** Senju。どれかが変わるたびに、全部が届く（Beta 機能 senju）。 */
    @Serializable
    data class Senju(val devices: List<SenjuInfo>) : HubToClient

    /** 知らない `type` のメッセージ。JSON をそのまま持つ。 */
    data class Unknown(val type: String?, val json: JsonObject) : HubToClient

    object Serializer : TaggedUnionSerializer<HubToClient>(
        serialName = "gasho.HubToClient",
        cases = listOf(
            tagged("snapshot", Snapshot.serializer()),
            tagged("machine", Machine.serializer()),
            tagged("machine.sessions", MachineSessions.serializer()),
            tagged("machine.usage", MachineUsage.serializer()),
            tagged("machine.memory", MachineMemory.serializer()),
            tagged("token.days", TokenDays.serializer()),
            tagged("token.days.update", TokenDaysUpdate.serializer()),
            tagged("beta", Beta.serializer()),
            tagged("server", Server.serializer()),
            tagged("server.result", ServerResult.serializer()),
            tagged("latest", Latest.serializer()),
            tagged("machine.removed", MachineRemoved.serializer()),
            tagged("transcript.page", TranscriptPage.serializer()),
            tagged("transcript.append", TranscriptAppend.serializer()),
            tagged("notification", Notification.serializer()),
            tagged("notification.read", NotificationRead.serializer()),
            tagged("event", Event.serializer()),
            tagged("command.result", CommandResult.serializer()),
            tagged("git.graph", GitGraph.serializer()),
            tagged("dir", Dir.serializer()),
            tagged("file", File.serializer()),
            tagged("plugins", Plugins.serializer()),
            tagged("plugin.response", PluginResponse.serializer()),
            tagged("plugin.result", PluginResult.serializer()),
            tagged("plugin.catalog", PluginCatalog.serializer()),
            tagged("plugin.event", PluginEvent.serializer()),
            tagged("push", Push.serializer()),
            tagged("pong", Pong.serializer()),
            tagged("senju", Senju.serializer()),
        ),
        unknown = ::Unknown,
        unknownJson = { (it as? Unknown)?.json },
    )
}
