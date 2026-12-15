// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.testing

import gasho.core.client.GashoServer
import gasho.core.protocol.AgentInfo
import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentStatus
import gasho.core.protocol.AskedOption
import gasho.core.protocol.AskedQuestion
import gasho.core.protocol.BackgroundTask
import gasho.core.protocol.BackgroundTaskKind
import gasho.core.protocol.CatalogPlugin
import gasho.core.protocol.ContextWindow
import gasho.core.protocol.DaemonUpdateInfo
import gasho.core.protocol.DeviceInfo
import gasho.core.protocol.DeviceKind
import gasho.core.protocol.DirEntry
import gasho.core.protocol.DirEntryKind
import gasho.core.protocol.DirListing
import gasho.core.protocol.EffortLevel
import gasho.core.protocol.FileContent
import gasho.core.protocol.FolderRepo
import gasho.core.protocol.GashoNotification
import gasho.core.protocol.GitBranch
import gasho.core.protocol.GitCommit
import gasho.core.protocol.GitGraph
import gasho.core.protocol.GitHubRepo
import gasho.core.protocol.GitRef
import gasho.core.protocol.GitRefKind
import gasho.core.protocol.Hibernation
import gasho.core.protocol.HubToClient
import gasho.core.protocol.HubUpdateInfo
import gasho.core.protocol.InputFeature
import gasho.core.protocol.LatestVersions
import gasho.core.protocol.MachineHookEvent
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.MachineMemory
import gasho.core.protocol.MachineUsage
import gasho.core.protocol.ModelOption
import gasho.core.protocol.NotificationKind
import gasho.core.protocol.PastConversation
import gasho.core.protocol.PermissionRequestInfo
import gasho.core.protocol.PlanLimits
import gasho.core.protocol.PlanUsage
import gasho.core.protocol.PlanUsageWindow
import gasho.core.protocol.PluginCatalog
import gasho.core.protocol.PluginGenre
import gasho.core.protocol.PushInfo
import gasho.core.protocol.RcMode
import gasho.core.protocol.RegisteredRepo
import gasho.core.protocol.RepoWorktree
import gasho.core.protocol.ServerInfo
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionModel
import gasho.core.protocol.SessionStatus
import gasho.core.protocol.SessionWorktree
import gasho.core.protocol.SkillInfo
import gasho.core.protocol.TokenDay
import gasho.core.protocol.TokenUsage
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.UsageWindow
import gasho.core.state.AppState
import gasho.core.state.Auth
import gasho.core.state.DirState
import gasho.core.state.FileKey
import gasho.core.state.FileState
import gasho.core.state.GraphKey
import gasho.core.state.GraphState
import gasho.core.state.SessionKey
import gasho.core.state.TranscriptState
import kotlin.math.floor
import kotlin.math.sin

/**
 * Web の見本の画像を撮ったときのデータ（`tools/web-shots/world.ts`）を、アプリの状態（[AppState]）で作る。
 *
 * Web の見本は、world.ts のデータを、Gasho.Web の E2E の偽の gasho-daemon（`e2e/harness/fake-daemon.ts`）から本物の
 * gasho-hub（Gasho.Web の E2E の `PINNED_VERSIONS` の 0.28.1）に送り、Web に出して撮った。ここでは、gasho-hub が
 * それを Web に送ったあとに Web が持っていた状態（Web の `lib/store.ts` の `State`）と同じものを作る。gasho-hub が
 * 手を入れるところ（hook から通知を作る、working server の能力を受け取ったとおりに載せる、オフラインになった
 * working server を残す、最新の版を調べる、gasho-hub 自身の情報）は、gasho-hub 0.28.1 と同じ決まりで作る。
 *
 * 時刻は、受け取った `now` を world.ts の `NOW` として、そこからの差をそのまま使う。gasho-hub が自分の時計で付けた時刻
 * （working server の `lastSeen`、最新の版を調べた時刻など）と、偽の gasho-daemon が `Date.now()` で付けた時刻
 * （`fakeSession` の既定の `startedAt`・`lastActivityAt`、プランの使用量の `at`）も `now` にする。
 *
 * 撮った組み合わせ（`tools/web-shots/shots.spec.ts`）は [appState] の引数で選ぶ。
 */
object SampleWorld {
    /** world.ts の `REPO`。 */
    const val REPO: String = "/Users/me/work/gasho-app"

    /** world.ts の `longLine`（長い名前のセッションの名前）。 */
    const val LONG_NAME: String = "とても長い名前のセッションでスマホの幅に入りきらないときにどう省略されるかを確かめるための名前"

    /** セッションの id（world.ts の `IDS`）。 */
    object Ids {
        const val BUSY: String = "11111111-1111-4111-8111-111111111111"
        const val WAITING: String = "22222222-2222-4222-8222-222222222222"
        const val IDLE: String = "33333333-3333-4333-8333-333333333333"
        const val HIBERNATED: String = "44444444-4444-4444-8444-444444444444"
        const val QUESTION: String = "55555555-5555-4555-8555-555555555555"
        const val PLAN: String = "66666666-6666-4666-8666-666666666666"
        const val OUTSIDE: String = "77777777-7777-4777-8777-777777777777"
        const val LONG: String = "88888888-8888-4888-8888-888888888888"
        const val EMPTY: String = "99999999-9999-4999-8999-999999999999"
        const val OFFLINE: String = "aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa"
    }

