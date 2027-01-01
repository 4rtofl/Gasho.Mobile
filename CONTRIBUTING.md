<!--
SPDX-FileCopyrightText: 2026 4rtofl

SPDX-License-Identifier: MPL-2.0
-->

# Gasho.Mobile への貢献

貢献の決まり（Issue の立て方、ブランチ、PR、レビューとマージ、リリース）は、Gasho のすべてのリポジトリで共通で、[Gasho.Epic の CONTRIBUTING.md](https://github.com/4rtofl/Gasho.Epic/blob/main/CONTRIBUTING.md) にあります。ここには、このリポジトリだけのことを書きます。

## 必須のチェック

main のルールセットは、PR に次のチェックを求めます。すべて通らないと、マージできません。

- `Android のテストとビルド`
- `iOS のテストとビルド`
- `デスクトップのテスト`（`reuse lint` も流す。下の「著作権とライセンスの表示」）
- `epic-approved`（承認の要る Epic の sub PR を、その Epic の PR の承認まで main に入れない。[4rtofl/Gasho.Epic#894](https://github.com/4rtofl/Gasho.Epic/issues/894)）

`epic-approved` は、CI の job ではなく、コミットのステータスです。Gasho.Epic の sub PR の bot（Gasho Triage の App）が、`.github/workflows/sub-pr-auto-merge.yml` から呼ばれて、PR が動くたびに PR の head に付けます。

- 承認の要る Epic（Epic の bot が、その Epic の PR に承認を求めるもの）の sub PR には pending を付け、その Epic の PR が承認されるまで main に入れません
- ほかの PR（承認の要らない Epic の sub PR、sub PR でない PR）には、すぐ success を付けます
- fork からの PR には付きません（fork からの PR は受け付けない決まりと同じです）

判定の中身は、[Gasho.Epic の README の「承認の要る Epic の sub PR」](https://github.com/4rtofl/Gasho.Epic/blob/main/README.md#承認の要る-epic-の-sub-prepic-approved)にあります。付いていない PR に付け直すときは、`gh workflow run sub-pr-auto-merge.yml -R 4rtofl/Gasho.Mobile -f pr=<PR の番号>` で、ワークフローを手で動かします。

必須のチェックや、下の「手元で確かめる」のコマンドを変えたときは、このファイルを同じ PR で直します。[Gasho.Epic の CONTRIBUTING.md](https://github.com/4rtofl/Gasho.Epic/blob/main/CONTRIBUTING.md) の必須のチェックの表も、同じ親の Issue の中で直します（[この決まりを変えるとき](https://github.com/4rtofl/Gasho.Epic/blob/main/CONTRIBUTING.md#この決まりを変えるとき)）。

## 手元で確かめる

PR を出す前に、手元で流すのは次の 2 つだけです。どちらもビルドをしない、軽い確かめです。

```sh
# 全てのファイルに著作権とライセンスの表示があるか
pipx run reuse==6.3.0 lint
# 機能の画面が色を直に作っていないか（何も出なければよい）
grep -rnE '\bColor\(|\bColor\.[A-Z]' feature/*/src/*Main
```

`./gradlew` のテストとビルド（`jvmTest`・`testAndroidHostTest`・`assembleDebug`・`iosSimulatorArm64Test` など）と `xcodebuild` は手元で流さず、PR の CI（`デスクトップのテスト`・`Android のテストとビルド`・`iOS のテストとビルド`）に任せます。落ちたら、次で読んで直します。テストの結果は、落ちた run の Artifact（`desktop-test-reports`・`android-test-reports`・`ios-test-reports`）にもあります。

```sh
gh pr checks <PR の番号> -R 4rtofl/Gasho.Mobile
gh run view <run の ID> -R 4rtofl/Gasho.Mobile --log-failed
```

試す前にマージされたくないときは、Draft の PR（`gh pr create --draft`）で CI を回します。sub PR の自動マージは Draft を対象にしませんが、CI の `pull_request` は Draft でも走ります。手元でビルドするのは、利用者が頼んだときと、GitHub Actions が使えないときだけです。

## 重い手順を省く PR

PR で変えたファイルが、すべて次の一覧に入るとき、CI は重い手順（Gradle と Xcode のビルドと試験、その準備）を省きます。必須のチェック `Android のテストとビルド`・`iOS のテストとビルド`・`デスクトップのテスト` は、同じ名前で付き、すぐ成功します。macOS のランナーは使いません（[4rtofl/Gasho.Epic#2221](https://github.com/4rtofl/Gasho.Epic/issues/2221)）。

- 一番上のフォルダーの `*.md`、`docs/`、`assets/readme/`
- `LICENSES/`、`REUSE.toml`
- `.github/ISSUE_TEMPLATE/`、`.github/chusai.json`、`.github/workflows/chusai.yml`、`.github/workflows/sub-pr-auto-merge.yml`

次のときは、すべて流します。

- 一覧に無いファイルを 1 つでも変えた・足した・消したとき。名前を変えたファイルは、前と後の両方の名前を見ます
- 変えたファイルを決められないとき、判定の job（`重い手順を省くかを決める`。必須のチェックではありません）が落ちたとき
- base が main でない PR（ほかの PR に積んだもの）。base があとで main に変わっても CI は流れ直さないので、下の PR との差だけでは省きません
- main への push と、手で動かす run

省いたときも、`デスクトップのテスト` は、`reuse lint`、画面の色の確かめ、`tools/ci/` の試験を流します。

一覧と判定は `tools/ci/skip_heavy.py` にあり、PR では main の側にあるものを使います。一覧を変えた PR はすべて流れ、変えた一覧は main に入ってから効きます。一覧に足すのは、製品のビルドにも、省く試験にも使われないと、コードを読んで確かめたものだけです。`tools/` と、PR で走る workflow（`ci.yml`・`build.yml`）は足しません。`ci.yml` の必須のチェックの job に重い手順を足すときは、`if` に `needs.changes.outputs.skip != 'true'` を付けます。付け忘れると、判定の試験（`tools/ci/skip_heavy_test.py`。`デスクトップのテスト` で流します）が落ちます。

## CI の iOS のジョブ

`iOS のテストとビルド`（macOS）は、共通のテストを iOS のシミュレーターで流し（上の「重い手順を省く PR」のほかは、どの run でも）、iOS のアプリをシミュレーター向けにビルドします（署名しない）。アプリのビルド（step の「Xcode のプロジェクトを作る」と「iOS のアプリをシミュレーター向けにビルドする（署名しない）」）は、main への push と手で動かす run ではいつも流し、PR では、アプリのビルドが落ちうるファイルを変えたときだけ流します。流さないときも、job は success で終わります。

- アプリのビルドが要るファイルは、`tools/ci/ios_app_build.py` の `APP_PATHS` にあります。`app/ios/`、`app/shared/` のうちアプリが読み込む部分（`build.gradle.kts`・`commonMain`・`iosMain` など。画面のテストの画像・`jvmMain`・`androidMain` は入れない）、どこかの `*.gradle.kts`、`build-logic/`・`gradle/`・`gradle.properties`・`gradlew`、`.github/workflows/ci.yml` と、この判定のスクリプトです
- ほかのモジュールの Kotlin のコードは、テストの実行ファイルを作るときに iOS 向けにコンパイルしてリンクするので、アプリのビルドを流さない PR でも確かめます
- 判定の結果と、当たったファイルは、step の「iOS のアプリをシミュレーター向けにビルドするかを決める」のログに出ます。判定の試験（`tools/ci/ios_app_build_test.py`）は、`デスクトップのテスト` で流します

## CI のキャッシュ

キャッシュ（Gradle・`~/.konan`・Robolectric）は、main への push の run だけが残します。PR と手で動かす run は、main のキャッシュを読むだけです。main への push の run の最後に、job の `古いキャッシュを片付ける`（必須のチェックではありません）が、その run が読みも作りもしなかった、同じ前置きの古いキャッシュを消します（`tools/ci/stale_caches.py`。試験は `tools/ci/stale_caches_test.py` で、`デスクトップのテスト` で流します）。残っているキャッシュは `gh api repos/4rtofl/Gasho.Mobile/actions/caches` で見られます。

## APK を受け取る

Android のデバッグ用の APK が要るとき（実機やエミュレーターに入れて動きを確かめる）は、手元でビルドせず、`.github/workflows/build.yml`（`Build`）に GitHub Actions でビルドさせて受け取ります。push したブランチの `:app:android:assembleDebug` を流し、APK を Artifact `build-android` の一番上に 7 日置きます。iOS のシミュレーター用のアプリは置きません（シミュレーターは macOS でしか動かないため。iOS のビルドは PR の CI が確かめます）。

```sh
branch=<ブランチ>
dir=<受け取るフォルダー>
gh workflow run build.yml -R 4rtofl/Gasho.Mobile --ref "$branch"
run=$(gh run list -R 4rtofl/Gasho.Mobile --workflow build.yml --branch "$branch" --event workflow_dispatch --limit 1 --json databaseId -q '.[0].databaseId')
gh run watch "$run" -R 4rtofl/Gasho.Mobile --exit-status
gh run download "$run" -R 4rtofl/Gasho.Mobile -n build-android -D "$dir"
ls "$dir"/*.apk
```

- `gh workflow run` の直後は、run がまだ一覧に出ないことがあります。`run` が空なら、数秒おいて `gh run list` をもう一度流します
- 入れるときは `adb install -r "$dir"/*.apk` です。デバッグ用の鍵はランナーが run ごとに作るので、前の run の APK を入れた機器では、署名が違って入れ替えられないことがあります。そのときは `adb uninstall io.github.fourrtofl.gasho` で消してから入れます
- `build.yml` を変えた PR では、`pull_request` でも走ります（必須のチェックではありません）。その PR の run からも、同じように `gh run download` で受け取れます

## 画面のテストの正しい画像を受け取る

画面を変えて、画面のテストの正しい画像を描き直すときも、手元では描かず、CI（`ci.yml`）を `record-screenshots` を付けて流します。この run は `デスクトップのテスト` だけを流し、描いた画像を Artifact `screenshots` に上げます。Artifact の中は、リポジトリの一番上からの道筋（`feature/<機能>/screenshots/*.png` など）になっているので、ワークツリーの一番上で受け取り、変わった画像を commit します。

```sh
branch=<ブランチ>
gh workflow run ci.yml -R 4rtofl/Gasho.Mobile --ref "$branch" -f record-screenshots=true
run=$(gh run list -R 4rtofl/Gasho.Mobile --workflow ci.yml --branch "$branch" --event workflow_dispatch --limit 1 --json databaseId -q '.[0].databaseId')
gh run watch "$run" -R 4rtofl/Gasho.Mobile --exit-status
tmp=$(mktemp -d)
gh run download "$run" -R 4rtofl/Gasho.Mobile -n screenshots -D "$tmp"
(cd "$tmp" && find . -path '*/screenshots/*.png' -exec cp --parents {} "$OLDPWD" \;)
git status --short -- '*/screenshots/*.png'
```

- `gh run download` は、すでにあるファイルを上書きしないので、いったん別のフォルダーに受け取ってから、`screenshots/` の画像だけを写します
- PR の run で画面のテストが落ちたときも、描いた画像が同じ名前の Artifact `screenshots` に上がります。違いを見るのに使えます

## 著作権とライセンスの表示

全てのファイルに、[REUSE](https://reuse.software/) の形で著作権とライセンスを書きます。CI の `デスクトップのテスト` が `reuse lint` で確かめ、表示の無いファイルがあると落ちます。

- ファイルを足したら、先頭に表示を入れます: `pipx run reuse==6.3.0 annotate --copyright 4rtofl --year <今年> --license MPL-2.0 <ファイル>`
- コメントを書けないファイル（JSON・画像・lock ファイルなど）と、作ったまま置くファイル（生成物・テストの fixture）は、`REUSE.toml` に書きます
- 第三者が作ったもの（フォント・音・絵・取り込んだ部品のコード）は、元の著作者とライセンスで書き、そのライセンスの本文を `LICENSES/` に置きます（`pipx run reuse==6.3.0 download <SPDX の ID>`）
- `reuse` は libmagic でファイルの文字コードを読みます。macOS では、先に `brew install libmagic` を入れます
