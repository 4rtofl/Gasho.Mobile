<!--
SPDX-FileCopyrightText: 2026 4rtofl

SPDX-License-Identifier: MPL-2.0
-->

# 設計

Gasho.Mobile は、Gasho の Web の画面（4rtofl/Gasho.Web の `apps/web`）と同じ情報と操作を持つ、iOS・Android のアプリ。Kotlin Multiplatform と Compose Multiplatform で、画面も状態も共通のコードに書く。決めたことの理由は `docs/decisions.md`、画面の一覧と作る順番は `docs/screens.md`。

## モジュール

```
core/protocol       型と JSON の読み書き
core/client         gasho-hub との通信（REST・WebSocket・つなぎ直し・登録の保存）
core/state          アプリの状態、画面に出す値の計算、画面の移り方、端末の設定の保存
core/designsystem   色・文字・間隔・角の値と、共通の部品
core/ui             core/state の値を受けて描く、2 つ以上の機能で使う部品（状態の点・状態の札・今の時刻・セッションのタブの行）
core/testing        偽の hub（FakeHub）、テストの見本のデータ、画面のテストの道具（デスクトップだけ）
feature/<機能>       機能ごとの画面と、その画面に出す値の計算
app/shared          アプリの枠（上のバー・ドロワー・画面の切り替え・ダイアログ）と、全体のつなぎ合わせ
app/android         Android のアプリ
app/ios             iOS のアプリ（Xcode のプロジェクトは XcodeGen の project.yml から作る）
app/desktop         デスクトップ（JVM）で動かすための main。手元の確認と画面のテストに使い、配らない
integration         公開済みの gasho-hub・gasho-daemon を相手にするテスト（手元だけ）
build-logic         モジュールの共通の Gradle の設定（convention plugin）
tools/web-shots     Web の見本を撮るスクリプト（Gasho.Web の clone で流す）
tools/compare       アプリの画面の画像と Web の見本を横に並べた画像を作る
tools/lucide        Web と同じ lucide の絵を Kotlin にするスクリプト
tools/clap          ロゴの合掌の拍手の音を、Web の録音から作るスクリプト
```