    // gasho-hub は、登録した端末と working server に、そのたびに UUID を付ける。見本では決めた値にする。

    /** working server「mac-studio」（world.ts の `macStudio`）の id。 */
    const val MAC_STUDIO: String = "d0000000-0000-4000-8000-000000000001"

    /** working server「ubuntu-gpu」（world.ts の `offlineServer`）の id。 */
    const val UBUNTU_GPU: String = "d0000000-0000-4000-8000-000000000002"

    /** この端末の id（Gasho.Web の E2E が登録したブラウザー「e2e-browser」、`GashoHub.browserCookie`）。 */
    const val BROWSER: String = "b0000000-0000-4000-8000-000000000001"

    /** 撮ったときの gasho-hub の版（Gasho.Web の E2E の `PINNED_VERSIONS.hub`）。 */
    const val HUB_VERSION: String = "0.28.1"

    /** 撮ったときの gasho-daemon の版（`PINNED_VERSIONS.daemon`）。偽の gasho-daemon は、版を言わなければこれを言う。 */
    const val DAEMON_VERSION: String = "0.41.0"

    /** 「更新がある」見本で、npm が最新と答えた gasho-daemon の版（shots.spec.ts の `npmLatestAnswer`）。 */
    const val LATEST_DAEMON: String = "0.42.0"

    /** 「更新がある」見本で、npm が最新と答えた gasho-hub の版。 */
    const val LATEST_HUB: String = "0.29.0"

    /** gasho-hub 0.28.1 のプラグインの API の版（`PLUGIN_API`）。カタログの見本のプラグインも、この版で書かれている。 */
    const val PLUGIN_API: String = "1.21"

    /** 「会話を読み込み中とエラー」（30-session-error）で、偽の gasho-daemon が返したエラー。 */
    const val TRANSCRIPT_ERROR: String = "会話を読めませんでした（ファイルがありません）。"

    /** Web が会話を 1 度に頼む数（Web の `lib/store.ts` の `PAGE_SIZE`）。 */
    private const val PAGE_SIZE = 80

    /**
     * 登録した Gasho サーバー（[AppState.hub]）。Web は自分を配った Gasho サーバー（`http://127.0.0.1:<空いたポート>`）に
     * つないだので、持たない。見本では [FakeHub] の既定と同じにする。
     */
    val HUB: GashoServer = GashoServer.parse("http://hub.test:7740")!!

    private val GASHO_APP = GitHubRepo(owner = "4rtofl", name = "gasho-app", url = "https://github.com/4rtofl/gasho-app")

    /**
     * 撮った見本の状態。gasho-hub が最初に送る `snapshot`（[snapshot]）に、画面が頼んで届いたものを足してある。
     *
     * - 日ごとのトークン（ホームの画面が `token.days.get` で頼む）
     * - mac-studio のプランの使用量（セッションの下の欄が `usage.get` で頼む）
     * - mac-studio のセッションの会話（セッションの画面が `transcript.get` で頼む。オフラインの working server のものは頼まない）
     * - 作業中のセッション（[Ids.BUSY]）のブランチのグラフ・フォルダー（`""` と `src`）・ファイル（`README.md`・
     *   `src/login.tsx`・`logo.png`）（パネルが頼む）
     *
     * Web では、開いた画面の分しか頼んでいないが、それぞれを使うのはその画面だけなので、どの見本でも全部入れておく。
     *
     * @param offline world.ts の `offlineServer(hub)` も（2 台目の working server「ubuntu-gpu」が、登録したあとオフラインに
     *   なった）。shots.spec.ts の「セッションと通知がある」「ドロワー（サイドバー）」「オフラインの working server」「端末」。
     * @param updates 「更新がある」（npm が最新と答えたのが gasho-daemon [LATEST_DAEMON]・gasho-hub [LATEST_HUB]）。
     * @param catalog 「カタログ」（GashoPlugins のカタログに、2 つのジャンルと 3 つのプラグイン）。
     * @param connected false なら、Gasho サーバーとの接続が切れたあと（「再接続中…」）。ほかは切れる前のまま残る。
     * @param readSessions 開いたセッションの id。Web は、開いたセッションの通知を既読にする（Web の `useReadWhileOpen`）。
     * @param hub [AppState.hub]。
     */
    fun appState(
        now: Long,
        offline: Boolean = false,
        updates: Boolean = false,
        catalog: Boolean = false,
        connected: Boolean = true,
        readSessions: Set<String> = emptySet(),
        hub: GashoServer? = HUB,
        transcriptsFrom: Int = 0,
    ): AppState = AppState(
        auth = Auth.Registered,
        me = me(now),
        hub = hub,
        connected = connected,
        machines = machines(now, offline),
        memory = mapOf(MAC_STUDIO to MEMORY),
        usage = mapOf(MAC_STUDIO to MachineUsage(usage = planUsage(now))),
        tokenDays = mapOf(MAC_STUDIO to tokenDays(now)),
        tokenDaysReported = true,
        notifications = notifications(now).map { if (it.sessionId in readSessions) it.copy(read = true) else it },
        events = events(now),
        operations = emptyList(),
        transcripts = transcriptsOfMac(now, transcriptsFrom).entries.associate { (sessionId, entries) ->
            val page = entries.takeLast(PAGE_SIZE)
            SessionKey(MAC_STUDIO, sessionId) to TranscriptState(entries = page, start = entries.size - page.size, total = entries.size)
        },
        graphs = mapOf(GraphKey(MAC_STUDIO, Ids.BUSY) to GraphState(graph = graph(now), at = now)),
        dirs = listOf("", "src").associate { FileKey(MAC_STUDIO, Ids.BUSY, it) to DirState(dir = dir(now, it), at = now) },
        files = listOf("README.md", "src/login.tsx", "logo.png").associate { FileKey(MAC_STUDIO, Ids.BUSY, it) to FileState(file = file(now, it), at = now) },
        plugins = emptyList(),
        catalog = catalog(now, catalog),
        latest = latest(now, updates),
        synced = true,
        server = server(),
        push = push(),
    )

