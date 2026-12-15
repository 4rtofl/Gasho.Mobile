// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

/** アカウントをまとめて扱う（4rtofl/Gasho.Epic#777）。アプリでは、Antigravity の印を公式の多色のものにする。 */
const val UNIFIED_ACCOUNTS = "unified-accounts"

/**
 * 入力欄の Effort の右に置くツールのボタン（Ultracode と Fast、4rtofl/Gasho.Epic#780）。Off のときは今までどおり、Ultracode は
 * Effort のメニューの中にあり、Fast は出さない。
 */
const val PROMPT_TOOLS = "prompt-tools"

/**
 * アプリが知っている Beta 機能の id（4rtofl/Gasho.Epic#262）。つないだときに `features` の `beta` で Gasho サーバーに言う。
 * 有効かどうかは Gasho サーバーが決め、`beta` で知らせる（`AppState.betaEnabled`）。
 */
val BETA_FEATURES: List<String> = listOf(PROMPT_TOOLS, UNIFIED_ACCOUNTS)