モジュールは、中身を書く回に作る。空のモジュールを先に並べない。段 3 で `core/*`・`app/*`・`build-logic` と、回 1 の `feature/pair` を作った（`core/testing` には、まず画面のテストの道具を置いた）。段 4 で `core/testing` に `FakeHub` を足し、`integration` を作った。回 3 で、ホームとドロワーが同じ状態の点を描くので `core/ui` を作った。回 5 で `feature/session` を作り、セッションの画面と worktree の画面（回 8）の上に出すタブの行・「Gasho の外で…」の帯・削除を聞くダイアログを `core/ui` に置いた。回 6 で、入力欄の下書き・送信待ち・working server から読んだスキルを `core/state` の `composer` に置いた（`app/shared` の `AppGraph` が持ち、セッションの画面を離れても残す）。シェルの発言の読み方（`Shell.kt`）は、送るときにも使うので `feature/session` から `core/state` へ移した。回 7 で、セッションの名前の変更・フォークのダイアログと過去の会話の一覧を、タブの行と一緒に `core/ui` に置いた。セッションのメニューで選んだもののダイアログは、アプリの枠（`app/shared` の `AppFrame`）が出す（フォークで画面が変わっても残すため）。回 8 で `feature/worktree` と `feature/launch` を作った。新しいセッションの欄は、ホームの「新しいセッション」の下（`LaunchPanel`）と、始められなかったフォルダーのために開くダイアログ（`LaunchDialog`）に出す。`feature/home` は `feature/launch` に頼らないので、ホームは欄を開いているかだけを持ち、欄の中身は `app/shared` から受け取る（`HomeScreen` の `launchPanel`）。ダイアログは、セッションの画面と worktree の画面のタブの行の「＋」で Claude Code がフォルダーを信頼するか聞いたときに、アプリの枠が開く。「← ホーム」（`BackLink`）は、2 つの画面で使うので `feature/session` から `core/ui` へ移した。回 9 で `feature/repos` を作った。リポジトリの登録と clone のダイアログは、ドロワーの絞り込みのメニューと clone のボタンで、アプリの枠が開く（ドロワーを閉じても残すため）。clone して登録したあとに、絞り込みに新しいリポジトリを足す計算（`repoKeysAfterClone`）は、絞り込みを持つ `feature/sidebar` に置き、アプリの枠が呼ぶ。等幅の入力欄（`MonoTextField`）、ダイアログの題と説明と閉じるボタンの行（`DialogHeader`）は、新しいセッションの欄でも使うので `core/designsystem` に置いた。回 10 で `feature/files` と `feature/graph` を作った。パネルの枠（`SidePanel`。見出しは `PanelBar` を通してアプリの枠の上のバーに出す）、パネルのボタン（`PanelButton`）、リポジトリのタブ（`RepoTabs`）、問いのダイアログ（`ConfirmDialog`）、枠で囲んだ一覧（`BorderedList`）は、2 つのパネル（と回 12 のプラグインのパネル）で使うので `core/designsystem` に置いた。書きかけのファイル（`FileDrafts`）は、/clear のあとにセッションと一緒に移すので `core/state` の `files` に置き、`AppGraph` が持つ。パネルのセッションと、出すリポジトリを決める計算（`panelSession`・`panelRepo`）は `core/state` の `panel` に置いた。パネルごとの読み込みと保存は、アプリの枠の `Panels.kt` がつなぐ。回 11 で `feature/devices` を作った。行をカードにして並べる表（`DataTable`。Web の `components/ui/data-table.tsx`）と、文字を 1 つ聞くダイアログ（`PromptDialog`。Web の `prompt()`）は、ほかの部品と同じく画面に依らないので `core/designsystem` に置いた。「すべて更新」のボタンと確認のダイアログと、1 つずつ更新する処理（`UpdateAll`。Web の `components/update-all.tsx`）は、回 12 のプラグインの画面でも使うので `core/ui` に置いた。gasho-daemon と Gasho サーバーの更新の計算は `core/state` の `worktree`（`DaemonUpdate.kt`・`ServerUpdate.kt`）に足し、「すべて更新」が 1 台の更新が終わるのを待つ処理（`awaitDaemonUpdate`）は、Gasho サーバーから届く状態を読む `AppStore` に置いた。回 12 で `feature/settings` と `feature/plugins` を作った。端末の画面の囲んだ欄（`Section`）・小さい縁取りのボタン（`SmallButton`）・左と右を並べ、入らなければ右を下へ送る行（`WrapBetween`）は、設定とプラグインの画面でも使うので `feature/devices` から `core/designsystem` へ移した。設定の画面の版の欄に出すアプリの端末と版（`core/state` の `AppBuild`）は、端末ごとの入口（`AndroidAppGraph`・`MainViewController`・`DesktopAppGraph`）が `AppGraph` に渡す。設定の画面の会話の見本は、セッションの画面と同じ行で描くので、`app/shared` が `feature/session` の `TranscriptSample` を `SettingsScreen` に渡す。プラグインのページ・パネル・worktree の画面に出す文とボタン（`PluginNotice`・`PluginPanelNotice`）は `feature/plugins` に置き、アプリの枠が出す。worktree の画面は、プラグインの画面をタブの下の本文の代わりに受け取る（`WorktreeScreen` の `view`）。回 13 で `feature/gassho` を作った。ドロワーのロゴ（`feature/sidebar` の `Brand`）は押した時刻と 🙏 の場所を渡すだけにし、回数を数えて合掌の画面を出すのは、アプリの枠が `GasshoState` でつなぐ。拍手の音は、端末ごとの部品で鳴らす（`loadSound` の `expect`・`actual`）。4rtofl/Gasho.Epic#73 で、Claude が送ったファイルを共有シートに渡せるようにした。`/media/…` から一時フォルダーに取る処理（`downloadMedia`）は `core/client` に、押した所と取っている途中・渡せなかった理由（`SentFileShare`）は `feature/session` に、登録の Cookie を付けて取り、端末の共有シート（`rememberShareSheet` の `expect`・`actual`）に渡すつなぎは `app/shared` に置いた（`feature/session` は登録を持たないため）。`SentFileShare` は `GashoApp` が 1 つ作り、`LocalSentFileShare` で会話に渡す。

頼る向きは一方向にする。矢印の先に頼る。

```
feature/* ──▶ core/ui ──▶ core/state ──▶ core/client ──▶ core/protocol
    │             └──────▶ core/designsystem
    ├──────▶ core/state
    └──────▶ core/designsystem
app/shared ──▶ feature/*, core/*
core/testing ──▶ core/state, core/client, core/protocol, core/designsystem（テストからだけ使う）
```

- `feature/*` どうしは頼り合わない。別の機能の画面へ移るときは、`core/state` の `Route` を `Navigator` に渡す。
- 2 つ以上の機能で使う計算（worktree の並べ方、状態の点の色、セッションの名前、時刻や数の書き方）は `core/state` に置く。1 つの機能だけで使う計算（会話の発言のまとめ方、`/` の候補、ブランチのグラフの線の並べ方）は、その機能のモジュールに置く。
- 2 つ以上の機能で使う部品（ボタン、カード、札、状態の点、ダイアログ、メニュー、Markdown）は `core/designsystem` に置く。
- `core/designsystem` は `core/state` に頼らない。部品は値とラムダだけを受け取る。
- `core/state` の値（状態の点の見え方、セッションの状態、メモリの段階）を `core/designsystem` の色と部品にして描く部品は、2 つ以上の機能で使うなら `core/ui` に置く（Now in Android の `core:ui` と同じ役）。今の時刻（`LocalClock`・`LocalTimeZone` と、30 秒ごとに描き直す `rememberNow`）もここに置く。