    /**
     * working server が 1 台も無い見本（shots.spec.ts の「working server が無い」「ドロワー（空）」）。ホームの画面が
     * 日ごとのトークンを頼んだ答えは、空で、知らせた working server も無い（`reported` が false）。
     */
    fun empty(now: Long, hub: GashoServer? = HUB): AppState = AppState(
        auth = Auth.Registered,
        me = me(now),
        hub = hub,
        connected = true,
        tokenDays = emptyMap(),
        tokenDaysReported = false,
        catalog = catalog(now, false),
        latest = latest(now, false),
        synced = true,
        server = server(),
        push = push(),
    )

    /**
     * Web がつないだときに gasho-hub が送った `snapshot`（gasho-hub の `Hub.onClientConnect`）。プランの使用量は、
     * まだ誰も頼んでいないので空。引数は [appState] と同じ。
     */
    fun snapshot(now: Long, offline: Boolean = false, updates: Boolean = false, catalog: Boolean = false): HubToClient.Snapshot =
        HubToClient.Snapshot(
            machines = machines(now, offline),
            notifications = notifications(now),
            events = events(now),
            operations = emptyList(),
            plugins = emptyList(),
            catalog = catalog(now, catalog),
            pluginEvents = emptyList(),
            latest = latest(now, updates),
            server = server(),
            push = push(),
            heartbeat = true,
            memory = mapOf(MAC_STUDIO to MEMORY),
            usage = emptyMap(),
        )

    /** gasho-hub が working server を載せる順（つないだ順）。 */
    fun machines(now: Long, offline: Boolean = false): List<MachineInfo> = listOfNotNull(macStudio(now), if (offline) ubuntuGpu(now) else null)

    /**
     * mac-studio（world.ts の `macStudio`）。gasho-hub は、gasho-daemon が送った能力（`capabilities`）・リポジトリ
     * （`repos`）・セッション（`sessions`）を、受け取ったとおりに載せる（gasho-hub の `Hub.onDaemonMessage`）。能力は、
     * 偽の gasho-daemon の既定（`FakeDaemon` の constructor）に world.ts のものを重ねたもの。
     */
    fun macStudio(now: Long): MachineInfo = MachineInfo(
        id = MAC_STUDIO,
        name = "mac-studio",
        connected = true,
        lastSeen = now,
        daemonVersion = DAEMON_VERSION,
        sessions = sessionsOfMac(now),
        canLaunch = true,
        folders = listOf(REPO, "/Users/me/notes", "/Users/me/work"),
        folderRepos = listOf(FolderRepo(path = REPO, worktreeCount = 8)),
        models = listOf(
            ModelOption(SessionModel.Default, "Opus 5.5"),
            ModelOption(SessionModel.Opus, "Opus 5.5"),
            ModelOption(SessionModel.Fable, "Fable 5.2"),
            ModelOption(SessionModel.Sonnet, "Sonnet 5.5"),
            ModelOption(SessionModel.Haiku, "Haiku 5.5"),
        ),
        claudeSubscriptionType = "max",
        features = FAKE_DAEMON_FEATURES,
        canResume = true,
        canEnd = true,
        canRemoveWorktree = true,
        canListSkills = true,
        canReadUsage = true,
        agents = mapOf(
            AgentKind.Claude.value to AgentInfo(status = AgentStatus.Available, version = "3.4.1", canLaunch = true),
            AgentKind.Codex.value to AgentInfo(status = AgentStatus.Available, version = "0.9.0", canLaunch = true),
        ),
        // world.ts は { canUpdate: true, installed: [] }。gasho-hub は空の installed を載せない（updateInfoOf）。
        update = DaemonUpdateInfo(canUpdate = true),
        repos = listOf(
            RegisteredRepo(
                path = REPO,
                github = GASHO_APP,
                worktrees = listOf(
                    RepoWorktree(REPO, "main"),
                    RepoWorktree("$REPO-issue-42", "feat/42-login-error"),
                    RepoWorktree("$REPO-issue-51", "feat/51-notify"),
                    RepoWorktree("$REPO-issue-60", "feat/60-settings"),
                    RepoWorktree("$REPO-issue-38", "fix/38-sort-order"),
                    RepoWorktree("$REPO-spike", "spike/api"),
                    RepoWorktree("$REPO-issue-77", "feat/77-a-very-long-branch-name-that-does-not-fit-on-a-phone"),
                    RepoWorktree("$REPO-issue-80", "feat/80-no-session-yet"),
                ),
            ),
        ),
    )

