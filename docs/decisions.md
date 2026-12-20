<!--
SPDX-FileCopyrightText: 2026 4rtofl

SPDX-License-Identifier: MPL-2.0
-->

# 決めたこと

Gasho.Mobile を作るときに決めたことと、その理由。4rtofl/Gasho.Mobile#1 の「決めること」は、Org の合意の前の仮の決定として書く（2026-12-04）。合意で変わったら、ここを直す。

## Gasho サーバーへのつなぎ方（Mobile#1）

**決めたこと**: Web の画面と同じく、gasho-hub の `POST /api/pair`・`/api/*`・`/ws/client` を使う。gasho-daemon には直接つながない。

- 登録は `POST /api/pair` に `kind: "browser"` で送る。gasho-hub は、ブラウザーと同じ Cookie `gasho_device=<deviceId>.<token>` を `Set-Cookie` で返すので、アプリはその値を取り出して、端末の安全な保存先（iOS は Keychain、Android は Keystore の鍵で暗号化した値）に置く。
- そのあとの `/api/*`・`/ws/client`・`/media/*` には、`Cookie: gasho_device=<値>` を付ける。`Origin` は付けない（gasho-hub は、`Origin` があるときだけホストと同じかを確かめる。`apps/hub/src/server.ts` の `checkSameOrigin`）。状態を変える `/api/*` は `content-type: application/json` で送る。
- サーバーの URL は、登録の画面で入れてもらう（Web は配られた場所に話しかけるので、この欄が無い）。
- gasho-hub が `/ws/client` をコード 4401 で閉じたら、Web と同じく登録が取り消されたとみなし、登録の画面に戻る。保存した値は残し、登録の画面の Gasho サーバーの URL の欄に入れておく（取り消された Cookie は gasho-hub が受け付けないので、次に起動したときも `/api/me` が 401 になり、登録の画面を出す）。

**理由**: gasho-hub を変えずに、今の gasho-hub 0.28.1 につなげる。Web と同じ登録なので、「端末」の画面で名前の変更・取り消しができる。アプリは端末の一覧で「ブラウザ」と出るが、gasho-hub に新しい種類を足すには gasho-hub の変更が要るので、今はこのままにする。

**気を付けること**: 多くの人は Tailscale の IP（`100.x`）に `http://` でつなぐ。iOS の App Transport Security と Android の平文の通信の禁止を、アプリの設定で外す（iOS は `NSAllowsArbitraryLoads`、Android は `usesCleartextTraffic`）。ストアで配るときに見直す。

## protocol の型（Mobile#2）

**決めたこと**: Gasho.Web の `packages/protocol/src/index.ts`（Gasho の `packages/protocol` の写し）から、Kotlin の型を手で書く（`core/protocol`、kotlinx.serialization）。4rtofl/Gasho.Hub#1 で JSON Schema から作る形が決まったら、作った型に置き換える。受ける側の決まり 3 つは、次の形で守り、テストを置く。

1. **知らない `type` と、知らない文字列の値で落とさない**: メッセージは `type` で分ける sealed interface にし、知らない `type` は `Unknown(type, JSON そのもの)` で受ける。文字列の値の型（`SessionStatus` など）は、知っている値の定数と、知らない値をそのまま持つ形にする。
2. **省けるフィールドの「無い」と「空」を分ける**: 省けるフィールドは `null` を既定にした nullable で持ち、「無い」は `null`、「空の配列」は `emptyList()` で読む。書くときは `null` を書かない（`explicitNulls = false`）。
3. **`Int` は有限の小数を四捨五入して読む**: 整数のフィールドには、小数を `floor(x + 0.5)` で丸めて読み、整数で書く serializer を付ける。時刻（ms）は `Long`。

