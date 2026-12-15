// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.AgentInfo
import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentOperation
import gasho.core.protocol.AgentStatus
import gasho.core.protocol.BackgroundTask
import gasho.core.protocol.BackgroundTaskKind
import gasho.core.protocol.GitHubRepo
import gasho.core.protocol.Hibernation
import gasho.core.protocol.RegisteredRepo
import gasho.core.protocol.RepoWorktree
import gasho.core.protocol.SessionStatus
import gasho.core.state.SessionKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Web の `apps/web/test/sessions.test.ts` の写し（`rememberStarting` などは `SmallRulesTest`）と、`test/agents.test.tsx` のうち
 * 画面を使わない分の写し。
 */
class SessionsTest {
    private val app = worktree("/src/app", "/src/app", "main")

    @Test
    fun セッションは_working_server_と_worktree_でまとめ_最後に使った_worktree_を先に_タブは始めた順() {
        val feat = worktree("/src/app-x", "/src/app", "feat/x")
        val list = worktreesByLastUse(
            listOf(
                machine(
                    "mac",
                    listOf(
                        session("a", cwd = "/src/app/web", worktree = app, startedAt = 20, lastActivityAt = 300),
                        session("b", cwd = "/src/app", worktree = app, startedAt = 10, lastActivityAt = 100),
                        session("c", cwd = "/src/app-x", worktree = feat, startedAt = 30, lastActivityAt = 400),
                    ),
                ),
                // ほかの working server の同じフォルダーは、別の worktree。
                machine("ubuntu", listOf(session("d", cwd = "/src/app", worktree = app, startedAt = 40, lastActivityAt = 200))),
            ),
        )
        assertEquals(
            listOf("mac feat/x: c", "mac main: b,a", "ubuntu main: d"),
            list.map { w -> "${w.machine.id} ${w.label}: ${w.sessions.joinToString(",") { it.sessionId }}" },
        )
    }

    @Test
    fun worktree_はブランチかフォルダーで_リポジトリは_GitHub_かリポジトリのフォルダーで名付ける() {
        val github = GitHubRepo("4rtofl", "Gasho", "https://github.com/4rtofl/Gasho")
        val list = worktreesByLastUse(
            listOf(
                machine(
                    "mac",
                    listOf(
                        session("gh", cwd = "/w/gasho", worktree = worktree("/w/gasho", "/w/gasho", "main"), github = github, lastActivityAt = 5),
                        session("detached", cwd = "/w/lib-old", worktree = worktree("/w/lib-old", "/w/lib.git"), lastActivityAt = 4),
                        // リポジトリの外のフォルダー、または worktree を知らせない古い gasho-daemon: セッションのフォルダー。
                        session("plain", cwd = "/w/notes", lastActivityAt = 3),
                        session("rc", cwd = "/w/other", lastActivityAt = 9, managed = null),
                    ),
                ),
            ),
        )
        assertEquals(listOf("main" to "Gasho", "lib-old" to "lib", "notes" to null), list.map { it.label to it.repo })
        // プラグインに渡すもの（docs/plugins.md、P15）。セッションが無くなってドロワーが覚えたあとも同じ。
        val gasho = list[0]
        val notes = list[2]
        assertEquals(listOf("main", "/w/gasho", github), listOf(gasho.branch, gasho.repoFolder, gasho.github))
        assertEquals(listOf(null, null, null), listOf(notes.branch, notes.repoFolder, notes.github))
        val kept = worktreesByLastUse(listOf(machine("mac")), listOf(rememberedOf(gasho))).single()
        assertEquals(listOf("main", "/w/gasho", github), listOf(kept.branch, kept.repoFolder, kept.github))
    }

    @Test
    fun worktree_はフォルダーに付けた名前を出す_セッションのも登録したリポジトリのも覚えたものも_端末は名前を覚えない() {
        val withSession = session("a", cwd = "/w/a/src", worktree = worktree("/w/a", "/w/repo", "feat/a"))
        val m = machine(
            "mac",
            listOf(withSession),
            repos = listOf(RegisteredRepo(path = "/w/repo", worktrees = listOf(RepoWorktree("/w/repo", "main"), RepoWorktree("/w/b", "feat/b")))),
            worktreeNames = mapOf("/w/a" to "#1 a", "/w/b" to "#2 b", "/w/c" to "#3 c"),
        )
        val list = worktreesByLastUse(listOf(m), listOf(remembered("mac", "/w/c", "feat/c", subfolders = true)))
        assertEquals(
            listOf(
                listOf("/w/a", "#1 a", "feat/a"),
                listOf("/w/repo", "main", "main"),
                listOf("/w/b", "#2 b", "feat/b"),
                listOf("/w/c", "#3 c", "feat/c"),
            ),
            list.map { listOf(it.path, worktreeTitle(it), it.label) },
        )
        // 名前は Gasho サーバーが持つ。そこで消せば、どの端末でもブランチがまた出る。RememberedWorktree は名前を持たない。
        assertEquals("feat/a", rememberedOf(list[0]).label)
    }