    /**
     * ubuntu-gpu（world.ts の `offlineServer`）。偽の gasho-daemon の既定の能力・空のリポジトリ・1 つのセッションを送ってから
     * 切れた。gasho-hub は、切れた working server を `connected: false` にして、セッションも能力も残す（`Hub.onDaemonClose`）。
     * メモリは忘れる（送ってもいない）。
     */
    fun ubuntuGpu(now: Long): MachineInfo = MachineInfo(
        id = UBUNTU_GPU,
        name = "ubuntu-gpu",
        connected = false,
        lastSeen = now,
        daemonVersion = "0.40.2",
        sessions = listOf(
            fakeSession(now, Ids.OFFLINE, "/home/me/ml").copy(
                name = "学習のスクリプトを直す",
                worktree = SessionWorktree(path = "/home/me/ml", repo = "/home/me/ml", branch = "main"),
                gitBranch = "main",
            ),
        ),
        canLaunch = true,
        folders = emptyList(),
        features = FAKE_DAEMON_FEATURES,
        canResume = true,
        canEnd = true,
        canRemoveWorktree = true,
        canListSkills = true,
        repos = emptyList(),
    )

    /** mac-studio のセッション（world.ts の `sessionsOfMac`）。9 件のうち、terminal で起動した 1 件は Gasho が始めたものではない。 */
    fun sessionsOfMac(now: Long): List<SessionInfo> {
        fun wt(branch: String, dir: String) = SessionWorktree(path = "$REPO$dir", repo = REPO, branch = branch)
        return listOf(
            fakeSession(now, Ids.BUSY, "$REPO-issue-42").copy(
                name = "#42 ログイン画面のエラー表示",
                status = SessionStatus.Busy,
                worktree = wt("feat/42-login-error", "-issue-42"),
                gitBranch = "feat/42-login-error",
                github = GASHO_APP,
                model = "Opus 5.5",
                effort = EffortLevel.High,
                tokens = TokenUsage(input = 18_200, output = 42_100, cacheWrite = 120_000, cacheRead = 2_400_000),
                context = ContextWindow(used = 76_000, size = 200_000, percent = 38, at = now - MINUTE),
                limits = PlanLimits(
                    fiveHour = UsageWindow(percent = 42.0, resetsAt = now + 2 * HOUR),
                    sevenDay = UsageWindow(percent = 63.0, resetsAt = now + 3 * DAY),
                    at = now - MINUTE,
                ),
                background = listOf(
                    BackgroundTask(id = "bg1", kind = BackgroundTaskKind.Shell, title = "開発サーバー", command = "npm run dev", startedAt = now - 25 * MINUTE),
                ),
                lastActivityAt = now - 20_000,
                startedAt = now - 2 * HOUR,
            ),
            fakeSession(now, Ids.WAITING, REPO).copy(
                name = "README を英語でも書く",
                status = SessionStatus.Waiting,
                waitingFor = "permission",
                worktree = wt("main", ""),
                gitBranch = "main",
                model = "Sonnet 5.5",
                permissionRequests = listOf(
                    PermissionRequestInfo(
                        id = "perm-1",
                        toolName = "Bash",
                        input = prettyJson(listOf("command" to "git push origin main", "description" to "main に push する")),
                        summary = "git push origin main",
                        at = now - 3 * MINUTE,
                        always = "Bash(git push:*)",
                    ),
                ),
                lastActivityAt = now - 3 * MINUTE,
                startedAt = now - 5 * HOUR,
            ),
            fakeSession(now, Ids.QUESTION, "$REPO-issue-51").copy(
                name = "#51 通知の設定",
                status = SessionStatus.Waiting,
                worktree = wt("feat/51-notify", "-issue-51"),
                gitBranch = "feat/51-notify",
                permissionRequests = listOf(
                    PermissionRequestInfo(
                        id = "perm-q",
                        toolName = "AskUserQuestion",
                        input = "{}",
                        summary = "通知の出し方",
                        at = now - 8 * MINUTE,
                        questions = listOf(
                            AskedQuestion(
                                question = "通知は、どのときに出しますか？",
                                header = "通知",
                                options = listOf(
                                    AskedOption(label = "応答が終わったとき（推奨）", description = "Claude の応答が終わるたびに出す"),
                                    AskedOption(label = "確認が要るときだけ", description = "権限の確認と質問のときだけ出す"),
                                    AskedOption(label = "出さない", description = "画面を開いたときに見る"),
                                ),
                            ),
                        ),
                    ),
                ),
                lastActivityAt = now - 8 * MINUTE,
                startedAt = now - 3 * HOUR,
            ),
            fakeSession(now, Ids.PLAN, "$REPO-issue-60").copy(
                name = "#60 設定の画面を分ける",
                status = SessionStatus.Waiting,
                worktree = wt("feat/60-settings", "-issue-60"),
                gitBranch = "feat/60-settings",
                permissionRequests = listOf(
                    PermissionRequestInfo(
                        id = "perm-plan",
                        toolName = "ExitPlanMode",
                        input = "{}",
                        summary = "設定の画面を 3 つに分ける",
                        at = now - 12 * MINUTE,
                        plan = "## 計画\n\n1. `settings.tsx` を、表示・通知・アカウントの 3 つに分ける\n2. それぞれのテストを足す\n" +
                            "3. 古い画面へのリンクを新しい画面へ移す\n\n変更するファイル: `src/settings.tsx`、`src/routes.ts`",
                    ),
                ),
                lastActivityAt = now - 12 * MINUTE,
                startedAt = now - 4 * HOUR,
            ),
            fakeSession(now, Ids.IDLE, "$REPO-issue-38").copy(
                name = "#38 一覧の並べ順",
                worktree = wt("fix/38-sort-order", "-issue-38"),
                gitBranch = "fix/38-sort-order",
                pendingInputs = 1,
                lastActivityAt = now - 45 * MINUTE,
                startedAt = now - 6 * HOUR,
            ),
            fakeSession(now, Ids.HIBERNATED, "$REPO-spike").copy(
                name = "API の設計の相談",
                hibernation = Hibernation.Hibernated,
                worktree = wt("spike/api", "-spike"),
                gitBranch = "spike/api",
                lastActivityAt = now - 26 * HOUR,
                startedAt = now - 30 * HOUR,
            ),
            fakeSession(now, Ids.LONG, "$REPO-issue-77").copy(
                name = LONG_NAME,
                worktree = wt("feat/77-a-very-long-branch-name-that-does-not-fit-on-a-phone", "-issue-77"),
                gitBranch = "feat/77-a-very-long-branch-name-that-does-not-fit-on-a-phone",
                lastActivityAt = now - 3 * HOUR,
            ),
            fakeSession(now, Ids.EMPTY, "/Users/me/notes").copy(
                name = "notes-gasho",
                lastActivityAt = now - 4 * HOUR,
            ),
            fakeSession(now, Ids.OUTSIDE, "/Users/me/work/other").copy(
                name = "terminal で起動した会話",
                status = SessionStatus.Busy,
                managed = false,
                lastActivityAt = now - 5 * MINUTE,
            ),
        )
    }