### 機能のモジュール

| モジュール | 画面（Web のファイル） |
|---|---|
| `feature/pair` | 起動の表示と登録の画面（`App.tsx` の `Centered`、`views/pair.tsx`） |
| `feature/sidebar` | ドロワー（`App.tsx` の sections、`components/ui/sidebar.tsx`）、worktree とリポジトリの行のメニュー |
| `feature/home` | ホーム（`views/home.tsx`） |
| `feature/session` | セッションの画面（`views/session.tsx` と、会話・確認カード・入力欄・下の欄の部品） |
| `feature/worktree` | セッションの無い worktree の画面（`views/worktree.tsx`） |
| `feature/launch` | 新しいセッション（`views/launch.tsx`） |
| `feature/repos` | リポジトリの登録と clone（`components/repos-dialog.tsx`・`clone-repo-dialog.tsx`） |
| `feature/files` | ファイルのパネル（`views/files.tsx`） |
| `feature/graph` | ブランチのグラフのパネル（`views/graph.tsx`） |
| `feature/devices` | 端末の画面（`views/devices.tsx`、更新の欄） |
| `feature/settings` | 設定の画面（`views/settings.tsx`） |
| `feature/plugins` | プラグインの画面（`views/plugins.tsx`）、プラグインのページ・パネル・worktree の画面の代わりの文（`plugins/parts.tsx` の `Notice`） |
| `feature/gassho` | ロゴの合掌（`components/gassho.tsx`・`lib/gassho.ts`・`lib/clap.ts`） |

どの機能のモジュールも、同じ 3 つに分ける。

1. `<機能>UiState`: 画面に出す値だけを持つ data class。
2. `<機能>UiState` を作る関数: `AppState`・端末の設定・今の時刻を受け取って `UiState` を返す、副作用の無い関数。画面なしでテストする。
3. `<機能>Screen`: `UiState` と操作のラムダを受け取って描く composable。中に持つのは、開いているか・入力中の文字のような、その画面の中だけの状態に限る。

## 層と状態の流れ

```
gasho-hub ──WebSocket──▶ HubConnection ──HubToClient──▶ AppStore.reduce() ──AppState──▶ UiState を作る関数 ──▶ Screen
    ▲                         │                                                                          │
    └──────ClientToHub────────┴──────────────── AppStore の操作（send・request） ◀───────── 操作のラムダ ◀─┘
```

- **`HubConnection`（`core/client`）**: `GET /api/me` で登録を確かめ、`/ws/client` につなぐ。登録を確かめた結果・つながったか・開いたこと・届いたメッセージ・4401 を、起きた順に `HubListener` に渡す。`send(ClientToHub)` と、`requestId` で答えを待つ `request()` を持つ。Web の `lib/store.ts` と同じ決まりで動かす。`Flow` で流さずに `HubListener` を呼ぶのは、開いた直後の頼み直しを、次に届くメッセージより先に済ませるため（Web の `onopen` と同じ順）。
  - Gasho サーバーとは `HubTransport` で話す。`HubTransport` は `/api/…`（`HubApi`）と、`/ws/client` を開く `open()` を持ち、開いた WebSocket を `HubSocket`（送る・届く・閉じた番号）の形で返す。アプリでは Ktor の `KtorHubTransport` を、テストでは `FakeHub` を渡す。
  - つなぎ直しの待ち時間は 1 秒から倍にして最大 15 秒。つなぐのに 10 秒かかったらやめる。
  - 前に出ているあいだは 25 秒ごとに `ping` を送り、8 秒答えが無ければ切ってつなぎ直す。
  - アプリが前に出たときとネットワークが戻ったときは、待たずにつなぎ直す。
  - 接続が切れたら、答えを待っている要求を「Gasho サーバーとの接続が切れたので、結果が分かりません。」で終える。
  - 4401 で閉じたら、登録が取り消されたとして扱う。
