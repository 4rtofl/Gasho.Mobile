// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

// Reference screenshots of every screen and its main states at an iPhone's width (393×852), for Gasho.Mobile.
// Each test sets up the sample world (world.ts) on a Gasho server of its own and saves PNGs to SHOTS_DIR.
import fs from "node:fs";
import path from "node:path";
import type { Page } from "@playwright/test";
import { expect, test } from "../tests/fixtures.ts";
import { IDS, macStudio, offlineServer, REPO, sessionsOfMac, transcriptsOfMac } from "./world.ts";

const OUT = process.env.SHOTS_DIR ?? path.resolve("shots-out");
fs.mkdirSync(OUT, { recursive: true });

async function shot(page: Page, name: string, o: { full?: boolean } = {}): Promise<void> {
  await page.waitForTimeout(400);
  await page.screenshot({ path: path.join(OUT, `${name}.png`), fullPage: o.full ?? false, animations: "disabled" });
}

const sessionUrl = (machine: string, id: string, panel = "") => `/#/s/${encodeURIComponent(machine)}/${id}${panel}`;

async function openDrawer(page: Page) {
  await page.getByRole("button", { name: "サイドバーを開く" }).click();
  await expect(page.getByRole("dialog", { name: "サイドバー" })).toBeVisible();
}

test.describe("起動と登録", () => {
  test("読み込み中", async ({ page }) => {
    await page.route("**/api/me", () => new Promise(() => undefined));
    await page.goto("/");
    await expect(page.getByText("読み込み中…")).toBeVisible();
    await shot(page, "01-loading");
  });

  test("サーバーにつながらない", async ({ page }) => {
    await page.route("**/api/me", (r) => r.abort());
    await page.goto("/");
    await expect(page.getByText(/つながりません/)).toBeVisible();
    await shot(page, "02-unreachable");
  });

  test("登録の画面", async ({ page, context }) => {
    await context.clearCookies();
    await page.goto("/");
    await page.waitForTimeout(800);
    await shot(page, "03-pair");
    const inputs = page.locator("input");
    if ((await inputs.count()) > 0) {
      await inputs.first().fill("ABCD-EFGH");
      await shot(page, "03-pair-filled");
      await page.getByRole("button").last().click();
      await page.waitForTimeout(800);
      await shot(page, "03-pair-error");
    }
  });
});

test.describe("ホーム", () => {
  test("working server が無い", async ({ page }) => {
    await page.goto("/");
    await expect(page.getByRole("heading", { name: "ホーム" })).toBeVisible();
    await shot(page, "10-home-empty");
    await shot(page, "10-home-empty-full", { full: true });
  });

  test("セッションと通知がある", async ({ page, hub }) => {
    await macStudio(hub);
    await offlineServer(hub);
    await page.goto("/");
    await expect(page.getByRole("heading", { name: "ホーム" })).toBeVisible();
    await page.waitForTimeout(1500);
    await shot(page, "11-home");
    await shot(page, "11-home-full", { full: true });
    const main = page.locator("main");
    for (let i = 1; i <= 4; i++) {
      await main.evaluate((el, i) => (el.scrollTop = el.clientHeight * 0.85 * i), i);
      await shot(page, `11-home-scroll-${i}`);
    }
  });

  test("ドロワー（サイドバー）", async ({ page, hub }) => {
    await macStudio(hub);
    await offlineServer(hub);
    await page.goto("/");
    await page.waitForTimeout(800);
    await openDrawer(page);
    await shot(page, "12-drawer");
    const nav = page.getByRole("dialog", { name: "サイドバー" });
    await nav.evaluate((el) => {
      const s = el.querySelector(".overflow-y-auto");
      if (s) s.scrollTop = s.scrollHeight;
    });
    await shot(page, "12-drawer-bottom");
  });

  test("ドロワー（空）", async ({ page }) => {
    await page.goto("/");
    await page.waitForTimeout(500);
    await openDrawer(page);
    await shot(page, "12-drawer-empty");
  });
});

