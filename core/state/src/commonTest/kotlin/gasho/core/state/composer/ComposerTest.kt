// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.composer

import gasho.core.client.MemoryRegistrationStore
import gasho.core.client.Registration
import gasho.core.protocol.AgentInfo
import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentOperation
import gasho.core.protocol.AgentStatus
import gasho.core.protocol.CommandResult
import gasho.core.protocol.EffortLevel
import gasho.core.protocol.InputFeature
import gasho.core.protocol.ModelOption
import gasho.core.protocol.SessionCommand
import gasho.core.protocol.SessionModel
import gasho.core.protocol.SwitchField
import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptRole
import gasho.core.state.AppStore
import gasho.core.state.SessionKey
import gasho.core.testing.FakeHub
import gasho.core.testing.FakeHub.Companion.machine
import gasho.core.testing.FakeHub.Companion.session
import gasho.core.testing.FakeHub.Companion.snapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * 入力欄から送る決まり（Web の `views/session.tsx` の `Composer` と `lib/pending.ts`・`lib/drafts.ts`）。
 * 送る処理は、偽の hub を相手に、時刻を進めて見る。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ComposerTest {
    private val hub = FakeHub()
    private val key = SessionKey("mac", "s1")

    private fun TestScope.composer(): Composer {
        val clock = object : Clock {
            override fun now(): Instant = Instant.fromEpochMilliseconds(START + currentTime)
        }
        val store = AppStore(MemoryRegistrationStore(Registration(hub.server, hub.cookie)), hub, backgroundScope, clock = clock)
        store.start()
        runCurrent()
        hub.say(snapshot(machine("mac", sessions = listOf(session("s1")))))
        runCurrent()
        return Composer(store)
    }

    @Test
    fun 送れた発言は会話に出なくても_20_秒で消え_送れなければ書いたものを入力欄に戻す() = runTest {
        val c = composer()
        c.drafts.update(key) { it.copy(text = "  一覧を新しい順に  ") }

        val sent = c.send(key, "  一覧を新しい順に  ", emptyList(), Switches(effort = EffortLevel.High), entries = 3)
        runCurrent()
        assertEquals("", c.drafts.of(key).text)
        assertEquals(listOf("一覧を新しい順に"), c.drafts.of(key).history)
        val input = hub.commands().last().command as SessionCommand.SessionInput
        assertEquals("一覧を新しい順に", input.text)
        assertEquals(EffortLevel.High, input.effort)
        assertEquals(PendingState.Sending, c.pending.of(key).single().state)
        hub.answer(CommandResult(ok = true))
        runCurrent()
        assertTrue(sent.await().ok)
        assertEquals(PendingState.Sent, c.pending.of(key).single().state)
        advanceTimeBy(SENT_GRACE_MS + 1)
        assertEquals(emptyList(), c.pending.of(key))

        val failed = c.send(key, "もう一度", emptyList(), Switches(), entries = 3)
        runCurrent()
        hub.answer(CommandResult(ok = false, error = "セッションが見つかりません"))
        runCurrent()
        assertEquals("セッションが見つかりません", failed.await().error)
        assertEquals("もう一度", c.drafts.of(key).text)
        assertEquals(emptyList(), c.pending.of(key))
    }

    @Test
    fun 作業中に打ち込んだ発言は_作業が終わるまで出し続ける() = runTest {
        val c = composer()
        c.pending.sessionWorking(key, true)
        c.send(key, "テストも", emptyList(), Switches(), entries = 0)
        runCurrent()
        hub.answer(CommandResult(ok = true))
        runCurrent()
        advanceTimeBy(60.seconds)
        assertTrue(c.pending.of(key).single().whileWorking)

        c.pending.sessionWorking(key, false)
        advanceTimeBy(SENT_GRACE_MS + 1)
        assertEquals(emptyList(), c.pending.of(key))
    }

    @Test
    fun 接続が切れて結果が分からなければ_入力欄に戻さずに_頼まれたら書いていた文字の後ろに戻す() = runTest {
        val c = composer()
        c.send(key, "README を直して", emptyList(), Switches(), entries = 5)
        runCurrent()
        hub.drop()
        runCurrent()
        assertEquals("", c.drafts.of(key).text)
        assertEquals(emptyList(), c.pending.of(key))
        val unsent = c.drafts.of(key).unsent.single()
        assertEquals(5, unsent.sent.after)

        c.drafts.update(key) { it.copy(text = "先に\n") }
        assertNull(c.putBack(key, canAttach = true))
        assertEquals("先に\nREADME を直して", c.drafts.of(key).text)
        assertEquals(emptyList(), c.drafts.of(key).unsent)
    }

    @Test
    fun 切り替えられなかったものは_選んだものを外し_送るあいだに選び直したものは残す() = runTest {
        val c = composer()
        c.drafts.update(key) { it.copy(picks = Picks(model = SessionModel.Opus, effort = EffortLevel.Max)) }
        val sent = c.send(key, "はい", emptyList(), Switches(model = SessionModel.Opus, effort = EffortLevel.Max), entries = 0)
        runCurrent()
        c.drafts.update(key) { it.copy(picks = it.picks.copy(effort = EffortLevel.Low)) }
        hub.answer(CommandResult(ok = true, unapplied = listOf(SwitchField.Model, SwitchField.Effort), warning = "モデルを切り替えられませんでした。"))
        runCurrent()

        assertEquals("モデルを切り替えられませんでした。", sent.await().warning)
        assertEquals(Picks(effort = EffortLevel.Low), c.drafts.of(key).picks)
    }

    @Test
    fun Fast_を選んで送ると_fast_を付け_unapplied_の_Fast_は_Fast_の選択だけを外す() = runTest {
        val c = composer()
        c.drafts.update(key) { it.copy(picks = Picks(ultracode = true, fast = true)) }
        val sent = c.send(key, "急いで", emptyList(), Switches(ultracode = true, fast = true), entries = 0)
        runCurrent()
        val input = hub.commands().last().command as SessionCommand.SessionInput
        assertEquals(true, input.fast)
        assertEquals(true, input.ultracode)
        hub.answer(CommandResult(ok = true, unapplied = listOf(SwitchField.Fast), warning = "Fast を切り替えられませんでした。"))
        runCurrent()

        assertEquals("Fast を切り替えられませんでした。", sent.await().warning)
        assertEquals(Picks(ultracode = true), c.drafts.of(key).picks)
    }

    @Test
    fun unapplied_の_Ultracode_は_Ultracode_の選択だけを外し_知らないものは何も外さない() = runTest {
        val c = composer()
        c.drafts.update(key) { it.copy(picks = Picks(ultracode = true, fast = false)) }
        val sent = c.send(key, "はい", emptyList(), Switches(ultracode = true, fast = false), entries = 0)
        runCurrent()
        hub.answer(CommandResult(ok = true, unapplied = listOf(SwitchField.Ultracode, SwitchField("later"))))
        runCurrent()

        assertTrue(sent.await().ok)
        assertEquals(Picks(fast = false), c.drafts.of(key).picks)
    }

    @Test
    fun Fast_を選ばなければ_fast_は送らない() = runTest {
        val c = composer()
        c.send(key, "はい", emptyList(), Switches(), entries = 0)
        runCurrent()
        assertNull((hub.commands().last().command as SessionCommand.SessionInput).fast)
        val json = gasho.core.protocol.GashoJson.encodeToString(
            SessionCommand.serializer(),
            SessionCommand.SessionInput(sessionId = "s1", text = "はい", fast = true),
        )
        assertTrue(json.contains("\"fast\":true"), json)
    }

    @Test
    fun セッションが選んだ_Fast_で動くようになったら_選んだものを外す() = runTest {
        val c = composer()
        c.drafts.update(key) { it.copy(picks = Picks(ultracode = true, fast = true)) }
        c.followSession(key, current = null, effort = null, ultracode = false, fast = true)
        assertEquals(Picks(ultracode = true), c.drafts.of(key).picks)
    }

    @Test
    fun Fast_は名前に_Sonnet_か_Haiku_が入るモデルでは使えず_既定は指すモデルで見る() {
        val mac = machine("mac").copy(
            models = listOf(ModelOption(SessionModel.Default, "Sonnet 5.5"), ModelOption(SessionModel.Opus, "Opus 5.5")),
        )
        assertTrue(fastModel(mac, "opus", "Opus 5.5"))
        assertTrue(fastModel(mac, "fable", null))
        assertEquals(false, fastModel(mac, "sonnet", "Opus 5.5"))
        assertEquals(false, fastModel(mac, "haiku", null))
        // 既定: セッション自身の名前、無ければ working server が読んだ名前。
        assertTrue(fastModel(mac, "default", "Opus 5.5 (default)"))
        assertEquals(false, fastModel(mac, "default", "Opus 5.5"))
        assertEquals(false, fastModel(mac, "default", null))
        assertTrue(fastModel(machine("old"), "default", null))
        // 選択肢に無いモデル。
        assertEquals(false, fastModel(mac, KEEP_MODEL, "Claude Sonnet 4.6"))
        assertTrue(fastModel(mac, KEEP_MODEL, "Opus 4.6"))
    }

    @Test
    fun 結果が来なかった発言は_送ったあとに記録された同じ形の発言だけを取る() {
        val zone = TimeZone.UTC
        val at = Instant.parse("2026-12-04T03:00:00Z").toEpochMilliseconds()
        val entries = listOf(
            entry("はい", "2026-12-04T02:59:00Z"),
            entry("はい", "2026-12-04T03:00:05Z"),
            entry("<bash-input>ls -la</bash-input>", "2026-12-04T03:00:06Z"),
            entry("@/Users/me/.gasho/gasho/attachments/s1/1700-1-%E7%94%BB%E5%83%8F.png\n画像を見て", "2026-12-04T03:00:07Z"),
        )
        val list = listOf(SentAs("はい", emptyList(), 0, at), SentAs("はい", emptyList(), 0, at), SentAs("!ls -la", emptyList(), 0, at))
        assertEquals(listOf(1, -1, 2), recordedAsSent(list, entries, 0, zone))

        val left = notRecordedYet(list.mapIndexed { i, s -> Unsent("u$i", s.text, emptyList(), s) }, entries, 0, zone)
        assertEquals(listOf("u1"), left.map { it.id })
        // 見つけた発言の後ろから探す。
        assertEquals(2, left.single().sent.after)

        assertTrue(recorded("画像を見て", 3, entries, 0))
        assertTrue(recorded("!ls -la", 0, entries, 0))
        assertEquals("画像_.png", savedName("../「画像」.png"))
        assertEquals("a__b-c_d.txt", savedName("C:\\x\\a_「b-c😀😀d.txt"))
        assertEquals("file", savedName("._😀"))
    }

    @Test
    fun Claude_Code_のほかのセッションには_Claude_Code_のモデルを出さず_Effort_はエージェントができれば出す() {
        val ops = listOf(AgentOperation.Model, AgentOperation.Effort, AgentOperation.Files, AgentOperation.Skills)
        val mac = machine("mac").copy(
            features = InputFeature.known,
            agents = mapOf(
                AgentKind.Claude.value to AgentInfo(status = AgentStatus.Available, operations = AgentOperation.known),
                AgentKind.Codex.value to AgentInfo(status = AgentStatus.Available, canLaunch = true, operations = ops),
                AgentKind.Antigravity.value to AgentInfo(status = AgentStatus.Available, canLaunch = true, operations = ops),
            ),
        )
        assertEquals(InputFeature.known, inputFeatures(mac, session("c")))
        val others = listOf(InputFeature.Effort, InputFeature.Files)
        assertEquals(others, inputFeatures(mac, session("x").copy(agent = AgentKind.Codex)))
        assertEquals(others, inputFeatures(mac, session("a").copy(agent = AgentKind.Antigravity)))
    }

    @Test
    fun モデルの選択肢は_working_server_が読んだ名前で出し_1_時間より前に読んだ既定には読んだときを添える() {
        val now = START
        val mac = machine("mac").copy(
            models = listOf(ModelOption(SessionModel.Default, "Opus 5.5"), ModelOption(SessionModel.Opus, "Opus 5.5"), ModelOption(SessionModel.Sonnet, "Sonnet 5.5")),
            modelsAt = now - 2 * 3_600_000L,
        )
        assertEquals("default", currentModel(mac, "Sonnet 5.5 (default)"))
        assertEquals("sonnet", currentModel(mac, "Sonnet 5.5"))
        assertEquals(KEEP_MODEL, currentModel(mac, "Opus 4.6"))
        assertEquals("haiku", currentModel(machine("old"), "Haiku 5.5"))

        val options = modelOptions(mac, KEEP_MODEL, "Opus 4.6", canPickFable = false, picked = null, now = now, zone = TimeZone.UTC)
        assertEquals(listOf(KEEP_MODEL, "default", "opus", "sonnet"), options.map { it.id })
        assertEquals("既定（Opus 5.5）", options[1].name)
        assertEquals("Claude Code の既定（おすすめ）のモデル（2 時間前に確認）", options[1].description)
        assertEquals("いま", options[0].badge)
        assertEquals("既定（Sonnet 5.5）", modelOptions(mac, "default", "Sonnet 5.5 (default)", true, null, now, TimeZone.UTC)[0].name)
    }

    private fun entry(text: String, ts: String) =
        TranscriptEntry(uuid = ts, ts = ts, role = TranscriptRole.User, blocks = listOf(TranscriptBlock.Text(text)))

    private companion object {
        const val START = 1_765_000_000_000
    }
}