- **`AppStore`（`core/state`）**: `StateFlow<AppState>` を持つ。`AppState` は Web の `State`（`machines`・`notifications`・`transcripts`・`graphs`・`dirs`・`files` など）と同じ形にする。届いたメッセージは、副作用の無い `reduce(AppState, HubToClient, 今の時刻): AppState` で次の状態にする（Web の `handle()` の写し）。会話のページ・ファイル・グラフを頼む操作と、つなぎ直したあとに頼み直す処理も、Web と同じにここに置く。
- **端末の設定（`core/state`）**: Web が `localStorage` に置くもの（worktree の並び・絞り込み・会話の文字の大きさなど）は、同じキーの名前で端末の設定に置く（multiplatform-settings）。登録（つなぐ Gasho サーバーの URL と Cookie の値）は、ここに置かず `core/client` の `RegistrationStore` に置く（保存先は `docs/decisions.md`）。
- **つなぎ合わせ（`app/shared` の `AppGraph`）**: `AppStore`・`Navigator`・端末の設定（ドロワーの worktree の並びの `WorktreeListPrefs`、ホームのタイルの並びの `HomeTilePrefs` など。どちらも `DevicePrefs` の上に作る）と、保存しない画面の状態（worktree ごとに最後に開いたセッション、画面の上のお知らせ）を、アプリを起動したときに 1 つずつ作って持つ。DI のライブラリは使わない。アプリの状態はプロセスに 1 つで、Android で Activity が作り直されても残る。プロセスが終わったら、つなぎ直して `snapshot` から読み直す。
  - 端末ごとの入り口が `startApp` で `AppGraph` を作る。Android は `Application`（`GashoApplication`）、iOS は `MainViewController`、デスクトップは `main`。登録の保存先（`RegistrationStore`）、端末の設定の置き場所（Android は SharedPreferences の `gasho`、iOS は `NSUserDefaults` の standard、デスクトップは Java の Preferences の `gasho-mobile`）、ネットワークの見張り（`NetworkWatcher`。Android は `ConnectivityManager`、iOS は `nw_path_monitor`）を端末ごとに渡す。テストは、偽の hub の上の `AppStore` とメモリーの設定で `AppGraph` を作る。
  - アプリの枠（`app/shared` の `frame/`）: 登録したあとの画面（`AppFrame`）に、画面の上のお知らせ（`NoticeBanner`）、上のバー（`TopBar`）、今の画面、ドロワー（`Drawer` の中に `feature/sidebar` の `SidebarScreen`）、worktree の名前の変更・削除のダイアログを置く。
  - `AppStore` は画面の thread（`Dispatchers.Main`）で動かし、届いた JSON は `Dispatchers.Default` で読む。
  - アプリが前に出たときと裏に回ったときは、Compose の `LifecycleStartEffect` で `AppStore.setVisible` を呼ぶ。ネットワークが戻ったら `AppStore.retryNow` を呼ぶ（Web の `visibilitychange`・`online`）。
- **時刻**: 今の時刻は `Clock` で受け取り、テストでは止める。Web の `useNow` と同じく、30 秒ごとに描き直す。

## テスト

| 何を | どこで | どう |
|---|---|---|
| protocol の読み書きと、受ける側の決まり 3 つ | `core/protocol` の `commonTest` | JSON の文字列を読んで比べる。Mobile#2 の完了の条件のテスト（知らない `type`、省けるフィールドの空の配列、小数の整数）を含む |
| protocol の型のずれ | `core/protocol` の `jvmTest` | 写した元の `index.ts` を `core/protocol/reference/` に置き、`HubToClient`・`ClientToHub` からたどれる型の `type` の値・文字列の値・フィールドの名前と省けるかを、Kotlin の型と比べる |
| `reduce()` と、画面に出す値の計算 | `core/state`・`feature/*` の `commonTest` | Web の `apps/web/test/*.test.ts` の例を写して、同じ答えになるかを見る |
| 通信の決まり（つなぎ直し、`ping`、答えの待ち、4401） | `core/state` の `commonTest` | `FakeHub` の `/api/…` と偽の WebSocket を相手に、時刻を進めて見る。iOS でも流す。`GashoApi` は `core/client` の `commonTest` で、Ktor の `MockEngine` を相手に見る |
| 画面 | `feature/*`・`app/shared` の `jvmTest` | Roborazzi で、393×852 の大きさに描いた画像を正しい画像と比べる。`app/shared` はアプリの枠（ドロワー・メニュー・ダイアログを開いた画面） |
| 画面の操作 | `feature/*`・`app/shared` の `jvmTest` | Compose の UI テストで、押す・打つ・送ると何が起きるかを見る。`app/shared` は `FakeHub` を相手にアプリ全体を動かす |
| 共通の部品 | `core/designsystem` の `jvmTest` | 押せる範囲の広がり、並べ替えの入れ替わり方など、見た目に出ない決まりを Compose の UI テストで見る |
| 端末の保存先 | `core/client` の `androidHostTest`・`iosTest` | 置いた登録を、作り直した保存先から読めるか。Android は Robolectric（CI の Android のジョブ）、iOS は CI のシミュレーターの Keychain（起動したシミュレーターで流す）。理由は `docs/decisions.md` |
| gasho-hub と通して | `integration` の `test`（手元だけ） | 下を参照 |