    @Test
    fun セッションの無い覚えた_worktree_は最後に_1_つずつ並ぶ() {
        val mac = machine("mac", listOf(session("a", cwd = "/src/app", worktree = app, startedAt = 1), session("b", cwd = "/src/app", worktree = app, startedAt = 2)))
        val live = worktreesByLastUse(listOf(mac)).single()
        val gone = remembered("mac", "/src/app-old", "feat/old", subfolders = true, repo = "app")
        val list = worktreesByLastUse(listOf(mac), listOf(gone, rememberedOf(live), gone.copy(machine = "unregistered")))
        assertEquals(listOf("main /src/app 2", "feat/old /src/app-old 0"), list.map { "${it.label} ${it.path} ${it.sessions.size}" })
    }

    @Test
    fun Gasho_の外で開いたセッションは中の_worktree_に付き_自分の行を作らず_プロセスが要る() {
        val feat = worktree("/src/app-x", "/src/app", "feat/x")
        fun outside(id: String, cwd: String, worktree: gasho.core.protocol.SessionWorktree? = null, startedAt: Long? = null, pid: Int? = 100, kind: String? = null) =
            session(id, cwd = cwd, worktree = worktree, startedAt = startedAt, managed = null, pid = pid, kind = kind)
        val mac = machine(
            "mac",
            listOf(
                session("a", cwd = "/src/app", worktree = app, lastActivityAt = 1),
                outside("o2", "/src/app/web", app, startedAt = 20),
                outside("o1", "/src/app", app, startedAt = 10),
                // Claude Code が裏で動かしていて、終わらせるプロセスが無い。
                outside("bg", "/src/app", app, pid = null, kind = "background"),
                outside("x", "/src/app-x", feat),
                // ドロワーに行の無いフォルダー。
                outside("elsewhere", "/tmp/scratch"),
            ),
            repos = listOf(RegisteredRepo(path = "/src/app", worktrees = listOf(RepoWorktree("/src/app", "main"), RepoWorktree("/src/app-x", "feat/x")))),
        )
        assertEquals(
            listOf("main: a / o1,o2", "feat/x:  / x"),
            worktreesByLastUse(listOf(mac)).map { w -> "${w.label}: ${w.sessions.joinToString(",") { it.sessionId }} / ${w.outside.joinToString(",") { it.sessionId }}" },
        )
    }

    @Test
    fun 登録したリポジトリのほかの_worktree_はセッションのあるものに続き_覚えたものが残るかは_git_の一覧で決まる() {
        val mac = machine(
            "mac",
            listOf(session("a", cwd = "/src/app", worktree = app, lastActivityAt = 1), session("n", cwd = "/notes", lastActivityAt = 2)),
            repos = listOf(
                RegisteredRepo(
                    path = "/src/app",
                    github = GitHubRepo("o", "app", "https://github.com/o/app"),
                    worktrees = listOf(
                        // セッションの worktree を読んだあとに切り替えた。
                        RepoWorktree("/src/app", "feat/y"),
                        RepoWorktree("/src/app-x", "feat/x"),
                        RepoWorktree("/src/app-detached"),
                    ),
                ),
            ),
        )
        val kept = listOf(
            // そのあと git で消した: リポジトリの一覧にもう無い。
            remembered("mac", "/src/app-old", "feat/old", subfolders = true, repo = "app", repoFolder = "/src/app"),
            remembered("mac", "/lib", "main", subfolders = true, repo = "lib", repoFolder = "/lib"),
        )
        val list = worktreesByLastUse(listOf(mac), kept)
        assertEquals(
            listOf("notes 1", "feat/y 1 registered", "feat/x 0 registered", "app-detached 0 registered", "main 0"),
            list.map { "${it.label} ${it.sessions.size}${if (it.registered) " registered" else ""}" },
        )
        // プラグインに渡すもの（docs/plugins.md、P15）も git の一覧から。
        assertEquals(
            listOf(listOf("feat/y", "/src/app", null), listOf("feat/x", "/src/app", "app"), listOf(null, "/src/app", "app")),
            list.subList(1, 4).map { listOf(it.branch, it.repoFolder, it.github?.name) },
        )
        assertEquals(listOf(repoKeyOf(list[1]) to "app", repoKeyOf(list[4]) to "lib"), repoChoices(list).map { it.key to it.name })
    }