test.describe("セッション", () => {
  test("会話（作業中）", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.busy));
    await expect(page.getByText("設定の画面とプロフィールの画面にも")).toBeVisible();
    await shot(page, "20-session-busy");
    const scroller = page.locator(".chat-text").first();
    await scroller.evaluate((el) => {
      const s = el.closest(".overflow-y-auto");
      if (s) s.scrollTop = 0;
    });
    await shot(page, "20-session-busy-top");
    for (let i = 1; i <= 4; i++) {
      await scroller.evaluate((el, i) => {
        const s = el.closest(".overflow-y-auto");
        if (s) s.scrollTop = s.clientHeight * 0.8 * i;
      }, i);
      await shot(page, `20-session-busy-scroll-${i}`);
    }
  });

  test("ヘッダーを開く", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.busy));
    await expect(page.getByText("設定の画面とプロフィールの画面にも")).toBeVisible();
    await page.getByRole("button", { name: "ヘッダーを表示" }).click();
    await shot(page, "21-session-header");
  });

  test("ツールの呼び出しを開く", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.busy));
    await expect(page.getByText("設定の画面とプロフィールの画面にも")).toBeVisible();
    const fold = page.getByRole("button", { name: /Bash|npm test/ }).first();
    if (await fold.count()) {
      await fold.scrollIntoViewIfNeeded();
      await fold.click();
      await shot(page, "22-session-tool-open");
    }
  });

  test("下の欄の詳しい表示", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.busy));
    await expect(page.getByText("設定の画面とプロフィールの画面にも")).toBeVisible();
    await page.getByTestId("session-footer").getByRole("button").first().click();
    await page.waitForTimeout(500);
    await shot(page, "23-session-usage");
  });

  test("権限の確認", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.waiting));
    await expect(page.getByText("git push origin main").first()).toBeVisible();
    await shot(page, "24-session-permission");
  });

  test("質問", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.question));
    await expect(page.getByText("通知は、どのときに出しますか？").first()).toBeVisible();
    await shot(page, "25-session-question");
  });

  test("計画の承認", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.plan));
    await expect(page.getByText(/settings\.tsx/).first()).toBeVisible();
    await shot(page, "26-session-plan");
  });

  test("休止中", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.hibernated));
    await page.waitForTimeout(1000);
    await shot(page, "27-session-hibernated");
  });

  test("送信待ちと長い名前", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.idle));
    await page.waitForTimeout(1000);
    await shot(page, "28-session-queued");
    await page.goto(sessionUrl(d.machineId, IDS.long));
    await page.waitForTimeout(1000);
    await shot(page, "28-session-long");
  });

  test("空の会話", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.empty));
    await page.waitForTimeout(1000);
    await shot(page, "29-session-empty");
  });

  test("会話を読み込み中とエラー", async ({ page, hub }) => {
    const d = await macStudio(hub);
    d.handle("transcript.get", () => undefined);
    await page.goto(sessionUrl(d.machineId, IDS.idle));
    await page.waitForTimeout(1200);
    await shot(page, "30-session-loading");
    d.handle("transcript.get", (msg) => ({ type: "transcript.page", requestId: msg.requestId, sessionId: msg.sessionId, entries: [], start: 0, total: 0, error: "会話を読めませんでした（ファイルがありません）。" }));
    await page.goto(sessionUrl(d.machineId, IDS.waiting));
    await page.waitForTimeout(1200);
    await shot(page, "30-session-error");
  });

  test("オフラインの working server", async ({ page, hub }) => {
    await macStudio(hub);
    const off = await offlineServer(hub);
    await page.goto(sessionUrl(off.machineId, IDS.offline));
    await page.waitForTimeout(1500);
    await shot(page, "31-session-offline");
  });

  test("Gasho サーバーとの接続が切れた", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.busy));
    await expect(page.getByText("設定の画面とプロフィールの画面にも")).toBeVisible();
    await hub.stopServer();
    await expect(page.getByText("再接続中…").first()).toBeVisible({ timeout: 20_000 });
    await shot(page, "32-session-reconnecting");
    await hub.startServer();
  });

  test("ホームで接続が切れた", async ({ page, hub }) => {
    await macStudio(hub);
    await page.goto("/");
    await expect(page.getByRole("heading", { name: "ホーム" })).toBeVisible();
    await page.waitForTimeout(800);
    await hub.stopServer();
    await expect(page.getByText("再接続中…").first()).toBeVisible({ timeout: 20_000 });
    await shot(page, "32-home-reconnecting");
    await hub.startServer();
  });

  test("入力欄の切り替えとスラッシュ", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.idle));
    await page.waitForTimeout(1000);
    const box = page.locator('[aria-placeholder="Agent への指示を入力…"]');
    await box.click();
    await page.keyboard.type("ボタンの色を **濃く** してください。\n`primary` を使う");
    await shot(page, "33-composer-typed");
    await page.getByRole("button", { name: /^モデル：/ }).click();
    await shot(page, "33-composer-model");
    await page.keyboard.press("Escape");
    await page.getByRole("button", { name: /^Effort：/ }).click();
    await shot(page, "33-composer-effort");
    await page.keyboard.press("Escape");
    await page.goto(sessionUrl(d.machineId, IDS.empty));
    await page.waitForTimeout(1000);
    await page.locator('[aria-placeholder="Agent への指示を入力…"]').click();
    await page.keyboard.type("/");
    await page.waitForTimeout(1200);
    await shot(page, "33-composer-slash");
  });

  test("セッションのメニュー", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.idle));
    await page.waitForTimeout(800);
    await page.getByRole("button", { name: "ヘッダーを表示" }).click();
    await shot(page, "34-session-tabs");
    const tab = page.getByRole("button", { name: /一覧の並べ順/ }).first();
    await tab.click({ button: "right" }).catch(() => undefined);
    await page.waitForTimeout(400);
    await shot(page, "34-session-menu");
    const rename = page.getByRole("menuitem", { name: "名前を変更…" });
    if (await rename.count()) {
      await rename.click();
      await shot(page, "34-session-rename");
      await page.keyboard.press("Escape");
    }
    await tab.click({ button: "right" }).catch(() => undefined);
    const remove = page.getByRole("menuitem", { name: "削除…" });
    if (await remove.count()) {
      await remove.click();
      await shot(page, "34-session-remove");
    }
  });
});

