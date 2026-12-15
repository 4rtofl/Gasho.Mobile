// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

// Reference screenshots for Gasho.Mobile: the screen at an iPhone's width in WebKit.
import { defineConfig, devices } from "@playwright/test";

export default defineConfig({
  globalSetup: "./harness/global-setup.ts",
  testDir: "shots",
  outputDir: "shots-results",
  timeout: 120_000,
  expect: { timeout: 15_000 },
  workers: 4,
  reporter: [["list"]],
  use: { trace: "off", screenshot: "off", timezoneId: "Asia/Tokyo", locale: "ja-JP" },
  projects: [{ name: "iphone", use: { ...devices["iPhone 15"], browserName: "webkit", viewport: { width: 393, height: 852 } } }],
});
