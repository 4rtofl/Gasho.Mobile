// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

// Reference screenshots for Gasho.Mobile at an iPad's width (820×1180 and 1180×820, 2×) in WebKit: the screen's
// form at 768px and wider (Tailwind's md:), with the sidebar always in sight.
import { defineConfig, devices } from "@playwright/test";

const ipad = { ...devices["iPad (gen 7)"], browserName: "webkit" as const, deviceScaleFactor: 2 };

export default defineConfig({
  globalSetup: "./harness/global-setup.ts",
  testDir: "shots",
  testMatch: "wide.spec.ts",
  outputDir: "shots-results",
  timeout: 120_000,
  expect: { timeout: 15_000 },
  workers: 4,
  reporter: [["list"]],
  use: { trace: "off", screenshot: "off", timezoneId: "Asia/Tokyo", locale: "ja-JP" },
  projects: [
    { name: "ipad", use: { ...ipad, viewport: { width: 820, height: 1180 } } },
    { name: "ipad-land", use: { ...ipad, viewport: { width: 1180, height: 820 } } },
  ],
});