test.describe("パネル", () => {
  test("ファイル", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.busy, "/files"));
    await page.waitForTimeout(1200);
    await shot(page, "40-files");
    await page.goto(sessionUrl(d.machineId, IDS.busy, "/file/README.md"));
    await page.waitForTimeout(1200);
    await shot(page, "41-file-markdown");
    await page.goto(sessionUrl(d.machineId, IDS.busy, "/file/src/login.tsx"));
    await page.waitForTimeout(1200);
    await shot(page, "41-file-code");
    await page.goto(sessionUrl(d.machineId, IDS.busy, "/file/logo.png"));
    await page.waitForTimeout(1200);
    await shot(page, "41-file-image");
  });

  test("ブランチのグラフ", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.busy, "/graph"));
    await page.waitForTimeout(1500);
    await shot(page, "42-graph");
  });
});

test.describe("worktree と起動", () => {
  test("セッションの無い worktree", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(`/#/w/${encodeURIComponent(d.machineId)}/${encodeURIComponent(`${REPO}-issue-80`)}`);
    await page.waitForTimeout(1200);
    await shot(page, "50-worktree");
  });

  test("新しいセッション", async ({ page, hub }) => {
    await macStudio(hub);
    await page.goto("/");
    await page.waitForTimeout(800);
    await page.getByRole("button", { name: "新しいセッション" }).first().click();
    await page.waitForTimeout(600);
    await shot(page, "51-launch");
    await shot(page, "51-launch-full", { full: true });
  });

  test("リポジトリの登録と clone", async ({ page, hub }) => {
    await macStudio(hub);
    await page.goto("/");
    await page.waitForTimeout(800);
    await openDrawer(page);
    await page.getByRole("button", { name: /^リポジトリで絞り込む/ }).click();
    await page.waitForTimeout(400);
    await shot(page, "52-repo-filter");
    await page.getByRole("menuitem", { name: "リポジトリを登録・解除…" }).click();
    await page.waitForTimeout(500);
    await shot(page, "53-repos-dialog");
    await page.keyboard.press("Escape");
    await page.waitForTimeout(300);
    if (!(await page.getByRole("dialog", { name: "サイドバー" }).isVisible())) await openDrawer(page);
    await page.getByRole("dialog", { name: "サイドバー" }).getByRole("button", { name: "リポジトリを clone", exact: true }).click();
    await page.waitForTimeout(500);
    await shot(page, "54-clone-dialog");
  });

  test("worktree の行のメニュー", async ({ page, hub }) => {
    await macStudio(hub);
    await page.goto("/");
    await page.waitForTimeout(800);
    await openDrawer(page);
    const row = page.getByRole("dialog", { name: "サイドバー" }).getByRole("button", { name: /一覧の並べ順|fix\/38/ }).first();
    await row.click({ button: "right" }).catch(() => undefined);
    await page.waitForTimeout(400);
    await shot(page, "55-worktree-menu");
  });
});

test.describe("端末・設定・プラグイン", () => {
  test("端末", async ({ page, hub }) => {
    await macStudio(hub);
    await offlineServer(hub);
    await page.goto("/#/devices");
    await page.waitForTimeout(1500);
    await shot(page, "60-devices");
    await shot(page, "60-devices-full", { full: true });
    const main = page.locator("main");
    for (let i = 1; i <= 3; i++) {
      await main.evaluate((el, i) => (el.scrollTop = el.clientHeight * 0.85 * i), i);
      await shot(page, `60-devices-scroll-${i}`);
    }
  });

  test("端末（登録コードを出す）", async ({ page, hub }) => {
    await macStudio(hub);
    await page.goto("/#/devices");
    await page.waitForTimeout(1000);
    const add = page.getByRole("button", { name: /登録コード|コードを発行|追加/ }).first();
    if (await add.count()) {
      await add.click();
      await page.waitForTimeout(800);
      await shot(page, "61-devices-code");
    }
  });

  test("設定", async ({ page, hub }) => {
    await macStudio(hub);
    await page.goto("/#/settings");
    await page.waitForTimeout(1200);
    await shot(page, "62-settings");
    await shot(page, "62-settings-full", { full: true });
    const main = page.locator("main");
    for (let i = 1; i <= 3; i++) {
      await main.evaluate((el, i) => (el.scrollTop = el.clientHeight * 0.85 * i), i);
      await shot(page, `62-settings-scroll-${i}`);
    }
  });

  test("プラグイン", async ({ page, hub }) => {
    await macStudio(hub);
    await page.goto("/#/plugins");
    await page.waitForTimeout(1500);
    await shot(page, "63-plugins");
    await shot(page, "63-plugins-full", { full: true });
  });
});

