// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

/**
 * 入力欄の Effort の右に置くツールのボタン（Ultracode と Fast、4rtofl/Gasho.Epic#780）。Off のときは今までどおり、Ultracode は
 * Effort のメニューの中にあり、Fast は出さない。
 */
const val PROMPT_TOOLS = "prompt-tools"

/**
 * セッションのタブの固定（4rtofl/Gasho.Epic#800）。タブの長押しのメニューで固定と解除をし、固定したタブを左端にまとめて、状態の点と
 * エージェントの印だけを出し、×を出さない。どのタブを固定したかは gasho-daemon が持ち、どの端末でも同じになる。
 */
const val SESSION_TAB_PIN = "session-tab-pin"

/**
 * アプリが知っている Beta 機能の id（4rtofl/Gasho.Epic#262）。つないだときに `features` の `beta` で Gasho サーバーに言う。
 * 有効かどうかは Gasho サーバーが決め、`beta` で知らせる（`AppState.betaEnabled`）。
 */
val BETA_FEATURES: List<String> = listOf(PROMPT_TOOLS, SESSION_TAB_PIN)
