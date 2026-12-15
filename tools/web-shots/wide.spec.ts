// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

// Reference screenshots at an iPad's width, upright (ipad) and on its side (ipad-land), for Gasho.Mobile: the screens
// whose form changes at 768px and wider. Each is saved as <name>-<project>.png in SHOTS_DIR.
import fs from "node:fs";
import path from "node:path";
import type { Page } from "@playwright/test";
import { expect, test } from "../tests/fixtures.ts";
import { IDS, macStudio, offlineServer, REPO } from "./world.ts";

const OUT = process.env.SHOTS_DIR ?? path.resolve("shots-out");
fs.mkdirSync(OUT, { recursive: true });

async function shot(page: Page, name: string): Promise<void> {
  await page.waitForTimeout(400);
  const project = test.info().project.name;
  await page.screenshot({ path: path.join(OUT, `${name}-${project}.png`), animations: "disabled" });
}

const sessionUrl = (machine: string, id: string, panel = "") => `/#/s/${encodeURIComponent(machine)}/${id}${panel}`;

test("ホーム", async ({ page, hub }) => {
  await macStudio(hub);
  await offlineServer(hub);
  await page.goto("/");
  await expect(page.getByRole("heading", { name: "ホーム" })).toBeVisible();
  await page.waitForTimeout(1500);
  await shot(page, "70-home");
});

test("会話（作業中）", async ({ page, hub }) => {
  const d = await macStudio(hub);
  await page.goto(sessionUrl(d.machineId, IDS.busy));
  await expect(page.getByText("設定の画面とプロフィールの画面にも")).toBeVisible();
  // A window this large starts with the header shown.
  await shot(page, "71-session");
  await page.getByRole("button", { name: "ヘッダーを隠す" }).click();
  await shot(page, "71-session-no-header");
});

test("ファイルのパネル", async ({ page, hub }) => {
  const d = await macStudio(hub);
  await page.goto(sessionUrl(d.machineId, IDS.busy, "/files"));
  await page.waitForTimeout(1500);
  await shot(page, "72-files");
  await page.goto(sessionUrl(d.machineId, IDS.busy, "/file/README.md"));
  await page.waitForTimeout(1200);
  await shot(page, "72-file-markdown");
});

test("セッションの無い worktree", async ({ page, hub }) => {
  const d = await macStudio(hub);
  await page.goto(`/#/w/${encodeURIComponent(d.machineId)}/${encodeURIComponent(`${REPO}-issue-80`)}`);
  await page.waitForTimeout(1200);
  await shot(page, "73-worktree");
});

test("端末・設定・プラグイン", async ({ page, hub }) => {
  await macStudio(hub);
  await offlineServer(hub);
  for (const [hash, name] of [["devices", "74-devices"], ["settings", "75-settings"], ["plugins", "76-plugins"]]) {
    await page.goto(`/#/${hash}`);
    await page.waitForTimeout(1500);
    await shot(page, name);
  }
});