- **偽の hub（`core/testing` の `FakeHub`）**: Web の `apps/web/test/hub.ts` と同じく、`GET /api/me` と `/ws/client` の相手をする。`HubConnection` と `AppStore` は本物が動く。テストから `HubToClient` を流し、アプリが送った `ClientToHub` を読み、接続を切ったり開き直したりできる。頼まれたものにすぐ答える `answers` を置くと、画面のテストでも working server の答えを待つ画面（過去の会話の一覧、削除できなかったダイアログ）を描ける（`app/shared` の `captureFrame` の `answer`。そのときは、描く状態の working server を `snapshot` で流し、`AppStore` にも同じ working server を持たせる）。`AppStore` のテストと、画面を動かすテストで使う。CI で流す。`core/testing` の共通のコードは Compose に頼らない（`core/state` の iOS のテストに Compose を入れないため）。画面のテストの道具はデスクトップ（`jvmMain`）だけに置く。
- **見本のデータ（`core/testing` の `SampleWorld`）**: Web の見本を撮ったときと同じデータ（working server 2 台、作業中・確認待ち・質問・計画・休止・送信待ち・長い名前・オフラインのセッション、通知、メモリ、トークン）。画面のテストは、これを `AppState` にして描く。Web の見本と同じ状態を描けるので、並べて見比べられる。
- **公開済みの gasho-hub を相手にするテスト（`integration`）**: Gasho.Web の E2E と同じく、npm の `@4rtofl/gasho-hub`・`@4rtofl/gasho-daemon`（GitHub Packages）を `integration/build/` に入れ、一時フォルダーと空いたポートで起動する。最初は、本物の gasho-hub と gasho-daemon を起動し、登録してから `snapshot` が届くまでを見る 1 本だけにする。Gasho.Web の E2E の偽の gasho-daemon（`e2e/harness/fake-daemon.ts`）が要る場面が出たら、そのときに Kotlin に写す。GitHub Packages を読むトークンが要るので、CI では流さず（CI は `FakeHub` で確かめる）、手元で `./gradlew :integration:test -Pgasho.integration=true` で流す（`installGasho` が `~/.npmrc` の設定で npm から入れる。版は Gasho.Web の E2E の `PINNED_VERSIONS` と同じ）。`integration` は、デスクトップだけで動くので、Kotlin Multiplatform にせず `kotlin.jvm` で作る。HOME・XDG のフォルダーとポートはテストのものにし、シェルの `GASHO_*`・`CLAUDE*` を渡さないので、常用の Gasho（7740・7741）と Claude Code には触らない。gh・npm・claude は、要る呼び出しにだけ答える偽物（シェルのスクリプト）にする。

## 画面の見比べ方

1. Web の見本は、Gasho.Web の E2E の仕組みで、iPhone の幅（393×852、3 倍）で撮る。撮るスクリプトと撮り方は `tools/web-shots/`。画像は commit しない。
2. アプリの画面は、デスクトップで同じ大きさ（393×852 dp、3 倍の 1179×2556 px）に、同じ見本のデータで描く。
3. 2 つを横に並べた画像を作り、情報・配置・文言・色・状態の違いを見て直す。並べる組は `tools/compare/round-<回>.txt` に書き、`tools/compare/compare.sh <回> <画面のテストの画像のフォルダー>` で `.reference/compare/round-<回>/` に作る（commit しない）。
4. 直した画面の画像を、画面のテストの正しい画像にする（CI の Linux で描いたもの。`docs/decisions.md`）。

## 色・文字・間隔

値は `core/designsystem` の 1 か所（`GashoTheme`）に、Web の値から写す。画面は `GashoTheme` の値だけを使う。

- **色**: Web の `apps/web/src/index.css` の `.dark` の値（Web は常に暗い色）を、`oklch(...)` のまま書き写し、sRGB に直す関数で `Color` にする。Web と並べて読み比べられるようにするため、数字を変えずに写す。画面で使う Tailwind の色（`amber-500/10`・`red-400`・`sky-400`・`emerald-500`・`neutral-*` など）も、Tailwind CSS 4 の `oklch` の値から同じように写す。
- **文字**: 字体は Gen Interface JP（400・500・600）、等幅は端末の等幅の字体。大きさと行の高さは Tailwind の段（`text-xs` 12/16、`text-sm` 14/20、`text-base` 16/24、`text-lg` 18/28、`text-xl` 20/28）を `sp` で持つ。会話の文字の大きさ（設定の画面）は、Web の `--chat-scale` と同じく会話の部分だけに掛ける。
- **間隔と大きさ**: CSS の 1px を 1dp にする（Web の iPhone での 393 px と、アプリの 393 dp が同じ幅になる）。間隔は Tailwind の 4dp の段（`p-4` → 16dp）、角の丸みは `--radius` 10dp から作る段（`sm` 6、`md` 8、`lg` 10、`xl` 14、`2xl` 18）。上のバー（48dp）・タブの行（36dp）のような決まった大きさも名前を付けて置く。
- **枠**: CSS の `border` は中身を枠の幅だけ内側へ寄せ、Compose の `border` は内側に重ねて描くだけなので、枠と余白を一緒に使う所は `cssBorder`（枠の幅の余白を足す）にする。Tailwind の `ring-1` は面の外側に描くので `ring` にする。
- **守り方**: `feature/*` の中で `Color(` と書いたら CI で落とす。
- **Tailwind の色**: 画面で使う Tailwind の色（`red-400` など）は `TailwindColors` に置き、`GashoTheme.tailwind` で読む。

