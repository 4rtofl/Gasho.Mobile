<!--
SPDX-FileCopyrightText: 2026 4rtofl

SPDX-License-Identifier: MPL-2.0
-->

# Gasho.Mobile の開発

[Gasho](https://github.com/4rtofl/Gasho) の iOS・Android のアプリ。Web の画面（[4rtofl/Gasho.Web](https://github.com/4rtofl/Gasho.Web) の `apps/web`）と同じ情報と操作を、Kotlin Multiplatform と Compose Multiplatform で作る。

- 設計: [architecture.md](architecture.md)
- 画面と作る順番: [screens.md](screens.md)
- 決めたことと理由: [decisions.md](decisions.md)

## 動かす

JDK 21 が要る。Android SDK と Xcode が無い所では、その target を作らずに、デスクトップ（JVM）で動かす。

```bash
./gradlew jvmTest                     # テスト（デスクトップ）
./gradlew :app:desktop:run            # iPhone の大きさの窓でアプリを出す
./gradlew recordRoborazziJvm          # 画面のテストの画像を描く（正しい画像は CI の Linux で描く）
./gradlew :app:android:assembleDebug  # Android のアプリ（Android SDK が要る）
cd app/ios && xcodegen generate       # iOS のアプリの Xcode のプロジェクトを作る（Xcode が要る）
```

画面のテストの正しい画像は、GitHub Actions の CI を `record-screenshots` を付けて流し、上がった artifact から取る（[architecture.md の「手元と CI」](architecture.md#手元と-ci)）。

PR の確かめでは、テストとビルドを手元で流さず、PR の CI に任せる。APK も GitHub Actions に作らせて受け取る（CONTRIBUTING.md の[「手元で確かめる」](../CONTRIBUTING.md#手元で確かめる)と[「APK を受け取る」](../CONTRIBUTING.md#apk-を受け取る)）。

<!-- CI の確かめ（マージしない）。 -->
