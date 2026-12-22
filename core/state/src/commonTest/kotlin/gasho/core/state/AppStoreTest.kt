// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.client.BETA_FEATURES
import gasho.core.client.GashoServer
import gasho.core.client.MemoryRegistrationStore
import gasho.core.client.Registration
import gasho.core.client.SentResult
import gasho.core.protocol.AgentKind
import gasho.core.protocol.ClientFeature
import gasho.core.protocol.ClientToHub
import gasho.core.protocol.CommandResult
import gasho.core.protocol.FileStamp
import gasho.core.protocol.GashoJson
import gasho.core.protocol.HubToClient
import gasho.core.protocol.SenjuPolicy
import gasho.core.protocol.SessionCommand
import gasho.core.protocol.SessionStatus
import gasho.core.protocol.WatchedSession
import gasho.core.state.worktree.launchSession
import gasho.core.testing.FakeHub
import gasho.core.testing.FakeHub.Companion.machine
import gasho.core.testing.FakeHub.Companion.machineSessions
import gasho.core.testing.FakeHub.Companion.session
import gasho.core.testing.FakeHub.Companion.snapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Gasho サーバーとつなぐ決まり（Web の `lib/store.ts` と同じ）を、偽の hub を相手に、時刻を進めて見る。
 * 時刻は `runTest` の時計で進む（つなぎ直しの 1 秒・ping の 25 秒などは、実際には待たない）。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStoreTest {
    private val hub = FakeHub()
    private val registrations = MemoryRegistrationStore(Registration(hub.server, hub.cookie))

    private fun TestScope.clock(): Clock = object : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(START + currentTime)
    }

    /** 置いてある登録で始める。 */
    private fun TestScope.started(): AppStore =
        AppStore(registrations, hub, backgroundScope, clock = clock()).also {
            it.start()
            runCurrent()
        }

    /** 始めて、最初の `snapshot` まで受ける。 */
    private fun TestScope.synced(heartbeat: Boolean = true): AppStore = started().also {
        hub.say(snapshot(machine("mac", sessions = listOf(session("s1"))), heartbeat = heartbeat))
        runCurrent()
    }

    private fun TestScope.wait(duration: Duration) {
        advanceTimeBy(duration)
        runCurrent()
    }

    @Test
    fun 登録が無ければ_Gasho_サーバーに聞かずに登録の画面を出す() = runTest {
        registrations.clear()
        val store = started()

        assertEquals(Auth.Unregistered, store.state.value.auth)
        assertEquals(emptyList(), hub.calls)
    }

    @Test
    fun 登録のコードで登録すると_つないで最初の_snapshot_を受ける() = runTest {
        registrations.clear()
        val store = started()

        assertEquals("コードが正しくないか、使用済みか、期限が切れています。", store.pair(hub.server, "WRONG", "iPhone"))
        assertNull(registrations.read())

        assertNull(store.pair(hub.server, " ABCD-1234 ", "iPhone"))
        runCurrent()
        assertEquals(Registration(hub.server, hub.cookie), registrations.read())
        assertEquals(Auth.Registered, store.state.value.auth)
        assertEquals("iPhone", store.state.value.me?.name)
        assertTrue(store.state.value.connected)
        // 会話を表示していないことも知らせる（知らせないと、Gasho サーバーは全部の会話の追記を送る）。
        // 変わったセッションだけを受けると言う（言わないと、セッションが 1 つ変わるたびに machine 全体が届く）。
        // 知っている Beta 機能を言う（言うと、Gasho サーバーが beta を送る）。
        assertEquals(listOf(ClientToHub.Presence(visible = true), ClientToHub.Features(features = listOf(ClientFeature.MachineSessions), beta = BETA_FEATURES), ClientToHub.TranscriptWatch(emptyList())), hub.sent)
        assertFalse(store.state.value.synced)

        hub.say(snapshot(machine("mac", sessions = listOf(session("s1")))))
        runCurrent()
        assertTrue(store.state.value.synced)
        assertEquals(listOf("mac"), store.state.value.machines.map { it.id })
    }

    @Test
    fun machine_sessions_の_seq_が飛ぶと_machine_get_を_1_回だけ送り_答えの_machine_で戻る() = runTest {
        val first = machine("mac", sessions = listOf(session("s1"), session("s2"))).copy(sessionsSeq = 1)
        val store = started()
        hub.say(snapshot(first))
        runCurrent()
        fun gets() = hub.sent.filterIsInstance<ClientToHub.MachineGet>()

        // 1 つ先は当てる。
        val second = first.copy(sessions = listOf(session("s1"), session("s2", status = SessionStatus.Busy)), sessionsSeq = 2)
        hub.say(machineSessions(second, "s2"))
        runCurrent()
        assertEquals(second, store.state.value.machines.single())
        assertEquals(emptyList(), gets())

        // seq 3 を取りこぼした。4 と 5 は当てずに、頼み直しは 1 回だけ。
        val fifth = second.copy(sessions = listOf(session("s3")), sessionsSeq = 5)
        hub.say(machineSessions(second.copy(sessions = listOf(session("s1")), sessionsSeq = 4)))
        hub.say(machineSessions(fifth, "s3"))
        runCurrent()
        assertEquals(listOf(ClientToHub.MachineGet("mac")), gets())
        assertEquals(second, store.state.value.machines.single())

        // 答えの machine で、正しい一覧に戻る。そのあとに届く、もう入っているもの（seq 5）は捨て、頼み直さない。
        hub.say(HubToClient.Machine(fifth))
        hub.say(machineSessions(fifth, "s3"))
        runCurrent()
        assertEquals(fifth, store.state.value.machines.single())
        assertEquals(1, gets().size)
        val sixth = fifth.copy(sessions = listOf(session("s3"), session("s4")), sessionsSeq = 6)
        hub.say(machineSessions(sixth, "s4"))
        runCurrent()
        assertEquals(sixth, store.state.value.machines.single())

        // machine を受けたあとに、また飛んだら、また頼み直す。
        hub.say(machineSessions(sixth.copy(sessionsSeq = 8)))
        runCurrent()
        assertEquals(2, gets().size)
    }

    @Test
    fun つなぎ直しの_snapshot_で_machine_を頼み直したことを忘れる() = runTest {
        val first = machine("mac", sessions = listOf(session("s1"))).copy(sessionsSeq = 1)
        val store = started()
        hub.say(snapshot(first))
        runCurrent()
        fun gets() = hub.sent.filterIsInstance<ClientToHub.MachineGet>()

        hub.say(machineSessions(first.copy(sessionsSeq = 3)))
        runCurrent()
        assertEquals(1, gets().size)

        // 答えが来ないまま切れた。つなぎ直した先の snapshot の後に、また飛んだら、もう一度頼み直す。
        hub.drop()
        runCurrent()
        wait(1.seconds)
        hub.say(snapshot(first.copy(sessionsSeq = 10)))
        runCurrent()
        assertEquals(10L, store.state.value.machines.single().sessionsSeq)
        hub.say(machineSessions(first.copy(sessionsSeq = 12)))
        hub.say(machineSessions(first.copy(sessionsSeq = 13)))
        runCurrent()
        assertEquals(listOf(ClientToHub.MachineGet("mac"), ClientToHub.MachineGet("mac")), gets())
        assertEquals(ClientToHub.MachineGet("mac"), hub.socket!!.received.last())
    }

    @Test
    fun つなぎ直すまでの待ちは_1_秒から倍にして_15_秒より長くしない() = runTest {
        val store = synced()
        hub.reachable = false
        hub.drop()
        runCurrent()
        assertFalse(store.state.value.connected)

        var attempts = hub.openAttempts
        for (seconds in listOf(1, 2, 4, 8, 15, 15)) {
            wait(seconds.seconds - 1.milliseconds)
            assertEquals(attempts, hub.openAttempts, "$seconds 秒より前につなぎ直した")
            wait(1.milliseconds)
            assertEquals(++attempts, hub.openAttempts, "$seconds 秒でつなぎ直さなかった")
        }

        // つながったら、待ちを 1 秒に戻す。
        hub.reachable = true
        wait(15.seconds)
        assertTrue(store.state.value.connected)
        hub.drop()
        runCurrent()
        wait(1.seconds)
        assertTrue(store.state.value.connected)
    }

    @Test
    fun 開くのに_10_秒かかったら_やめてつなぎ直す() = runTest {
        hub.answersOpen = false
        val store = started()
        assertEquals(Auth.Registered, store.state.value.auth)
        assertFalse(store.state.value.connected)

        hub.answersOpen = true
        wait(10.seconds - 1.milliseconds)
        assertEquals(1, hub.openAttempts)
        wait(1.milliseconds + 1.seconds)
        assertEquals(2, hub.openAttempts)
        assertTrue(store.state.value.connected)
    }

    @Test
    fun 前に出ているあいだは_25_秒ごとに_ping_を送り_8_秒答えが無ければつなぎ直す() = runTest {
        val store = synced()
        val first = hub.socket!!

        wait(25.seconds)
        assertEquals(ClientToHub.Ping, first.received.last())
        wait(8.seconds - 1.milliseconds)
        assertTrue(first.open)
        wait(1.milliseconds)

        assertFalse(first.open)
        assertEquals(2, hub.sockets.size)
        assertTrue(hub.socket!!.open)
        assertTrue(store.state.value.connected)
    }

    @Test
    fun ping_のあと何か届けば_つなぎ直さない() = runTest {
        synced()

        wait(25.seconds)
        hub.say(HubToClient.Pong)
        wait(8.seconds)

        assertEquals(1, hub.sockets.size)
    }

    @Test
    fun 裏にいるあいだは_ping_を送らず_前に出たらすぐ確かめる() = runTest {
        val store = synced()
        store.setVisible(false)
        runCurrent()
        wait(60.seconds)
        assertEquals(ClientToHub.Presence(visible = false), hub.sent.last())
        assertTrue(ClientToHub.Ping !in hub.sent)

        // 開いて見える接続も、裏にいるあいだに切れているかもしれない。
        store.setVisible(true)
        runCurrent()
        assertEquals(listOf(ClientToHub.Presence(visible = true), ClientToHub.Ping), hub.sent.takeLast(2))
    }

    @Test
    fun ping_に答えない_Gasho_サーバーには_ping_を送らない() = runTest {
        val store = synced(heartbeat = false)
        store.setVisible(true)
        wait(60.seconds)

        assertTrue(ClientToHub.Ping !in hub.sent)
        assertEquals(1, hub.sockets.size)
    }

    @Test
    fun 前に出たら_つなぎ直しを待たずにつなぐ() = runTest {
        val store = synced()
        hub.reachable = false
        hub.drop()
        runCurrent()
        wait(1.seconds)
        assertEquals(2, hub.openAttempts)

        // 次は 2 秒後だが、前に出たら今つなぐ。
        store.setVisible(false)
        hub.reachable = true
        store.setVisible(true)
        runCurrent()
        assertEquals(3, hub.openAttempts)
        assertTrue(store.state.value.connected)
    }

    @Test
    fun Gasho_サーバーにつながらなければ_5_秒ごとに登録を確かめ直す() = runTest {
        hub.reachable = false
        val store = started()
        assertEquals(Auth.Unreachable, store.state.value.auth)

        wait(5.seconds)
        assertEquals(listOf("GET /api/me", "GET /api/me"), hub.calls)

        hub.reachable = true
        wait(5.seconds)
        assertEquals(Auth.Registered, store.state.value.auth)
        assertTrue(store.state.value.connected)
    }

    @Test
    fun 操作の答えを待ち_届いた答えを返す() = runTest {
        val store = synced()

        val result = async { store.sendCommand("mac", SessionCommand.SessionInterrupt("s1")) }
        runCurrent()
        val sent = hub.commands().single()
        assertEquals("mac", sent.machine)
        assertEquals(SessionCommand.SessionInterrupt("s1"), sent.command)
        hub.answer(CommandResult(ok = false, error = "セッションが見つかりません"))
        runCurrent()

        assertEquals(SentResult(CommandResult(ok = false, error = "セッションが見つかりません")), result.await())
    }

    @Test
    fun 端末の設定を_senju_policy_set_で送り_server_result_を待つ() = runTest {
        val store = synced()

        val result = async { store.setSenjuPolicy("d1", SenjuPolicy.Operate) }
        runCurrent()
        val sent = hub.sent.filterIsInstance<ClientToHub.SenjuPolicySet>().single()
        assertEquals("d1", sent.device)
        assertEquals(SenjuPolicy.Operate, sent.policy)
        hub.answer(CommandResult(ok = false, error = "Senju が見つかりません"))
        runCurrent()

        assertEquals("Senju が見つかりません", result.await().error)
    }

    @Test
    fun 答えが無ければ_60_秒で応答が無かったことにする() = runTest {
        val store = synced(heartbeat = false)

        val result = async { store.sendCommand("mac", SessionCommand.SessionInterrupt("s1")) }
        wait(60.seconds)

        assertEquals(SentResult.noAnswer, result.await())
        assertEquals("応答がありませんでした。", result.await().error)
    }

    @Test
    fun 答えの前に切れたら_結果が分からないことにする() = runTest {
        val store = synced()

        val command = async { store.sendCommand("mac", SessionCommand.SessionInterrupt("s1")) }
        val server = async { store.updateServer("0.29.0") }
        runCurrent()
        hub.drop()
        runCurrent()

        for (result in listOf(command.await(), server.await())) {
            assertEquals("Gasho サーバーとの接続が切れたので、結果が分かりません。", result.error)
            assertTrue(result.unknown)
        }
    }

    @Test
    fun つながっていなければ_すぐにつながっていないと答える() = runTest {
        hub.reachable = false
        val store = started()

        assertEquals(SentResult.notConnected, store.sendCommand("mac", SessionCommand.SessionInterrupt("s1")))
        assertEquals("Gasho サーバーにつながっていません。", store.setDefaultEffort(null).error)
    }

    @Test
    fun _4401_で閉じたら_登録の画面に戻り_つなぎ直さない() = runTest {
        val store = synced()

        hub.close(4401)
        runCurrent()

        assertEquals(AppState(auth = Auth.Unregistered, hub = hub.server), store.state.value)
        wait(60.seconds)
        assertEquals(1, hub.openAttempts)
    }

    @Test
    fun つなぎ直したら_開いている会話と_読み込み中のフォルダーとファイルを頼み直す() = runTest {
        val store = synced()
        store.showTranscript("mac", "s1")
        store.loadTranscript("mac", "s1")
        store.loadDir("mac", "s1", "")
        store.loadFile("mac", "s1", "README.md")
        store.loadFile("mac", "s1", "done.md")
        runCurrent()
        hub.say(HubToClient.File("mac", "s1", "done.md", error = "読めません"))
        runCurrent()
        assertEquals("読めません", store.state.value.files[FileKey("mac", "s1", "done.md")]?.error)

        hub.drop()
        runCurrent()
        wait(1.seconds)

        assertEquals(
            listOf(
                ClientToHub.Presence(visible = true),
                ClientToHub.Features(features = listOf(ClientFeature.MachineSessions), beta = BETA_FEATURES),
                ClientToHub.TranscriptWatch(listOf(WatchedSession("mac", "s1"))),
                ClientToHub.TranscriptGet("mac", "s1", before = null, limit = PAGE_SIZE),
                ClientToHub.DirGet("mac", "s1", ""),
                ClientToHub.FileGet("mac", "s1", "README.md"),
            ),
            hub.socket!!.received,
        )
    }

    @Test
    fun 表示している会話を知らせ_表示しなくなった会話は_60_秒で消し_つなぎ直しても読み直さない() = runTest {
        val store = synced()
        val s1 = SessionKey("mac", "s1")
        val s2 = SessionKey("mac", "s2")
        fun open(key: SessionKey): () -> Unit {
            val end = store.showTranscript(key.machine, key.sessionId)
            store.loadTranscript(key.machine, key.sessionId)
            runCurrent()
            hub.say(HubToClient.TranscriptPage(key.machine, key.sessionId, entries = emptyList(), start = 0, total = 0))
            runCurrent()
            return end
        }
        fun watch(vararg keys: SessionKey) = ClientToHub.TranscriptWatch(keys.map { WatchedSession(it.machine, it.sessionId) })

        val endS1 = open(s1)
        // 会話を読む前に知らせる。読んだあとに足された発言が届く。
        assertEquals(listOf(watch(s1), ClientToHub.TranscriptGet("mac", "s1", before = null, limit = PAGE_SIZE)), hub.sent.takeLast(2))
        val endS2 = open(s2)
        assertEquals(watch(s1, s2), hub.sent.filterIsInstance<ClientToHub.TranscriptWatch>().last())

        endS1()
        endS2()
        assertEquals(watch(), hub.sent.last())
        // s2 は、消える前に出し直したので残る。
        val againS2 = store.showTranscript("mac", "s2")
        wait(KEEP_HIDDEN - 1.milliseconds)
        assertEquals(setOf(s1, s2), store.state.value.transcripts.keys)
        wait(1.milliseconds)
        assertEquals(setOf(s2), store.state.value.transcripts.keys)

        // s1 を読み直して閉じる。消えるまでは持つが、つなぎ直しても読み直さない。
        open(s1)()
        hub.drop()
        runCurrent()
        wait(1.seconds)
        assertEquals(setOf(s1, s2), store.state.value.transcripts.keys)
        assertEquals(
            listOf(ClientToHub.Presence(visible = true), ClientToHub.Features(features = listOf(ClientFeature.MachineSessions), beta = BETA_FEATURES), watch(s2), ClientToHub.TranscriptGet("mac", "s2", before = null, limit = PAGE_SIZE)),
            hub.socket!!.received,
        )
        againS2()
    }

    @Test
    fun つながっていないときに頼んだフォルダーは_つながっていないと出す() = runTest {
        hub.reachable = false
        val store = started()

        store.loadDir("mac", "s1", "src")

        assertEquals(DirState(loading = false, error = "Gasho サーバーにつながっていません。"), store.state.value.dirs[FileKey("mac", "s1", "src")])
    }

    @Test
    fun 始めたセッションを_working_server_が一覧に載せるまで覚える() = runTest {
        val store = synced()

        val result = async { store.sendCommand("mac", SessionCommand.SessionLaunch(cwd = "/Users/me/work")) }
        runCurrent()
        hub.answer(CommandResult(ok = true, sessionId = "new"))
        runCurrent()
        assertTrue(result.await().ok)
        assertTrue(store.state.value.isStarting("mac", "new", START + currentTime))

        hub.say(HubToClient.Machine(machine("mac", sessions = listOf(session("s1"), session("new")))))
        runCurrent()
        assertFalse(store.state.value.isStarting("mac", "new", START + currentTime))
    }

    /** G2RUSL は Gasho Canary（パソコン）だけが頼む。アプリは動く部品を描かないので、頼む項目を載せない（4rtofl/Gasho.Epic#1460）。 */
    @Test
    fun アプリから始めるセッションには_G2RUSL_を頼む項目を載せない() = runTest {
        val store = synced()

        val result = async { launchSession(store, "mac", "/Users/me/work", AgentKind.Codex, name = "調査", trust = true) }
        runCurrent()
        val sent = hub.commands().single()
        val json = GashoJson.encodeToJsonElement(ClientToHub.serializer(), sent).jsonObject
        assertEquals(setOf("type", "requestId", "machine", "cwd", "name", "trust", "agent"), json.keys)
        assertEquals("session.launch", json.getValue("type").jsonPrimitive.content)

        hub.answer(CommandResult(ok = true, sessionId = "new"))
        runCurrent()
        assertTrue(result.await().ok)
    }

    @Test
    fun ファイルを書いたら_書いた中身をそのファイルとして持つ() = runTest {
        val store = synced()

        val result = async { store.saveFile("mac", "s1", "notes.md", "# メモ", baseHash = "h1") }
        runCurrent()
        val write = hub.commands().single().command as SessionCommand.FileWrite
        assertEquals("h1", write.baseHash)
        hub.answer(CommandResult(ok = true, written = FileStamp(hash = "h2", size = 8, mtime = 1_700_000_000_500)))
        runCurrent()
        assertTrue(result.await().ok)

        val file = store.state.value.files[FileKey("mac", "s1", "notes.md")]?.file
        assertEquals("# メモ", file?.text)
        assertEquals("h2", file?.hash)
        assertEquals(true, file?.writable)
    }

    @Test
    fun 同じ_Gasho_サーバーに登録し直したら_読み込んだものを残してつなぎ直す() = runTest {
        val store = synced()

        assertNull(store.pair(hub.server, hub.pairingCode, "iPhone"))
        assertFalse(store.state.value.connected)
        assertEquals(listOf("mac"), store.state.value.machines.map { it.id })
        assertFalse(hub.sockets.first().open)

        runCurrent()
        assertTrue(store.state.value.connected)
        assertEquals(2, hub.sockets.size)
    }

    @Test
    fun 接続先を変えると_試し直すのをやめて登録の画面を出し_start_で前の_Gasho_サーバーにつなぎ直せる() = runTest {
        hub.reachable = false
        val store = started()
        assertEquals(Auth.Unreachable, store.state.value.auth)

        store.changeServer()
        assertEquals(AppState(auth = Auth.Unregistered, hub = hub.server), store.state.value)
        val calls = hub.calls.size
        wait(30.seconds)
        assertEquals(calls, hub.calls.size)
        assertEquals(Registration(hub.server, hub.cookie), registrations.read())

        hub.reachable = true
        store.start()
        runCurrent()
        assertEquals(Auth.Registered, store.state.value.auth)
        assertTrue(store.state.value.connected)
    }

    @Test
    fun 別の_Gasho_サーバーに登録したら_前のものをすべて忘れる() = runTest {
        val store = synced()
        val other = GashoServer.parse("http://other.test:7740")!!

        assertNull(store.pair(other, hub.pairingCode, "iPhone"))

        assertEquals(AppState(auth = Auth.Checking, hub = other), store.state.value)
        assertEquals(Registration(other, hub.cookie), registrations.read())
        assertFalse(hub.sockets.first().open)
    }

    @Test
    fun 登録を取り消したら_置いてある登録を消して登録の画面を出す() = runTest {
        val store = synced()

        assertNull(store.unregister())
        runCurrent()

        assertEquals(listOf("GET /api/me", "POST /api/logout"), hub.calls)
        assertNull(registrations.read())
        assertEquals(Auth.Unregistered, store.state.value.auth)
        assertNull(hub.socket)
    }

    private companion object {
        const val START = 1_765_000_000_000
    }
}