**写す範囲**: `HubToClient`・`ClientToHub` と、そこからたどれる型をすべて写す（アプリが今使わないものも）。`/api/*` で使う `DeviceInfo`・`PairRequest`・`PairResponse`・`PairingCode` も写す。`DaemonToHub`・`HubToDaemon`（gasho-daemon と gasho-hub の間）と、`ToHost`・`FromHost`（プラグインの daemon の部分と gasho-daemon の間）は、`/ws/client` を流れないので写さない。

**ずれを見つけるテスト**: 写した元の `index.ts` を、元の Gasho.Web の SHA と一緒に `core/protocol/reference/` に置く。`core/protocol` の `jvmTest` は、この `index.ts` の `HubToClient`・`ClientToHub` からたどれる型について、`type` の値、文字列の値の型（`SessionStatus` など）の値、フィールドの名前と省けるかを読み、Kotlin の型と同じかを見る。たどれない型で `type`・`t` の値を持つものは、上の 4 つだけであることも見る。元の protocol が変わったら、参照用のファイルを差し替えてテストを流すと、足りない型・値・フィールドが分かる。

**数の型**: TypeScript の `number` を、時刻（ms）・バイト数・トークン数は `Long`、そのほかの数（pid、件数、番号、位置）は `Int`、整数と書かれていない割合（`UsageWindow.percent` など）と費用（`costUSD`）は `Double` で読む。`Long` と `Int` は決まり 3 の丸めで読む。

**理由**: Gasho.Hub#1 の作り方はまだ決まっていない。手で書いても、受ける側の決まりと元とのずれはテストで守れる。

## 登録の値の保存先

**決めたこと**: 登録（つなぐ Gasho サーバーの URL と、Cookie `gasho_device` の値）を、iOS は Keychain（multiplatform-settings の `KeychainSettings`）、Android は Android Keystore の AES の鍵で暗号化して SharedPreferences、デスクトップは `~/.gasho-mobile/registration.json`（持ち主だけが読める）に置く。読めない値（鍵が消えたなど）は、登録が無いものとして読み、登録の画面を出す。

**理由**: iOS の Keychain を Kotlin/Native から直接呼ぶより、使われているライブラリの方が誤りが少ない（`KeychainSettings` は実験的な API の印が付いているので、版を上げるときに確かめる）。Android の `EncryptedSharedPreferences`（androidx.security:security-crypto）は非推奨になったので、Keystore の鍵で暗号化する。デスクトップは手元で確かめるためだけに使い、配らない。

## Android の端末の保存先のテスト

**決めたこと**: Android Keystore の鍵で暗号化して置いた登録を、作り直した保存先から読めるかを、Robolectric で JVM の上で確かめる（`core/client` の `androidHostTest`）。Robolectric には Android Keystore が無いので、テストのあいだだけ、同じ名前（`AndroidKeyStore`）の JCA の provider（`FakeAndroidKeyStore`）を足す。暗号化・SharedPreferences への書き込み・読み直し・鍵が消えたときは、アプリと同じコードが動く。CI の Android のジョブで流し、Robolectric が実行時に取る Android の部品（約 250MB）は CI でキャッシュする。iOS の Keychain は、`core/client` の `iosTest` で、CI の iOS のシミュレーターで本物の Keychain を相手に確かめる。Kotlin/Native は既定ではシミュレーターを起動せずにテストを流し、そのときは Keychain が無い（-25291 で失敗する）ので、このテストだけシミュレーターを起動してから流し、テストの実行ファイルに Keychain を使う権限（entitlements）を埋める（build-logic の `gashoIosKeychainTest`。multiplatform-settings の作者のテストと同じやり方）。

**理由**: 本物の Android Keystore で流すには Android のエミュレーターを CI で起動することになり、起動と準備だけで数分かかる。Robolectric なら Android のジョブに 1 分ほど足すだけで済む。鍵が端末の外に出ないことと、Keystore の実際の動きは、エミュレーターか実機でしか確かめられないので、配り方を決めるときに実機で確かめる。

## 絵