## 共通の部品

`core/designsystem` の `component` に、Web と同じ見た目の部品を、初めて使う回に作る。

- **押せるもの**: `Modifier.tappable` で押せるようにする。見た目の大きさは変えずに、押せる範囲だけを iOS は 44pt、Android は 48dp まで広げる（Compose の `TouchBoundsExpansion`）。読み上げではボタンとして読み、中の文字をまとめて読む。
- **長押し**: `Modifier.tappable(onLongClick = …)`。OS の長押しの時間で、押した所（画面の根からの座標）を渡し、端末を短く震わせる。読み上げでは長押しの操作として読む。
- **ボタン**: `Button`（`kind` で `BUTTON_PRIMARY`・`BUTTON_SECONDARY`・`BUTTON_DANGER` の見た目）。小さいボタン（`h-8 px-3`）は `height`・`paddingX` で、文字の前の絵や回る輪は `leading`（色は `LocalButtonContent`）で描く。絵だけのボタンは `IconButton`（`aria-label` を読み上げの名前にする）。
- **重ねて描くもの**: アプリの根に `LayerHost` を 1 つ置き、メニュー・ダイアログ・ドロワーは `Layer` で、その一番上に描く（理由は `docs/decisions.md`）。重ねたものの下は読み上げから外し、ダイアログの下はぼかす（`backdrop-blur-[2px]`）。
- **メニュー**: `Menu`（長押しした所に出す `MenuAnchor.At`、ボタンの下に出す `MenuAnchor.Below`）と、中に並べる `MenuLabel`・`MenuItem`・`MenuCheckboxItem`・`MenuSeparator`・`MenuNote`（Web の `MENU`・`MENU_ITEM`・`MENU_LABEL`・`MENU_SEPARATOR`）。外を押すか戻る操作で閉じる。
- **ダイアログ**: `Dialog` と、下のボタンの並び `DialogButtons`（Web の `DIALOG_OVERLAY`・`DIALOG_PANEL`）。答えを待っている間は閉じない。幅の上限（`maxWidth`）と、題の行の代わりに描く `header` を変えられる。題の下に説明を置くダイアログは、`header` を空にして、中身の最初に `DialogHeader`（題・説明・閉じるボタン）を置く。
- **選ぶ欄**: `Select`（Web の `<select>`）。入力欄と同じ箱（`rounded-lg border px-3 py-2 text-sm`）に、選んでいる候補と上下の矢印を出し、押すと欄の下に、欄と同じ幅のメニューで候補を並べる（`MenuChoiceItem`。選んでいるものに印）。
- **戻る操作で閉じる**: `CloseOnBack`。開いているドロワー・ダイアログ・メニューが、画面を戻る前に戻る操作を受けて閉じる。
- **状態の点**: `StatusDot`（波紋の付く点）と、読んでいない通知のベル `UnreadBell`（Web の `components/status-badge.tsx`）。点の色を決める計算は `core/state` に置く。
- **チェック**: `Checkbox`（Web の `DrawCheckbox`）。
- **並べ替え**: `ReorderableColumn`（Web の `lib/sortable.ts` の `useSortable` の `mode: "list"`）。つまみ（`dragHandle`）を押して動かすと、行が指の下についていき、ほかの行がよける。入れ替わる位置・間隔・一覧の端での自動スクロール・離したあとの読み上げは Web と同じ値にする。読み上げでは、行の「上に移す」「下に移す」の操作（`moveActions`）で動かす。動かしているあいだは、行を組み立てる順を変えずに、置く場所だけを変える（子の並びの中で部品が移ると、指の操作が取り消されるため）。
  - ばね・動かし始める距離・入れ替える間隔・端での自動スクロールの値と、読み上げの文は `Sortable` に置き、ホームのタイルの格子（`feature/home` の `BentoGrid`。Web の `mode: "grid"`）も同じものを使う。格子は 1 画面だけで使うので `feature/home` に置く。