// Keeps the imports used when a scenario is commented out while trying things.
void sessionsOfMac;
void transcriptsOfMac;

import { catalogWith, listedPlugin, npmLatestAnswer } from "../harness/index.ts";

test.describe("追加の状態", () => {
  test.describe("更新がある", () => {
    test.use({ hubOptions: { npm: [npmLatestAnswer("@4rtofl/gasho-daemon", "0.42.0"), npmLatestAnswer("@4rtofl/gasho-hub", "0.29.0")] } });
    test("端末の更新", async ({ page, hub }) => {
      await macStudio(hub);
      await page.goto("/#/devices/updates");
      await page.waitForTimeout(1500);
      await shot(page, "64-devices-updates");
      await openDrawer(page);
      await shot(page, "64-drawer-update-badge");
    });
  });

  test.describe("カタログ", () => {
    test.use({
      hubOptions: {
        gh: catalogWith({
          genres: [
            { id: "workflow", name: "進め方" },
            { id: "view", name: "表示" },
          ],
          plugins: [
            listedPlugin({ id: "github", name: "GitHub", description: "Issue と PR をセッションの横に出します。", genre: "workflow", daemon: true, version: "1.4.0" }),
            listedPlugin({ id: "kanban", name: "カンバン", description: "worktree を、自分の番と Claude の番に分けて並べます。", genre: "workflow", version: "0.9.2" }),
            listedPlugin({ id: "theme-sakura", name: "桜のテーマ", description: "画面の色を桜の色にします。", genre: "view", version: "1.0.0" }),
          ],
        }),
      },
    });
    test("プラグインのカタログ", async ({ page, hub }) => {
      await macStudio(hub);
      await page.goto("/#/plugins");
      await page.waitForTimeout(2000);
      await shot(page, "63-plugins-catalog");
      await shot(page, "63-plugins-catalog-full", { full: true });
    });
  });

  test("通知の一覧と過去の会話", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto("/");
    await page.waitForTimeout(1200);
    const all = page.getByRole("button", { name: "すべて表示" });
    if (await all.count()) {
      await all.first().scrollIntoViewIfNeeded();
      await all.first().click();
      await page.waitForTimeout(600);
      await shot(page, "13-home-notifications");
    }
    await page.goto(sessionUrl(d.machineId, IDS.idle));
    await page.waitForTimeout(800);
    await page.getByRole("button", { name: "過去の会話" }).click();
    await page.waitForTimeout(1000);
    await shot(page, "35-session-history");
  });

  test("確認カードの入力を開く", async ({ page, hub }) => {
    const d = await macStudio(hub);
    await page.goto(sessionUrl(d.machineId, IDS.waiting));
    await expect(page.getByText("git push origin main").first()).toBeVisible();
    await page.getByRole("button", { name: "入力" }).first().click();
    await page.waitForTimeout(400);
    await shot(page, "24-session-permission-input");
  });
});

test.describe("ロゴの合掌", () => {
  // 動きの途中を決まった時刻で撮るため、ページの時計を止めて進める（ロゴを押す間隔は、押した時刻で数えるので実時間で待つ）。
  test("ロゴを 3 回押して長押しする", async ({ page, hub }) => {
    await macStudio(hub);
    await offlineServer(hub);
    await page.clock.install();
    await page.goto("/");
    await page.waitForTimeout(800);
    await openDrawer(page);
    const logo = page.getByRole("dialog", { name: "サイドバー" }).getByText("Gasho", { exact: true });
    await logo.click();
    await page.waitForTimeout(1500);
    await logo.click();
    await page.waitForTimeout(1500);
    await page.clock.pauseAt((await page.evaluate(() => Date.now())) + 100);
    await logo.click();
    await shot(page, "65-gassho-flight-start");
    await page.clock.runFor(400);
    await shot(page, "65-gassho-flight-middle");
    await page.clock.runFor(800);
    await shot(page, "65-gassho-ready");
    await page.mouse.move(196, 426);
    await page.mouse.down();
    await page.clock.runFor(2500);
    await shot(page, "65-gassho-holding-middle");
    await page.clock.runFor(2600);
    await shot(page, "65-gassho-holding-edge");
  });
});