    /**
     * mac-studio の gasho-daemon が送った hook（world.ts の `macStudio` の終わりの 3 つ）を、gasho-hub が記録した event。
     * gasho-hub は、新しいものから 200 件を読み、古い順に並べて送る（`Store.recentEvents`）。
     */
    fun events(now: Long): List<MachineHookEvent> = hooks(now).sortedBy { it.at }

    /**
     * gasho-hub が hook から作った通知（`notify.ts` の `notificationFor`）。新しい順（`Store.recentNotifications`）。
     * どれもまだ読んでいない。
     */
    fun notifications(now: Long): List<GashoNotification> {
        val sessions = sessionsOfMac(now)
        return hooks(now).mapIndexedNotNull { i, event ->
            val session = sessions.find { it.sessionId == event.sessionId }
            // Gasho が始めたのではないと分かっているセッションには、通知を出さない（Hub.onDaemonMessage の hook）。
            if (session != null && session.managed != true) null else notificationOf("c0000000-0000-4000-8000-00000000000${i + 1}", event, session)
        }.sortedByDescending { it.at }
    }

    /** 送った順の hook。 */
    private fun hooks(now: Long): List<MachineHookEvent> = listOf(
        MachineHookEvent(sessionId = Ids.IDLE, event = "Stop", at = now - 45 * MINUTE, summary = "新しい順に並べるように直しました。", machine = MAC_STUDIO),
        MachineHookEvent(
            sessionId = Ids.WAITING,
            event = "Notification",
            notificationType = "permission_prompt",
            at = now - 3 * MINUTE,
            summary = "git push origin main",
            machine = MAC_STUDIO,
        ),
        MachineHookEvent(sessionId = Ids.LONG, event = "StopFailure", at = now - 3 * HOUR, summary = "API Error: 529 Overloaded", machine = MAC_STUDIO),
    )