- **動きを減らす設定**: `GashoTheme.reduceMotion`。部品は、これが true のとき、Web が `prefers-reduced-motion` で止める動きを止める。画面のテストは、Web の見本（動きを止めて撮った）と同じにするため true で描く。
- **入力欄**: `TextField`（`TextFieldState` で持つ。Web の `<label>` の文を読み上げの名前にする）。上に小さい見出しを付けるときは `Field`（Web の `<label className="block space-y-1.5">`。見出しは label の行の字の下の線にそろい、入力欄はすぐ下に来る）。パスやリポジトリを打つ欄は `MonoTextField`（等幅の字で、大文字にも直さず、「完了」で決める）。
- **絵**: `Icon` に `Lucide` の絵を渡す（`docs/decisions.md` の「絵」）。
- **箇条書き**: `BulletItem`（`list-disc` の点の大きさと位置は、Web の見本を測った値）。

## 画面の移り方

Web の `lib/route.ts` の `Route` を、同じ形の Kotlin の `Route`（`core/state`）にする。Web の URL（`#/s/…`）との行き来の関数（`parseHash`・`hrefOf`）も写し、同じテストを置く。「Web で開く」と、あとで通知から開くときに使う。

| Web の URL | `Route` | アプリの画面 |
|---|---|---|
| `#/` | `Home` | ホーム |
| `#/devices`・`#/devices/updates` | `Devices(section)` | 端末（`updates` は更新の欄までスクロール） |
| `#/settings`・`#/settings/p/<plugin>` | `Settings(plugin)` | 設定 |
| `#/plugins` | `Plugins` | プラグイン |
| `#/p/<plugin>/<page>…` | `PluginPage(…)` | 「Web で開く」 |
| `#/s/<machine>/<session>` | `Session(machine, sessionId)` | セッション |
| `#/s/…/graph[/<repo>]` | `Session(…, panel = Graph(repo))` | ブランチのグラフ |
| `#/s/…/files[/<folder>]` | `Session(…, panel = Files(path))` | ファイル（フォルダー） |
| `#/s/…/file/<file>` | `Session(…, panel = File(path))` | ファイル |
| `#/s/…/p/<plugin>/<id>?…` | `Session(…, panel = Plugin(…))` | 「Web で開く」 |
| `#/w/<machine>/<folder>` | `Worktree(machine, path)` | worktree |
| `#/w/…/p/<plugin>/<view>?…` | `Worktree(…, view)` | 「Web で開く」 |

- 登録の前の表示（読み込み中・つながらない・登録の画面）は `Route` にせず、`AppState.auth` で切り替える（Web の `App.tsx` と同じ）。
- ドロワー・新しいセッション・リポジトリの登録・clone・確認のダイアログは、`Route` にせず `app/shared` の状態で開く（Web と同じ）。
- `Navigator` は `Route` の履歴を持つ。`go(route)` は積み、`go(route, replace = true)` は置き換え、`back()` は戻す。Web の `go`・`backTo` と同じ所で同じものを使う（パネルを閉じる、タブを切り替えるときは置き換え）。置き換えた画面が 1 つ前と同じなら、重ねずにそこへ戻る。Android の戻るボタンは `back()`。ホームで戻るとアプリを閉じる。
- スマホの幅なので、パネルは Web のスマホと同じく、セッションの画面の代わりに出す。
- `/clear` でセッションの id が変わったら、Web と同じく新しい id の `Route` に置き換える。

## 版

2026-12-04 の安定版を使う。新しい安定版が出たら上げる。段 3 で、使っているものは Gradle で依存を解決してビルドし、まだ使っていないもの（kotlinx-datetime・multiplatform-settings・JetBrains markdown・Coil）は Maven Central で、その版が jvm・Android・`iosArm64`・`iosSimulatorArm64` 向けに配られていることを確かめた。版は `gradle/libs.versions.toml` に書き、使い始めるときに足す。