    @Test
    fun worktree_の状態はいちばん急ぐセッションのもの_オフラインとセッションが無いときは_unknown_最後に使った時刻はセッションの最新() {
        fun statuses(statuses: List<SessionStatus>) = statuses.mapIndexed { i, status -> session("s$i", status = status, startedAt = i.toLong(), lastActivityAt = 100L + i) }
        val mac = machine("mac")
        assertEquals(SessionStatus.Busy, worktreeStatus(mac, statuses(listOf(SessionStatus.Idle, SessionStatus.Busy))))
        assertEquals(SessionStatus.Waiting, worktreeStatus(mac, statuses(listOf(SessionStatus.Busy, SessionStatus.Waiting, SessionStatus.Idle))))
        assertEquals(SessionStatus.Idle, worktreeStatus(mac, statuses(listOf(SessionStatus.Idle))))
        assertEquals(SessionStatus.Unknown, worktreeStatus(mac, statuses(listOf(SessionStatus.Unknown))))
        assertEquals(SessionStatus.Unknown, worktreeStatus(mac, statuses(emptyList())))
        assertEquals(SessionStatus.Unknown, worktreeStatus(machine("mac", connected = false), statuses(listOf(SessionStatus.Waiting))))
        assertEquals(102L, worktreeLastUsed(statuses(listOf(SessionStatus.Idle, SessionStatus.Busy, SessionStatus.Idle))))
        assertNull(worktreeLastUsed(statuses(emptyList())))
    }

    @Test
    fun 選んだリポジトリに絞り込んだ_worktree_は順を変えない_何も選ばなければ全部() {
        val machines = listOf(
            machine(
                "mac",
                listOf(
                    session("a", worktree = app, lastActivityAt = 300),
                    session("b", cwd = "/src/lib", worktree = worktree("/src/lib", "/src/lib", "main"), lastActivityAt = 200),
                    // リポジトリの外: どのリポジトリを選んでも入らない。
                    session("c", cwd = "/tmp/notes", lastActivityAt = 100),
                ),
            ),
        )
        val all = worktreesByLastUse(machines)
        val choices = repoChoices(all)
        assertEquals(listOf("/src/app", "/src/lib", "/tmp/notes"), narrowWorktrees(all, emptyList()).map { it.path })
        assertEquals(listOf("/src/lib"), narrowWorktrees(all, choices.filter { it.name == "lib" }).map { it.path })
        assertEquals(listOf("/src/lib", "/src/app"), narrowWorktrees(all.reversed(), choices).map { it.path })
    }

    @Test
    fun worktree_の点はいちばん急ぐセッションのもの_セッションが無ければ灰_読んでいない通知があればベル() {
        val lib = worktree("/src/lib", "/src/lib", "main")
        val mac = machine(
            "mac",
            listOf(
                session("a", cwd = "/src/app", worktree = app, status = SessionStatus.Idle),
                session("b", cwd = "/src/app", worktree = app, status = SessionStatus.Busy),
                session("c", cwd = "/src/lib", worktree = lib, status = SessionStatus.Idle),
            ),
        )
        val gone = remembered("mac", "/src/old", "feat/old", subfolders = true)
        fun dots(notes: List<gasho.core.protocol.GashoNotification>, machines: List<gasho.core.protocol.MachineInfo> = listOf(mac)): List<String> {
            val unread = unreadSessions(notes)
            return worktreesByLastUse(machines, listOf(gone)).map { "${it.label} ${it.path}: ${worktreeDot(it, unread).status} ${worktreeDot(it, unread).unread}" }
        }

        // 読んだ通知と、ほかの working server の同じ id のセッションの通知では、ベルを出さない。
        assertEquals(
            listOf("main /src/app: busy false", "main /src/lib: idle false", "feat/old /src/old: none false"),
            dots(listOf(note("mac", "a", true), note("ubuntu", "c", false))),
        )
        assertEquals(
            listOf("main /src/app: busy true", "main /src/lib: idle false", "feat/old /src/old: none false"),
            dots(listOf(note("mac", "a", false))),
        )
        // オフラインでは状態は分からないが、読んでいないものは読んでいないまま。
        val offline = mac.copy(connected = false)
        assertEquals(
            listOf("main /src/app: unknown false", "main /src/lib: unknown true", "feat/old /src/old: unknown false"),
            dots(listOf(note("mac", "c", false)), listOf(offline)),
        )
        assertEquals(Dot(DotStatus.Unknown, true), sessionDot(offline, offline.sessions[2], unreadSessions(listOf(note("mac", "c", false)))))
        // /clear のあと、前の id に届いたものは、続きのセッションのベルを鳴らす。
        val cleared = machine("mac", listOf(session("a2", cwd = "/src/app", worktree = app, previousSessionIds = listOf("a"))))
        assertEquals("main /src/app: idle true", dots(listOf(note("mac", "a", false)), listOf(cleared))[0])
    }

