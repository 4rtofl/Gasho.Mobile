<!--
SPDX-FileCopyrightText: 2026 4rtofl

SPDX-License-Identifier: MPL-2.0
-->

<p align="center">
  <a href="https://gasho.app">
    <img src="./assets/readme/logo.svg" width="76" height="76" alt="Gasho ロゴ" />
  </a>
</p>

<h1 align="center">Gasho Mobile</h1>

<p align="center">
  <strong>AI コーディングエージェントを見守り、指示を送る iOS・Android アプリ</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/status-in%20development-fe9a00" alt="状態: 開発中" />
  <img src="https://img.shields.io/badge/license-MPL--2.0-08C" alt="License: MPL-2.0" />
  <img src="https://img.shields.io/badge/iOS%20%7C%20Android-4493F8" alt="対応 OS: iOS, Android" />
  <a href="https://github.com/4rtofl/Gasho.Mobile"><img src="https://img.shields.io/github/stars/4rtofl/Gasho.Mobile?style=flat&label=%E2%98%85&color=08C" alt="GitHub stars" /></a>
</p>

<p align="center">
  <sub><strong>日本語</strong> · <a href="./README.en.md">English</a></sub>
</p>

<p align="center">
  <a href="https://gasho.app"><strong>公式サイト</strong></a> ·
  <a href="https://gasho.app/download/">デスクトップ版のダウンロード</a> ·
  <a href="https://gasho.app/docs/">ドキュメント</a> ·
  <a href="https://github.com/4rtofl/Gasho.Epic/issues">Issues</a>
</p>

**Gasho Mobile** は、Claude Code や Codex などの AI コーディングエージェントを並行して動かす [Gasho](https://gasho.app) のモバイルアプリです。Kotlin Multiplatform と Compose Multiplatform で、iOS と Android の画面を共通のコードから作っています。

> [!NOTE]
> このアプリは**開発中で、まだリリースしていません**。App Store・TestFlight・Google Play では配布していません。いま Gasho を使うには、[デスクトップアプリ](https://gasho.app/download/)をご利用ください。

## 仕組み

エージェントは、スマートフォンの中ではなく、`gasho-daemon` を入れた Mac や Linux のマシンで動きます。アプリは自分の Gasho サーバー（`gasho-hub`）に接続し、会話や状態を受け取って指示を送ります。

```mermaid
flowchart LR
  mobile["Gasho Mobile<br/>iOS・Android（開発中）"] <--> hub["Gasho サーバー<br/>gasho-hub"]
  desktop["デスクトップアプリ<br/>Gasho Canary"] <--> hub
  hub <--> daemon["gasho-daemon<br/>Mac・Linux のマシン"]
  daemon <--> agents["AI エージェント<br/>Claude Code・Codex など"]
```

## アプリでできること

開発中のコードには、次の画面と操作があります。

- **セッションの状況をホームで確認。** 返事を待っているセッション、通知、接続中のマシン、トークンの使用量を並べて表示します。
- **会話を読んで指示を送信。** 写真やファイルを添付でき、権限の確認・質問・計画の承認にも答えられます。
- **新しいセッションの開始。** リポジトリの登録や clone、worktree の切り替えもアプリから行えます。
- **ファイルとブランチのグラフの表示。** ファイルはその場で編集して保存できます。
- **タブレットの画面幅に対応。** 幅が広い画面では、サイドバーを常に表示します。

プッシュ通知にはまだ対応していません。プラグインが追加する画面はアプリの中では動かず、ブラウザーで開く形にしています。

## いま Gasho を使うには

macOS・Windows・Linux 向けのデスクトップアプリ **Gasho Canary** を配布しています。

1. [ダウンロードページ](https://gasho.app/download/)からアプリを入手します。
2. [クイックスタート](https://gasho.app/docs/)に沿って、Gasho サーバーと `gasho-daemon` を設定します。

インストールする前に、[ブラウザーのデモ](https://gasho.app/start/)で操作を試すこともできます。

モバイルアプリの開発版を動かす方法は、[docs/development.md](./docs/development.md) にあります。

## ドキュメント

Gasho の使い方は公式サイトにあります。

- [クイックスタート](https://gasho.app/docs/)：導入から最初の指示の送信まで
- [仕組み・プライバシー](https://gasho.app/how-it-works/)：データの流れとセルフホスト構成
- [よくある質問](https://gasho.app/faq/)

## 開発・コントリビュート

Gasho は複数のリポジトリに分かれています。Issue の管理と全リポジトリ共通の決まりは [4rtofl/Gasho.Epic](https://github.com/4rtofl/Gasho.Epic) にあります。

- 貢献のルール・CI・APK の受け取り方：[CONTRIBUTING.md](./CONTRIBUTING.md)
- 必要な環境と起動・テストのコマンド：[docs/development.md](./docs/development.md)
- モジュール構成と設計：[docs/architecture.md](./docs/architecture.md)
- 画面の一覧と作る順番：[docs/screens.md](./docs/screens.md)
- 決めたことと理由：[docs/decisions.md](./docs/decisions.md)

## ライセンス

[Mozilla Public License 2.0 (MPL-2.0)](./LICENSE) で公開しています。同梱しているフォント・アイコン・音源などの権利表示は [REUSE.toml](./REUSE.toml) に、ライセンスの本文は [LICENSES/](./LICENSES/) にあります。
