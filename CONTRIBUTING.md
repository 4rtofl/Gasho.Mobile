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
- `デスクトップのテスト`

必須のチェックや、下の「手元で確かめる」のコマンドを変えたときは、このファイルを同じ PR で直します。[Gasho.Epic の CONTRIBUTING.md](https://github.com/4rtofl/Gasho.Epic/blob/main/CONTRIBUTING.md) の必須のチェックの表も、同じ親の Issue の中で直します（[この決まりを変えるとき](https://github.com/4rtofl/Gasho.Epic/blob/main/CONTRIBUTING.md#この決まりを変えるとき)）。

## 手元で確かめる

PR を出す前に、次を流します。JDK 21 が要ります。Android には Android SDK が、iOS には macOS の Xcode と xcodegen が要ります。

```sh
# デスクトップのテスト
./gradlew jvmTest

# Android のテストとビルド
./gradlew :core:client:testAndroidHostTest :app:android:assembleDebug -Pgasho.android=true

# iOS のテストとビルド
./gradlew linkDebugTestIosSimulatorArm64 -Pgasho.ios=true -Pgasho.android=false
./gradlew iosSimulatorArm64Test -Pgasho.ios=true -Pgasho.android=false
(cd app/ios && xcodegen generate)
xcodebuild -project app/ios/Gasho.xcodeproj -scheme Gasho -configuration Debug \
  -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' \
  CODE_SIGNING_ALLOWED=NO build
```