    /**
     * hook から通知を作る（gasho-hub の `notify.ts` の `notificationFor`）。名前はセッションの `title`・`name`・フォルダーの名前・
     * id の先頭 8 文字の順に選ぶ（`sessionLabel`）。見本の hook には、プラグインが言うこと（`notification`）は無い。
     * 同じことを繰り返す通知を落とす決まり（`NotificationGate`）には、見本の 3 つはどれも掛からない。
     */
    private fun notificationOf(id: String, event: MachineHookEvent, session: SessionInfo?): GashoNotification? {
        val label = session?.title?.ifEmpty { null }
            ?: session?.name?.ifEmpty { null }
            ?: session?.cwd?.ifEmpty { null }?.let { cwd -> cwd.split('/').lastOrNull { it.isNotEmpty() } ?: cwd }
            ?: event.sessionId.take(8)
        fun made(kind: NotificationKind, title: String, body: String?) = GashoNotification(
            id = id,
            machine = event.machine,
            sessionId = event.sessionId,
            at = event.at,
            kind = kind,
            title = title,
            body = body?.ifEmpty { null },
            read = false,
        )
        return when {
            event.event == "Stop" -> made(NotificationKind.Done, "$label の応答が終わりました", event.summary)
            event.event == "StopFailure" -> made(NotificationKind.Error, "$label がエラーで止まりました", event.summary)
            event.event == "Notification" && event.notificationType == "permission_prompt" -> {
                // 質問と計画も「権限が要る」と言うので、待っている確認の種類で分ける。
                val request = session?.permissionRequests?.lastOrNull()
                when {
                    request != null && request.toolName == "AskUserQuestion" ->
                        made(NotificationKind.Permission, "$label が質問しています", request.summary.takeIf { request.questions != null })
                    request != null && request.toolName == "ExitPlanMode" ->
                        made(NotificationKind.Permission, "$label が計画の承認を待っています", request.summary.takeIf { request.plan != null })
                    else -> made(NotificationKind.Permission, "$label が権限の確認を待っています", event.summary)
                }
            }
            event.event == "Notification" && event.notificationType == "idle_prompt" -> made(NotificationKind.Idle, "$label が入力を待っています", event.summary)
            else -> null
        }
    }

    /** mac-studio が送ったメモリ（64 GiB のうち 41 GiB）。 */
    val MEMORY: MachineMemory = MachineMemory(total = 64L shl 30, used = 41L shl 30)

    /**
     * mac-studio が送った日ごとのトークン（world.ts の `tokenDays`）。[now] の 120 日前から当日までの日本時間の日のうち、
     * 番号が 5 で割り切れる日（当日を含む）は 0 なので無い。gasho-hub は 370 日より前の日を捨て、日の順に送る。
     */
    fun tokenDays(now: Long): List<TokenDay> = (120 downTo 0).mapNotNull { i ->
        val tokens = jsRound((sin(i / 5.0) + 1.2) * 400_000 * (if ((i * 7919) % 5 == 0) 0 else 1))
        if (tokens > 0) TokenDay(day = jstDay(now - i * DAY), tokens = tokens) else null
    }

    /** mac-studio が `usage.get` に答えたプランの使用量（world.ts の `macStudio` の `usage.get`）。 */
    fun planUsage(now: Long): PlanUsage = PlanUsage(
        at = now,
        available = true,
        fiveHour = PlanUsageWindow(percent = 42.0, resetsAt = now + 2 * HOUR),
        sevenDay = PlanUsageWindow(percent = 63.0, resetsAt = now + 3 * DAY),
        sevenDaySonnet = PlanUsageWindow(percent = 12.0, resetsAt = now + 3 * DAY),
        models = listOf(PlanUsage.ModelUsageWindow(percent = 30.0, resetsAt = now + 3 * DAY, name = "Fable")),
    )

    /**
     * mac-studio のセッションの会話を、セッションの id ごとに（world.ts の `transcriptsOfMac`）。発言の番号は [from] の次から
     * （world.ts で、同じ worker の前のテストが作った発言の数）。
     */
    fun transcriptsOfMac(now: Long, from: Int = 0): Map<String, List<TranscriptEntry>> = SampleTranscripts(now, from).transcriptsOfMac()

    /** 作業中のセッションのブランチのグラフ（world.ts の `graph`）。どのセッションに頼まれても、これを返した。 */
    fun graph(now: Long): GitGraph {
        fun hash(h: String) = h.padEnd(40, '0')
        fun commit(h: String, parents: List<String>, subject: String, at: Long, refs: List<GitRef> = emptyList()) =
            GitCommit(hash = hash(h), parents = parents.map(::hash), subject = subject, author = "me", at = at, refs = refs)
        return GitGraph(
            root = "$REPO-issue-42",
            head = "feat/42-login-error",
            headHash = hash("a1"),
            branches = listOf(
                GitBranch(name = "feat/42-login-error", remote = false, hash = hash("a1"), upstream = "origin/feat/42-login-error", ahead = 2, behind = 0),
                GitBranch(name = "main", remote = false, hash = hash("b1"), upstream = "origin/main", ahead = 0, behind = 1),
                GitBranch(name = "origin/main", remote = true, hash = hash("b2")),
            ),
            commits = listOf(
                commit("a1", listOf("a2"), "ログイン画面のエラーを出す", now - 10 * MINUTE, listOf(GitRef("feat/42-login-error", GitRefKind.Local))),
                commit("a2", listOf("b1"), "ログインのテストを足す", now - 40 * MINUTE),
                commit("b2", listOf("b1"), "README を直す", now - 2 * HOUR, listOf(GitRef("origin/main", GitRefKind.Remote))),
                commit("b1", listOf("b0"), "一覧を新しい順に並べる", now - 5 * HOUR, listOf(GitRef("main", GitRefKind.Local), GitRef("v0.3.0", GitRefKind.Tag))),
                commit("b0", emptyList(), "最初の commit", now - 48 * HOUR),
            ),
            truncated = false,
            changes = GitGraph.Changes(staged = 1, unstaged = 2, untracked = 1),
            github = GASHO_APP,
        )
    }