    @Test
    fun 始めた作業が裏で動いているあいだ_idle_のセッションは作業中に見え_自分の状態は_idle_のまま() {
        val task = BackgroundTask(id = "t", kind = BackgroundTaskKind.Shell, title = "tests")
        val running = session("a", status = SessionStatus.Idle, background = listOf(task))
        assertEquals(SessionStatus.Busy, shownStatus(running))
        assertEquals(SessionStatus.Idle, running.status)
        assertEquals(SessionStatus.Idle, shownStatus(session("b", status = SessionStatus.Idle)))
        assertEquals(SessionStatus.Idle, shownStatus(session("c", status = SessionStatus.Idle, background = emptyList())))
        assertEquals(SessionStatus.Waiting, shownStatus(session("d", status = SessionStatus.Waiting, background = listOf(task))))
        val mac = machine("mac", listOf(running))
        assertEquals(DotStatus.Busy, sessionDot(mac, running, emptySet()).status)
        assertEquals(SessionStatus.Busy, worktreeStatus(mac, listOf(running)))
    }

    @Test
    fun clear_の前の_id_を開いた画面はそれを持つセッションへ移り_一覧にある_id_と知らない_id_は移らない() {
        val mac = machine("mac", listOf(session("b", previousSessionIds = listOf("a", "c")), session("c")))
        assertEquals("b", movedSession(mac, "a")?.sessionId)
        // "c" は自分のセッションとしてまた動いている（前の会話を開き直した）: その画面は移らない。
        assertNull(movedSession(mac, "c"))
        assertNull(movedSession(mac, "x"))
        assertNull(movedSession(null, "a"))
    }

    @Test
    fun 休止したセッションの点は待機中と同じで_その_worktree_も同じ_戻っている途中のものは作業中() {
        val tree = worktree("/repo", "/repo", "main")
        val asleep = session("s1", hibernation = Hibernation.Hibernated, worktree = tree)
        val back = session("s2", hibernation = Hibernation.Resuming, worktree = tree)
        val m = machine("m1", listOf(asleep, back))
        assertEquals(DotStatus.Idle, sessionDot(m, asleep, emptySet()).status)
        assertEquals(DotStatus.Busy, sessionDot(m, back, emptySet()).status)
        assertEquals(DotStatus.Unknown, sessionDot(m.copy(connected = false), asleep, emptySet()).status)
        val asleepOnly = worktreesByLastUse(listOf(machine("m1", listOf(asleep)))).single()
        assertEquals(DotStatus.Idle, worktreeDot(asleepOnly, emptySet()).status)
        // Web と同じく、戻っている途中のセッションだけの worktree の行の点は、作業中の色にならない（docs/screens.md）。
        val backOnly = worktreesByLastUse(listOf(machine("m1", listOf(back)))).single()
        assertEquals(DotStatus.Idle, worktreeDot(backOnly, emptySet()).status)
    }

    @Test
    fun 裏の作業が動いているセッションは作業中に見える_休止していなければ() {
        fun s(hibernation: Hibernation? = null) = session("s", status = SessionStatus.Idle, background = listOf(BackgroundTask("t", BackgroundTaskKind.Shell, "t")), hibernation = hibernation)
        val asleep = s(Hibernation.Hibernated)
        assertEquals(DotStatus.Busy, sessionDotStatus(s()))
        assertEquals(DotStatus.Idle, sessionDotStatus(asleep))
        assertEquals(SessionStatus.Idle, shownStatus(asleep))
        assertEquals(SessionStatus.Idle, worktreeStatus(machine("m1", listOf(asleep)), listOf(asleep)))
    }

