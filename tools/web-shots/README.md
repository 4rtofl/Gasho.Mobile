<!--
SPDX-FileCopyrightText: 2026 4rtofl

SPDX-License-Identifier: MPL-2.0
-->

# Web の見本を撮るスクリプト

Web の画面を iPhone の幅（393×852、WebKit、3 倍）で撮り、アプリの画面と見比べる見本にする。画面と主な状態ごとに 1 枚ずつ、75 枚ほど撮る。

- `world.ts`: 見本のデータ（working server 2 台、作業中・確認待ち・質問・計画・休止・送信待ち・長い名前・オフラインのセッション、通知、メモリ、トークン）。アプリの `core/testing` の `SampleWorld` は、これと同じデータにする。
- `shots.spec.ts`: 画面を開いて撮る Playwright のテスト。
- `shots.config.ts`: 撮るときの設定（iPhone 15、393×852、時間帯は Asia/Tokyo、ja-JP）。
- `wide.spec.ts`・`wide.config.ts`: 幅の広い形（768px 以上）を iPad の大きさ（820×1180 と 1180×820、2 倍）で撮る。名前のあとに `-ipad`・`-ipad-land` を付ける。
- `sheet.py`: 撮った画像とアプリの画像を縮めて横に並べる。

## 撮り方

Gasho.Web の E2E の仕組み（`e2e/harness`）を使う。公開済みの gasho-hub・gasho-daemon と偽の gasho-daemon を、テストごとに 127.0.0.1 の空いたポートで起動するので、常用の Gasho には触らない。初回は、GitHub Packages から入れられるようにし、ブラウザーを入れる（Gasho.Web の README の「E2E テスト」）。

```bash
git clone https://github.com/4rtofl/Gasho.Web && cd Gasho.Web   # 段 1 は 3582312 で撮った
mkdir -p e2e/shots
cp <Gasho.Mobile>/tools/web-shots/{world.ts,shots.spec.ts} e2e/shots/
cp <Gasho.Mobile>/tools/web-shots/shots.config.ts e2e/
npm ci && npm run web:build
SHOTS_DIR=<Gasho.Mobile>/.reference/web npx playwright test -c e2e/shots.config.ts
# 幅の広い形: wide.spec.ts を e2e/shots/ に、wide.config.ts を e2e/ に写して
SHOTS_DIR=<Gasho.Mobile>/.reference/web npx playwright test -c e2e/wide.config.ts
```

並べる:

```bash
uv run tools/web-shots/sheet.py out.png 0.3 .reference/web/03-pair.png <アプリの画像>
```