    /** セッションのフォルダーの中身（world.ts の `dir.get`）。[path] が `""` ならフォルダーそのもの、ほかは `src` の中身。 */
    fun dir(now: Long, path: String): DirListing {
        val entries = if (path == "") {
            listOf(
                DirEntry(name = "src", kind = DirEntryKind.Dir),
                DirEntry(name = "test", kind = DirEntryKind.Dir),
                DirEntry(name = "README.md", kind = DirEntryKind.File, size = 2_340, mtime = now - 2 * HOUR),
                DirEntry(name = "package.json", kind = DirEntryKind.File, size = 812, mtime = now - 26 * HOUR),
                DirEntry(name = "logo.png", kind = DirEntryKind.File, size = 18_000, mtime = now - 72 * HOUR),
                DirEntry(name = "node_modules", kind = DirEntryKind.Dir, link = true, outside = true),
            )
        } else {
            listOf(
                DirEntry(name = "login.tsx", kind = DirEntryKind.File, size = 4_100, mtime = now - 10 * MINUTE),
                DirEntry(name = "settings.tsx", kind = DirEntryKind.File, size = 9_800, mtime = now - 3 * HOUR),
            )
        }
        return DirListing(path = path, entries = entries, truncated = false)
    }

    /** セッションのフォルダーの中のファイル（world.ts の `file.get`）。`.png` は 1 ピクセルの画像、`README.md` は Markdown、ほかはログインの画面のコード。 */
    fun file(now: Long, path: String): FileContent {
        if (path.endsWith(".png")) {
            return FileContent(path = path, size = 18_000, mtime = now, image = FileContent.Image(mime = "image/png", data = PNG), writable = true)
        }
        val body = if (path == "README.md") README else LOGIN_TSX
        return FileContent(path = path, size = body.length.toLong(), mtime = now - HOUR, hash = "h", text = body, writable = true)
    }

    /** 「過去の会話」の答え（world.ts の `session.history`）。 */
    fun history(now: Long): List<PastConversation> = listOf(
        PastConversation(sessionId = "past-1", title = "ログインの API を決める", cwd = REPO, lastActivityAt = now - 2 * DAY),
        PastConversation(sessionId = "past-2", title = "CI が落ちる原因を調べる", cwd = REPO, lastActivityAt = now - 5 * DAY),
    )

    /** `/` の候補の答え（world.ts の `session.skills`）。 */
    fun skills(): List<SkillInfo> = listOf(
        SkillInfo(name = "review", description = "変更をレビューする"),
        SkillInfo(name = "issue-start", description = "Issue に着手する"),
        SkillInfo(name = "pr-draft", description = "PR の草案を作る"),
    )

    /** この端末（`GET /api/me` の答え）。 */
    fun me(now: Long): DeviceInfo = DeviceInfo(id = BROWSER, kind = DeviceKind.Browser, name = "e2e-browser", createdAt = now, current = true)

    /**
     * 端末の画面の一覧（`GET /api/devices` の答え）。登録した順に、この端末・mac-studio・（[offline] なら）ubuntu-gpu。
     * どれも、テストの初めに登録して、つないだときに最後に見た時刻が付いた。
     */
    fun devices(now: Long, offline: Boolean = false): List<DeviceInfo> = listOfNotNull(
        DeviceInfo(id = BROWSER, kind = DeviceKind.Browser, name = "e2e-browser", createdAt = now, lastSeenAt = now, current = true),
        DeviceInfo(id = MAC_STUDIO, kind = DeviceKind.Machine, name = "mac-studio", createdAt = now, lastSeenAt = now, current = false),
        if (offline) DeviceInfo(id = UBUNTU_GPU, kind = DeviceKind.Machine, name = "ubuntu-gpu", createdAt = now, lastSeenAt = now, current = false) else null,
    )

    /**
     * gasho-hub が起動したときに npm で調べた最新の版（gasho-hub の `latest.ts` の `LatestCheck`）。偽の npm は、既定では
     * 動かしている版（[DAEMON_VERSION]・[HUB_VERSION]）を答え、[updates] なら [LATEST_DAEMON]・[LATEST_HUB] を答えた。
     */
    fun latest(now: Long, updates: Boolean = false): LatestVersions = LatestVersions(
        daemon = if (updates) LATEST_DAEMON else DAEMON_VERSION,
        hub = if (updates) LATEST_HUB else HUB_VERSION,
        checkedAt = now,
    )