    // ここから下は、Web にテストの無い関数の確かめ。

    @Test
    fun 押した_worktree_で開くのは最後に開いたセッション_無ければ最後に使ったもの() {
        val w = worktreesByLastUse(
            listOf(
                machine(
                    "mac",
                    listOf(
                        session("a", worktree = app, startedAt = 1, lastActivityAt = 50),
                        session("b", worktree = app, startedAt = 2, lastActivityAt = 90),
                        session("c", worktree = app, startedAt = 3, lastActivityAt = 90),
                    ),
                ),
            ),
        ).single()
        // 最後に使った時刻が同じなら、始めた順で先のもの。
        assertEquals("b", sessionToOpen(w, emptyMap())?.sessionId)
        val opened = rememberOpened(emptyMap(), w.id, "a")
        assertEquals("a", sessionToOpen(w, opened)?.sessionId)
        // 最後に開いたセッションがもう無ければ、最後に使ったもの。
        assertEquals("b", sessionToOpen(w, rememberOpened(opened, w.id, "gone"))?.sessionId)
        assertNull(sessionToOpen(worktreesByLastUse(listOf(machine("mac")), listOf(remembered("mac", "/x", "x", false))).single(), opened))
    }

    @Test
    fun ほかの所で始めたと分かっているセッションの通知は出さない() {
        val machines = listOf(machine("mac", listOf(session("own"), session("outside", managed = null))))
        assertTrue(notificationShown(note("mac", "own", false), machines))
        assertFalse(notificationShown(note("mac", "outside", false), machines))
        // 一覧に無いセッション（終わったもの）と、知らない working server のものは出す。
        assertTrue(notificationShown(note("mac", "ended", false), machines))
        assertTrue(notificationShown(note("pc", "outside", false), machines))
    }

    @Test
    fun 読んでいない通知のあるセッションは_working_server_ごとに分ける() {
        assertEquals(
            setOf(SessionKey("mac", "a"), SessionKey("pc", "a")),
            unreadSessions(listOf(note("mac", "a", false), note("pc", "a", false), note("mac", "b", true))),
        )
    }

    @Test
    fun 付けた名前は何の代わりかを_ブランチかフォルダーで言う() {
        val list = worktreesByLastUse(
            listOf(machine("mac", listOf(session("a", worktree = app), session("b", cwd = "/tmp/notes")), worktreeNames = mapOf("/src/app" to "#1", "/tmp/notes" to ""))),
        )
        assertEquals(listOf("#1" to "ブランチ main", "notes" to "フォルダー notes"), list.map { worktreeTitle(it) to worktreeOrigin(it) })
        // 空の名前は付けていないのと同じ。
        assertNull(list[1].name)
    }

    @Test
    fun 削除したタブのあとは次のタブ_無ければ前のタブ() {
        val app = worktree("/src/app", "/src/app", "main")
        val live = worktreesByLastUse(listOf(machine("mac", listOf(session("a", cwd = "/src/app", worktree = app, startedAt = 1), session("b", cwd = "/src/app", worktree = app, startedAt = 2))))).single()
        assertEquals("b", tabAfterRemoval(live, "a")?.sessionId)
        assertEquals("a", tabAfterRemoval(live, "b")?.sessionId)
        val one = worktreesByLastUse(listOf(machine("mac", listOf(session("a"))))).single()
        assertNull(tabAfterRemoval(one, "a"))
    }

    @Test
    fun セッションの削除は作業中か答えを待つ作業を止め_送るのを待つ入力を捨てる() {
        val task = BackgroundTask("t", BackgroundTaskKind.Shell, "tests")
        assertEquals(RemovalStops(true, 0), workRemovalStops(session("a", status = SessionStatus.Busy)))
        assertEquals(RemovalStops(true, 0), workRemovalStops(session("b", status = SessionStatus.Idle, background = listOf(task))))
        assertEquals(RemovalStops(true, 0), workRemovalStops(session("c", status = SessionStatus.Waiting)))
        assertEquals(RemovalStops(false, 2), workRemovalStops(session("d", status = SessionStatus.Idle, pendingInputs = 2)))
        assertEquals(RemovalStops(false, 0), workRemovalStops(session("e", status = SessionStatus.Idle, hibernation = Hibernation.Hibernated)))
        assertEquals(RemovalStops(false, 0), workRemovalStops(session("f", status = SessionStatus.Unknown)))
    }

