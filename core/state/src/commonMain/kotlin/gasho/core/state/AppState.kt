// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.client.GashoServer
import gasho.core.protocol.BetaInfo
import gasho.core.protocol.DeviceInfo
import gasho.core.protocol.DirListing
import gasho.core.protocol.FileContent
import gasho.core.protocol.GashoNotification
import gasho.core.protocol.GitGraph
import gasho.core.protocol.LatestVersions
import gasho.core.protocol.MachineHookEvent
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.MachineMemory
import gasho.core.protocol.MachineUsage
import gasho.core.protocol.PluginCatalog
import gasho.core.protocol.PluginInfo
import gasho.core.protocol.PushInfo
import gasho.core.protocol.SenjuInfo
import gasho.core.protocol.ServerInfo
import gasho.core.protocol.TokenDay
import gasho.core.protocol.TranscriptEntry

/** この端末の登録を確かめた結果（Web の `AuthState`）。 */
enum class Auth { Checking, Registered, Unregistered, Unreachable }

/** working server の 1 つのセッション。 */
data class SessionKey(val machine: String, val sessionId: String)

/** セッションのリポジトリのブランチのグラフ。いくつかのリポジトリを入れたフォルダーでは、リポジトリごと（[repo] は空ならフォルダーそのもの）。 */
data class GraphKey(val machine: String, val sessionId: String, val repo: String = "")

/** セッションのフォルダーの中のフォルダーかファイル。[path] はセッションのフォルダーからの道（空ならフォルダーそのもの）。 */
data class FileKey(val machine: String, val sessionId: String, val path: String)

/** 読み込んだ会話（Web の `TranscriptState`）。 */
data class TranscriptState(
    val entries: List<TranscriptEntry> = emptyList(),
    /** `entries[0]` が、会話の全体で何番目か。 */
    val start: Int = 0,
    val total: Int = 0,
    val loading: Boolean = false,
    val error: String? = null,
)

data class GraphState(
    val loading: Boolean = false,
    val graph: GitGraph? = null,
    val error: String? = null,
    /** 読んだ時刻。 */
    val at: Long? = null,
)

data class DirState(
    val loading: Boolean = false,
    val dir: DirListing? = null,
    val error: String? = null,
    val at: Long? = null,
)

data class FileState(
    val loading: Boolean = false,
    val file: FileContent? = null,
    val error: String? = null,
    val at: Long? = null,
)

/**
 * アプリの状態（Web の `lib/store.ts` の `State`）。Gasho サーバーの `/ws/client` で届くものと同じにそろえる。
 * Web と違うのは、つなぐ Gasho サーバー（[hub]）と、始めたばかりのセッション（[starting]）を持つこと。
 */
data class AppState(
    val auth: Auth = Auth.Checking,
    val me: DeviceInfo? = null,
    /** 登録した Gasho サーバー。Web は自分を配った Gasho サーバーにつなぐので持たない。 */
    val hub: GashoServer? = null,
    val connected: Boolean = false,
    val machines: List<MachineInfo> = emptyList(),
    /** working server ごとの、最後に届いたメモリ。 */
    val memory: Map<String, MachineMemory> = emptyMap(),
    /** working server ごとの、プランの使用量の上限（get_usage）。 */
    val usage: Map<String, MachineUsage> = emptyMap(),
    /** working server ごとの、去年からの日ごとのトークン。ホームの画面が頼むまでは null。 */
    val tokenDays: Map<String, List<TokenDay>>? = null,
    /** 日ごとのトークンを知らせた working server があるか（古い gasho-daemon は知らせない）。 */
    val tokenDaysReported: Boolean = false,
    val notifications: List<GashoNotification> = emptyList(),
    val events: List<MachineHookEvent> = emptyList(),
    /**
     * Gasho サーバーが頼まれてしたことの記録（`Gasho:` で始まる event）。古い順。
     * 指示の時刻（[sent]）を送る Gasho サーバーからは最新の 20 件だけが届く。
     */
    val operations: List<MachineHookEvent> = emptyList(),
    /**
     * Gasho から送った指示（`Gasho:session.input`）の時刻。古い順。Gasho サーバーが snapshot で送った直近 48 時間の分（`sentAt`）に、
     * そのあと届いた分を足す。送らない古い Gasho サーバーなら null で、指示は [operations] から数える。
     */
    val sent: List<Long>? = null,
    val transcripts: Map<SessionKey, TranscriptState> = emptyMap(),
    val graphs: Map<GraphKey, GraphState> = emptyMap(),
    val dirs: Map<FileKey, DirState> = emptyMap(),
    val files: Map<FileKey, FileState> = emptyMap(),
    /** Gasho サーバーに入れたプラグイン。 */
    val plugins: List<PluginInfo> = emptyList(),
    /** GashoPlugins のカタログ（Gasho サーバーが最後に読んだもの）。 */
    val catalog: PluginCatalog? = null,
    /** 公開された最新の版（Gasho サーバーが調べたもの）。 */
    val latest: LatestVersions? = null,
    /** 最初の `snapshot` が届いたか。届くまでは、上の一覧が空なのは、まだ分からないため。 */
    val synced: Boolean = false,
    /** Gasho サーバー自身（版・更新）。 */
    val server: ServerInfo? = null,
    /** Beta 機能（Gasho サーバーが知らせたもの）。知らせない古い Gasho サーバーなら null。 */
    val beta: BetaInfo? = null,
    val push: PushInfo? = null,
    /**
     * Senju（Beta 機能 senju）。Gasho サーバーが `snapshot` の `senju` と `senju` で知らせたもの。Off のあいだと、知らせない
     * 古い Gasho サーバーからは空。
     */
    val senju: List<SenjuInfo> = emptyList(),
    /** この端末から始めて、working server がまだ一覧に載せていないセッションと、始めた時刻（Web の `sessions.ts` の `starting`）。 */
    val starting: Map<SessionKey, Long> = emptyMap(),
)