**決めたこと**: Web と同じ lucide の絵を、Web の `lucide-react` と同じ版（1.72.0）の `lucide-static` の `icon-nodes.json` から、`tools/lucide/generate.py` で Compose の `ImageVector` の Kotlin にする（`core/designsystem` の `Lucide.kt`）。使う絵の名前は `tools/lucide/icons.txt` に書き、使う絵だけを入れる。ライセンスの文（ISC。Feather から来た絵は MIT）を `composeResources/files/licenses/lucide_isc.txt` に入れる。

**理由**: 手で写すと線を写し間違える。使わない絵（2000 個ほど）を入れるとアプリが大きくなる。ISC と MIT は、著作権の表示とライセンスの文を添えれば、配ることを許す。

## 通知（Mobile#1）

**決めたこと**: 今は作らない。`presence`（画面が見えているか）は、Web と同じく、アプリが前に出たときと裏に回ったときに送る。

**理由**: APNs・FCM を使うには gasho-hub の変更が要る。`presence` は、この端末への Web Push を止める合図で、アプリには Web Push の購読が無いので、送っても送らなくても動きは変わらない。Web と同じにしておく。

## 配り方・ruleset・CODEOWNERS・ラベル（Mobile#1）

**決めたこと**: 今はしない。アプリはストア・TestFlight に出さない。

**理由**: Org の合意が要る。

## Chusai（Gasho.Epic#904）

**決めたこと**: 入れる（`.github/workflows/chusai.yml`）。main が進んで衝突した PR に、Chusai が main を取り込む。push の前に流す検証のコマンド（`.github/chusai.json`）は、CI の `デスクトップのテスト` と同じ色の検査・`reuse lint`・`jvmTest`。

**理由**: 衝突を人が手で直していた。Chusai は runner で動くので、手元で流さない `jvmTest` も流せる。

## プラグイン

**決めたこと**: プラグインの Web の部品（JavaScript）は、アプリでは動かさない。プラグインのページ・パネル・worktree の画面へのリンクは、「Web で開く」で端末のブラウザーに `<サーバーの URL>/#/p/…` を開く。プラグインの画面（入れたもの・カタログ・追加・更新・有効と無効・削除）は、gasho-hub への操作だけなので作る。

**理由**: アプリの中で JavaScript と React の部品を動かす仕組みは大きい。「Web で開く」なら、Web と同じものに行ける。

## 画面の文言

**決めたこと**: Web の文言をそのまま使う。変えるのは、ブラウザーを指す所だけ（登録の画面の「このブラウザを登録する」→「この端末を登録する」など）。変えた所は `docs/screens.md` に書く。

**理由**: Web とアプリを行き来する人が、同じ言葉で探せる。

## 字体

**決めたこと**: Web と同じ Gen Interface JP の Regular（400）・Medium（500）・SemiBold（600）の TTF を、GitHub の yamatoiizuka/gen-interface-jp の v0.8.1 のリリースから変えずに取り、アプリに入れて全部の target で使う。ライセンスの文（`OFL.txt`）を字体と同じ所に入れる。

**理由**: Web と同じ見た目になる。手元（macOS）と CI（Linux）で、画面のテストの画像の字が同じ形になる。

**ライセンス**: 字体は SIL Open Font License 1.1（リポジトリの `LICENSE` の Exceptions と、リリースの `OFL.txt` で確かめた）。OFL 1.1 は、ソフトウェアと一緒に配ることを許し（条件 2）、そのとき著作権の表示とライセンスの文を添えることを求める。字体だけを売ることは禁じる（条件 1）。字体は変えずに使うので、予約された字体の名前（Noto Sans JP の元の 'Source'）の決まり（条件 3）には当たらない。Web が使う npm の `gen-interface-jp` は 0.8.0 で、v0.8.1 は同じ系統の新しい版。3 つの TTF で約 18MB、アプリの大きさがその分増える。

## 画面のテストの画像

**決めたこと**: 画面のテストの正しい画像は、CI の Linux で描いたものにする。手元では、Web の見本と並べる画像を作って見比べ、正しい画像との比べ合わせは CI で行う。