    @Test
    fun 開いたセッションは_clear_の前の_id_に届いた通知も読んでいないものにする() {
        val machines = listOf(machine("mac", listOf(session("b", previousSessionIds = listOf("a")), session("c"))))
        val notes = listOf(
            note("mac", "a", false, id = "1"), note("mac", "b", false, id = "2"), note("mac", "b", true, id = "3"),
            note("mac", "c", false, id = "4"), note("ubuntu", "a", false, id = "5"),
        )
        assertEquals(listOf("1", "2"), unreadOfSession(notes, machines, "mac", "b").map { it.id })
        // まだ新しい id へ移っていない画面は、その id のもの。
        assertEquals(listOf("1"), unreadOfSession(notes, machines, "mac", "a").map { it.id })
    }

    @Test
    fun セッションの操作はオフラインと_0_9_より古い_gasho_daemon_では使えない() {
        assertTrue(daemonAtLeast(machine("m", daemonVersion = "0.9.0"), 0, 9))
        assertTrue(daemonAtLeast(machine("m", daemonVersion = "1.0.0"), 0, 9))
        assertFalse(daemonAtLeast(machine("m", daemonVersion = "0.8.12"), 0, 9))
        assertFalse(daemonAtLeast(machine("m"), 0, 9))
        assertNull(sessionActionsUnavailable(machine("m", name = "mac", daemonVersion = "0.10.1")))
        assertEquals("mac はオフラインです。", sessionActionsUnavailable(machine("m", name = "mac", connected = false, daemonVersion = "0.10.1")))
        assertEquals("mac の gasho-daemon を 0.9.0 以上に更新すると使えます。", sessionActionsUnavailable(machine("m", name = "mac", daemonVersion = "0.8.0")))
    }

    @Test
    fun 新しいセッションは既定のエージェントで始め_Codex_を使えない所では_Claude_Code() {
        fun codex(status: AgentStatus = AgentStatus.Available, canLaunch: Boolean? = true) =
            mapOf(AgentKind.Codex.value to AgentInfo(status = status, version = "0.170.0", canLaunch = canLaunch, operations = emptyList()))
        val withCodex = machine("m", name = "Linux", agents = codex())
        val claudeOnly = machine("m", name = "Linux")
        assertEquals(AgentKind.Codex, launchAgentFor(withCodex, AgentKind.Codex))
        assertEquals(AgentKind.Claude, launchAgentFor(withCodex, AgentKind.Claude))
        assertEquals(AgentKind.Claude, launchAgentFor(withCodex, null))
        assertEquals(AgentKind.Claude, launchAgentFor(machine("m", agents = codex(AgentStatus.LoginRequired)), AgentKind.Codex))
        assertEquals(AgentKind.Claude, launchAgentFor(claudeOnly, AgentKind.Codex))
        // gasho-daemon 0.30.0 は Codex を知らせるが、起動できない。
        val reports = machine("m", agents = codex(canLaunch = null))
        assertFalse(agentOffered(reports, AgentKind.Codex))
        assertFalse(choosesAgent(reports))
        assertFalse(showsAgents(listOf(reports)))
        // 印は、どこかで Codex を使えるようになったら出す。
        assertFalse(showsAgents(listOf(claudeOnly)))
        assertFalse(showsAgents(listOf(machine("m", agents = codex(AgentStatus.LoginRequired)))))
        assertTrue(showsAgents(listOf(claudeOnly, withCodex)))
        assertEquals("Linux で codex login を実行すると使えます。", agentProblem(machine("m", name = "Linux", agents = codex(AgentStatus.LoginRequired)), AgentKind.Codex))
    }

    @Test
    fun セッションができることはエージェントで決まり_知らせない_gasho_daemon_は_Claude_Code_を動かす() {
        val m = machine(
            "m",
            agents = mapOf(
                AgentKind.Claude.value to AgentInfo(status = AgentStatus.Available, operations = listOf(AgentOperation.Model, AgentOperation.Fork)),
                AgentKind.Codex.value to AgentInfo(status = AgentStatus.Available, version = "0.170.0", canLaunch = true, operations = emptyList()),
            ),
        )
        assertTrue(canDo(m, session("c"), AgentOperation.Fork))
        assertFalse(canDo(m, session("c"), AgentOperation.Files))
        assertFalse(canDo(m, session("x", agent = AgentKind.Codex), AgentOperation.Fork))
        assertTrue(canDo(machine("old"), session("c"), AgentOperation.Fork))
        assertFalse(canDo(machine("old"), session("x", agent = AgentKind.Codex), AgentOperation.Fork))
    }