| もの | 版 | 選んだ理由 |
|---|---|---|
| Kotlin | 2.5.0 | 今の安定版。Compose のコンパイラーも Kotlin に入っている |
| Compose Multiplatform | 1.13.0 | 今の安定版。Kotlin 2.2.20 以降で動く。iOS・Android・デスクトップで同じ画面のコードを動かせる |
| Android Gradle Plugin | 9.5.3 | 今の安定版。Kotlin Multiplatform のモジュールに Android の target を足す `com.android.kotlin.multiplatform.library` を使う |
| Gradle | 9.9.3 | 今の安定版。wrapper で固定する |
| Ktor | 3.6.2 | HTTP と WebSocket を共通のコードで書ける。Android・デスクトップは OkHttp、iOS は Darwin の engine |
| kotlinx.serialization | 1.13.0 | protocol の JSON の読み書き |
| kotlinx.coroutines | 1.11.0 | 通信と状態の流れ |
| kotlinx-datetime | 0.8.0 | 日本時間の日付（トークンの日の区切り） |
| multiplatform-settings | 1.3.0 | 端末の設定（Web の `localStorage` の代わり）。iOS では、登録の値を `KeychainSettings` で Keychain に置く |
| lifecycle-runtime-compose（JetBrains） | 2.11.0 | アプリが前に出たときと裏に回ったときを知る（つなぎ直しと `presence`）。Compose 1.13.0 と同じ系統 |
| JetBrains markdown | 0.7.18 | Markdown を GFM で読む。描くのは `core/designsystem` で Web と同じ見た目に書く |
| Coil | 3.6.3 | `/media/…` の画像を読む。Ktor の client を渡せるので、Cookie を付けて読める |
| FileKit（filekit-dialogs-compose） | 0.17.1 | 入力欄の添付で、写真とビデオ・ファイルを OS の選ぶ画面で選ぶ。iOS・Android・デスクトップを同じコードで呼べる。回 6 で、Maven Central で `iosArm64`・`iosSimulatorArm64`・Android・jvm 向けに配られていることを確かめた |
| ktor-client-mock | 3.6.2 | `/api/*` のテストで、HTTP の答えを作る |
| Roborazzi | 1.81.0 | デスクトップで描いた画面の画像を、正しい画像と比べる |
| navigationevent-compose（JetBrains） | 1.1.0 | 戻る操作（iOS の左端からのスワイプ、Android の戻る）を受ける。Compose 1.13.0 が使う版 |
| kotlinx-coroutines-swing | 1.11.0 | デスクトップで `Dispatchers.Main`（Swing の thread）を使う |
| androidx.core | 1.19.0 | Android で、送られたファイルを `FileProvider` で共有シートに渡す。Compose 1.13.0 と activity-compose 1.13.0 が使う版 |
| Robolectric | 4.18.1 | Android の部品を JVM の上で動かすテスト（端末の保存先）。Android 17（API 37）まで扱える |
| lucide | 1.72.0 | 絵。Web の `lucide-react` と同じ版（`tools/lucide`） |
| JDK | 21 | 手元にある版。CI も同じにする |

- 対応する OS: Android 8.0（API 26）以上、iOS 16 以上。Android は compileSdk 37.2・targetSdk 37（Android 17）。compileSdk の小さい版は、Compose 1.13.0 の androidx の部品が 37.1 以上を求めるため。iOS のシミュレーター向けは arm64 だけを作る。iOS の target は `iosArm64` と `iosSimulatorArm64`。
- パッケージは `gasho.<モジュールの path>`（`:core:state` は `gasho.core.state`）。アプリの識別子は `docs/decisions.md`。
- Material 3 の部品は、見た目が Web と違うので使わない。`foundation` の上に、Web と同じ見た目の部品を `core/designsystem` に作る。

## 手元と CI

- **手元**: JDK 21 だけがあり、Xcode と Android SDK は無い。テストとビルド（`./gradlew` のテストとビルド、`xcodebuild`）は手元で流さず、PR の CI に任せる。手元で流すのは `reuse lint` などの軽い確かめだけで、APK は `build.yml` に作らせて Artifact で受け取る（`CONTRIBUTING.md` の「手元で確かめる」「APK を受け取る」）。Android SDK が見つからないときは、Android の target とモジュールを外して設定する（`build-logic` が SDK の有無を見る）。
- **CI**（`.github/workflows/ci.yml`、PR と main への push）:
  - ubuntu: `jvmTest`（protocol・状態・画面の計算・通信）、画面のテスト（正しい画像と比べる。違えば描いた画像を artifact に上げる）、`feature/*` の `Color(` の検査、Android の host test（`:core:client:testAndroidHostTest`）と Android のアプリのビルド（`:app:android:assembleDebug`）。
  - macos: `iosSimulatorArm64Test`（共通のテストを iOS でも流す）、iOS の framework のビルド、XcodeGen で作った Xcode のプロジェクトを `xcodebuild` で iPhone のシミュレーター向けにビルドする（署名しない）。アプリのビルドは、main への push と、アプリのビルドが落ちうるファイルを変えた PR だけで流す（`docs/decisions.md` の「CI の iOS のアプリのビルドとキャッシュ」）。
- **正しい画像の更新**: 画面を変えたら、CI を `record-screenshots` を付けて手で流し（`gh workflow run ci.yml --ref <ブランチ> -f record-screenshots=true`）、上がった画像を `gh run download` で取って commit する（手順は `CONTRIBUTING.md` の「画面のテストの正しい画像を受け取る」）。この run では、画像を描くデスクトップのジョブだけを流す（Android と iOS は、push と PR の run で見る）。
- **ビルドの時間**: Kotlin Multiplatform は、モジュールごとに target の数だけコンパイルする。Gradle の configuration cache と build cache を有効にし、CI は `gradle/actions/setup-gradle` で Gradle のキャッシュを、macos では `~/.konan`（Kotlin/Native の道具）もキャッシュする。キャッシュは main への push の run だけが残し、その run の最後に古いものを消す。CI の 1 回が 20 分を超えたら、iOS のジョブを main への push のときだけにするなどで縮め、`docs/decisions.md` に書く。