    /**
     * gasho-hub 自身（gasho-hub の `cli.ts` の `serverSource.info` と `Hub.serverInfo`）。E2E は、npm で入れたパッケージを
     * そのまま動かすので、Gasho からは更新できない（`self-update.ts` の `HubUpdater.info` の、パッケージで動かしているとき）。
     */
    fun server(): ServerInfo = ServerInfo(
        version = HUB_VERSION,
        pluginApi = PLUGIN_API,
        web = WEB_BUILD,
        update = HubUpdateInfo(
            canUpdate = false,
            reason = "Gasho から更新できるようにするには、Gasho サーバーのマシンでこのコマンドを一度実行してください。常駐の設定が、Gasho から更新できる形に変わります。",
            command = "npx @4rtofl/gasho-hub@latest service install",
        ),
        defaultAgent = AgentKind.Claude,
    )

    /**
     * GashoPlugins のカタログ（gasho-hub の `catalog.ts` が、起動したときに偽の gh から読んだもの）。既定では空。
     * [plugins] なら、shots.spec.ts の「カタログ」の 3 つ（`listedPlugin`。id の順）と 2 つのジャンル。
     */
    fun catalog(now: Long, plugins: Boolean = false): PluginCatalog = PluginCatalog(
        repo = "4rtofl/GashoPlugins",
        checkedAt = now,
        plugins = if (plugins) {
            listOf(
                listedPlugin("github", "GitHub", "Issue と PR をセッションの横に出します。", "workflow", "1.4.0", daemon = true),
                listedPlugin("kanban", "カンバン", "worktree を、自分の番と Claude の番に分けて並べます。", "workflow", "0.9.2"),
                listedPlugin("theme-sakura", "桜のテーマ", "画面の色を桜の色にします。", "view", "1.0.0"),
            )
        } else {
            emptyList()
        },
        genres = if (plugins) listOf(PluginGenre("workflow", "進め方"), PluginGenre("view", "表示")) else null,
    )

    /** カタログにだけ載っていて、リリースの無いプラグイン（Gasho.Web の E2E の `listedPlugin`）。 */
    private fun listedPlugin(id: String, name: String, description: String, genre: String, version: String, daemon: Boolean = false) = CatalogPlugin(
        id = id,
        name = name,
        version = version,
        description = description,
        genre = genre,
        api = PLUGIN_API,
        daemon = daemon,
        release = "$id-v$version",
        file = "$id-$version.tgz",
        sha256 = "0".repeat(64),
        size = 1,
    )

    /** Web Push（gasho-hub の `push.ts` の `PushSender.info`）。この端末は購読していない。 */
    fun push(): PushInfo = PushInfo(publicKey = PUSH_PUBLIC_KEY, subscriptions = emptyList())

    /**
     * Web の画面のビルド（`web/build.json`。Gasho.Web の `npm run web:build` が `local-<8 桁>` を付ける）。撮ったときの値は
     * 残っていないので、同じ形の値にする。Web は自分のビルドと違うときだけ出す。
     */
    private const val WEB_BUILD = "local-00000000"

    /** Web Push の公開鍵。gasho-hub が最初に起動したときに作るので、撮ったときの値は分からない。同じ長さ（P-256 の 65 バイトの base64url）にする。 */
    private val PUSH_PUBLIC_KEY = "B" + "A".repeat(86)

    /** 偽の gasho-daemon の既定の、入力と一緒にできること（`FakeDaemon` の constructor の `features`）。 */
    private val FAKE_DAEMON_FEATURES = listOf(InputFeature.Model, InputFeature.Effort, InputFeature.Ultracode, InputFeature.Files)

    private const val PNG = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg=="

    private const val README = "# Gasho App\n\nログイン画面と設定の画面を持つ、試しのアプリです。\n\n## 使い方\n\n```bash\nnpm install\nnpm run dev\n```\n\n- ログイン\n- 設定\n"

    private const val LOGIN_TSX = "import { useState } from \"react\";\n\nexport function Login() {\n" +
        "  const [error, setError] = useState<string>();\n  return <form>{error && <p className=\"error\">{error}</p>}</form>;\n}\n"

    /**
     * 偽の gasho-daemon が送るセッション（Gasho.Web の E2E の `fakeSession`）。Gasho から始めた、待っているセッションで、
     * 始めた時刻と最後に動いた時刻は、作ったとき（[now]）。
     */
    private fun fakeSession(now: Long, sessionId: String, cwd: String): SessionInfo = SessionInfo(
        sessionId = sessionId,
        cwd = cwd,
        status = SessionStatus.Idle,
        rcMode = RcMode.None,
        prLinks = emptyList(),
        managed = true,
        startedAt = now,
        lastActivityAt = now,
    )

    /** JavaScript の `Math.round`（`floor(x + 0.5)`）。 */
    private fun jsRound(x: Double): Long = floor(x + 0.5).toLong()
}