    @Test
    fun Antigravity_は_Codex_と同じく_起動できると知らせた所で選べ_未ログインなら理由と直し方を出す() {
        fun agy(status: AgentStatus = AgentStatus.Available) =
            AgentKind.Antigravity.value to AgentInfo(status = status, version = "1.5.26", canLaunch = true, operations = listOf(AgentOperation.Effort))
        val codex = AgentKind.Codex.value to AgentInfo(status = AgentStatus.Available, version = "0.170.0", canLaunch = true, operations = emptyList())
        val both = machine("m", name = "Linux", agents = mapOf(codex, agy()))
        val agyOnly = machine("m", name = "Linux", agents = mapOf(agy()))
        val loggedOut = machine("m", name = "Linux", agents = mapOf(codex, agy(AgentStatus.LoginRequired)))
        val claudeOnly = machine("m", name = "Linux")

        assertEquals(listOf(AgentKind.Claude, AgentKind.Codex, AgentKind.Antigravity), offeredAgents(both))
        assertEquals(listOf(AgentKind.Claude, AgentKind.Antigravity), offeredAgents(agyOnly))
        assertEquals(listOf(AgentKind.Claude), offeredAgents(claudeOnly))
        assertTrue(choosesAgent(agyOnly))
        assertFalse(choosesAgent(claudeOnly))

        assertEquals(AgentKind.Antigravity, launchAgentFor(both, AgentKind.Antigravity))
        assertEquals(AgentKind.Antigravity, launchAgentFor(agyOnly, AgentKind.Antigravity))
        assertEquals(AgentKind.Claude, launchAgentFor(loggedOut, AgentKind.Antigravity))
        assertEquals(AgentKind.Codex, launchAgentFor(loggedOut, AgentKind.Codex))
        assertEquals(AgentKind.Claude, launchAgentFor(claudeOnly, AgentKind.Antigravity))
        // 知らないエージェントを既定にしていても、Claude Code で始める。
        assertEquals(AgentKind.Claude, launchAgentFor(both, AgentKind("future")))

        assertEquals("Linux で agy acp --login を実行すると使えます。", agentProblem(loggedOut, AgentKind.Antigravity))
        assertNull(agentProblem(loggedOut, AgentKind.Codex))
        assertEquals("Linux の Antigravity の状態を確かめられません。", agentProblem(machine("m", name = "Linux", agents = mapOf(agy(AgentStatus.Unknown))), AgentKind.Antigravity))
        assertEquals("agy acp --login", agentLoginCommand(AgentKind.Antigravity))
        assertEquals("Antigravity", agentName(AgentKind.Antigravity))
        assertEquals("Antigravity", agentSpeaker(AgentKind.Antigravity))

        // 印は、Antigravity だけを使える所でも出す。
        assertTrue(showsAgents(listOf(claudeOnly, agyOnly)))
        assertFalse(showsAgents(listOf(machine("m", agents = mapOf(agy(AgentStatus.LoginRequired))))))

        // Antigravity が持たない操作は出さない。
        assertFalse(canDo(both, session("x", agent = AgentKind.Antigravity), AgentOperation.Fork))
        assertTrue(canDo(both, session("x", agent = AgentKind.Antigravity), AgentOperation.Effort))
    }

    @Test
    fun agy_が見つからないと言うのは_Antigravity_を知る_gasho_daemon_だけ() {
        assertTrue(antigravityMissing(machine("m", daemonVersion = "1.23.2")))
        assertTrue(antigravityMissing(machine("m", daemonVersion = "1.30.0")))
        assertFalse(antigravityMissing(machine("m", daemonVersion = "1.23.1")))
        assertFalse(antigravityMissing(machine("m")))
        val agy = AgentKind.Antigravity.value to AgentInfo(status = AgentStatus.LoginRequired, canLaunch = true)
        assertFalse(antigravityMissing(machine("m", daemonVersion = "1.23.2", agents = mapOf(agy))))
    }
}