**理由**: 字の縁の描き方が macOS と Linux で違い、手元で描いた画像は CI と画素で一致しない。

**CI の日本語の字体**: CI のデスクトップのジョブは、日本語の字体（`fonts-noto-cjk`）を入れてから描く。等幅の字（端末の等幅の字体）に無い日本語の字は、端末の日本語の字体で描かれる（手元の macOS では細い字になった。iOS と Android も、字体に無い字は端末の字体で描く）。ubuntu のランナーには日本語の字体が無く、そのままでは太い字で描かれ、端末と違う画像になる（回 9 の clone のダイアログの「空ならリポジトリの名前」で見つけた）。

## Web の動きが意図どおりか分からない所

**決めたこと**: Web の今の動きに合わせる。`docs/screens.md` にも書く。

- Gasho サーバーとの接続が切れている間も、入力欄は押せる。送ると「Gasho サーバーにつながっていません。」で失敗する。
- 再開中（`hibernation: "resuming"`）のセッションでも、サイドバーの worktree の行の点は作業中の色にならない。

**理由**: Web と違う動きにすると、どちらが正しいかを二か所で決め直すことになる。直すなら Web と一緒に直す。

## アプリの識別子

**決めたこと**: Android の applicationId と iOS の bundle identifier を `io.github.fourrtofl.gasho` にする。配り方を決めるときに見直す。

**理由**: Gasho には自分のドメインが無いので、GitHub の Org（4rtofl）の `4rtofl.github.io` を逆にした名前を使う。識別子の区切りは英字で始める決まりがあるので、`4` を `four` にした。

## Web にあってアプリで作らないもの

| もの | 理由 |
|---|---|
| ⌘K のコマンドパレット、キーボードのショートカット（⌘B・⌥⌘↓ など） | キーボードでだけ開く・動かすもので、押すボタンが無い。アプリは、入力欄の中のキーの操作だけを作る（下の「ボタンをキーボードで選ぶ操作」と同じ） |
| Shift での複数選択（worktree をまとめて名前の変更・削除） | Web でもスマホでは使えない |
| プラグインが足す worktree の一覧の分け方（`listMode`・`groupings`）と、その見出しのメニュー（`repo-menu.tsx`） | プラグインを動かさないため（「プラグイン」）。分け方を選ばなければ、Web も同じ一覧を出す |
| サイドバーとパネルの幅の変更（縁をつまむ） | 縁は幅 8px ほどで、指では選びにくい。変えなければ Web も同じ幅（サイドバー 248px、パネルは窓の 40%）で出す。サイドバーを畳む操作は、iPad の縦で会話を広げるのに使うので、回 16 で作った |
| ボタンをキーボードで選ぶ操作（Tab でボタンへ移る、`focus-visible` の枠、ダイアログを閉じたら開いたボタンへフォーカスを戻す）と、マウスを載せたときの見た目 | スマホのアプリとして、指と読み上げで操作する形にした（ボタンの部品 `tappable` はキーボードのフォーカスを受けない）。作るなら、全部の画面のボタンに Web の `focus-visible` の枠（35 か所）を描く。入力欄の中のキーの操作（スラッシュのメニュー、履歴、登録の候補の矢印、Esc）は作る |
| 「Gasho が新しいバージョンになりました」の帯（画面のビルドの比べ合わせ） | アプリは gasho-hub が配る画面を使わない |
| プラグインのテーマ（P16）、プラグインの設定の部品 | プラグインを動かさないため。テーマは CSS の値なので、あとで読めるかを見る |

## メニュー・ダイアログ・ドロワーの描き方

**決めたこと**: メニュー・ダイアログ・ドロワーは、OS の別の window（Compose の `Popup`・`Dialog`）にせず、アプリの画面の一番上に重ねて描く（`core/designsystem` の `LayerHost` と `Layer`）。

**理由**: 画面のテスト（Roborazzi）は 1 つの window しか撮れず、別の window のメニューやダイアログは画像に入らない。同じ window に描けば、Web の見本（メニューやダイアログを開いた画面）と同じ画像を撮って比べられる。Web も、Radix の Portal で同じページの一番上に描いている。重ねたものの下は、読み上げから外し（Web の `aria-modal`）、戻る操作では重ねたものから先に閉じる。Popover は Radix の `modal={false}` と同じく、下を読み上げから外さず、外を押したら閉じるのと一緒に押した所の部品も押す（回 14）。

## 送られたファイルの保存（4rtofl/Gasho.Epic#73）

**決めたこと**: Claude が送ったファイル（ただのファイル・画像・動画）は、端末へ保存せず、端末の共有シートに渡す。登録の Cookie を付けて Gasho サーバーの `/media/…` から一時フォルダーに取り（`core/client` の `downloadMedia`）、Android は `FileProvider`（`<applicationId>.files`、アプリの cache の `shared/`）と `ACTION_SEND`、iOS は `UIActivityViewController`（アプリの一時フォルダーの `gasho-shared/`）で渡す（`app/shared` の `rememberShareSheet` の `expect`・`actual`）。取ったファイルは、次に渡すときに消す。1 つずつ取り、取っているあいだに押したものは無視する。取る処理はアプリの枠の scope で動かし、会話の行が画面から外れても続ける。

**理由**: 種類によらず同じ作りで済む。iOS の共有シートには「"ファイル"に保存」があり、画像・動画なら「画像を保存」「ビデオを保存」も出るので、写真ライブラリーへの許可の要求が要らない。渡した先がいつ読み終えるかは分からないので、渡してすぐには消さない。

## CI で部品を取る所

**決めたこと**: CI では、Google が置いている Maven Central の写し（`maven-central.storage-download.googleapis.com/maven2/`）を Maven Central より先に見る。写しに無いものだけを Maven Central から取る。手元では Maven Central から直に取る。部品を取れなかったときは、間を空けて 6 回まで取り直す（`gradle.properties`）。

**理由**: GitHub Actions の Ubuntu の runner に、Maven Central が 429（要求が多すぎる）を返し、新しく足した部品（`ktor-client-mock`）を 2 回続けて取れなかった。CI のキャッシュに無い部品を足すたびに起きる。写しの中身は Maven Central と同じ。

## CI の iOS のアプリのビルドとキャッシュ（4rtofl/Gasho.Epic#1165）

**決めたこと**: CI の `iOS のテストとビルド` で、iOS のアプリのシミュレーター向けのビルド（XcodeGen と `xcodebuild`）は、main への push と手で動かす run と、アプリのビルドが落ちうるファイル（`app/ios`、`app/shared` のアプリが読み込む部分、`*.gradle.kts` と Gradle の設定、`ci.yml`）を変えた PR だけで流す。判定は `tools/ci/ios_app_build.py` に置き、試験を `デスクトップのテスト` で流す。共通のテストは、どの run でも iOS のシミュレーターで流す。キャッシュは main への push の run だけが残し、その run の最後に、run が読みも作りもしなかった同じ前置きの古いキャッシュを消す（`tools/ci/stale_caches.py`）。

**理由**: Gasho の組織は macOS のランナーを同時に動かせる数が少なく、Gasho のリポジトリで取り合う。アプリのビルドは 1 回に約 4 分かかり、macOS の枠をふさぐ。Kotlin のコードの間違いは、テストの実行ファイルを作るときに全てのモジュールの iosMain をコンパイルしてリンクするので見つかる。テストで見つからないのは、Swift のコード・Xcode のプロジェクト・Swift から見える framework の API と、framework が static なので Xcode が最後にリンクするときに要る部品の設定だけ。判定から漏れた変更は、main への push の run で見つかる。キャッシュは鍵が変わるたびに別に残り、リポジトリの上限（10 GB）に達して、新しいものが押し出されていた。
