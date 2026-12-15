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
 * セッションのタブの固定（4rtofl/Gasho.Epic#800）。タブの長押しのメニューで固定と解除をし、固定したタブを左端にまとめて、状態の点と
 * エージェントの印だけを出し、×を出さない。どのタブを固定したかは gasho-daemon が持ち、どの端末でも同じになる。
 */
const val SESSION_TAB_PIN = "session-tab-pin"

/**
 * Senju（4rtofl/Gasho.Epic#782）：エージェントが、Gasho.Senju を入れた機械の画面を見て操作する。アプリでは、画面の許可の問いの
 * カード、ホームのセッションのカードの「画面」の帯、端末の画面の「Senju」の節を出す。Off のときは、どれも出さず、`screen` のある
 * 問いは、ふつうの権限の確認のカードで出す。
 */
const val SENJU = "senju"

/**
 * 返答の中の表（4rtofl/Gasho.Epic#851）：返答の `gasho-ui` のブロックの `data-table` を、ほかの図と同じく題と表で出す。Off のときは、
 * 読めないブロックと同じく、コードブロックのまま出す。
 */
const val REPLY_DATA_TABLE = "reply-data-table"

/**
 * アプリが知っている Beta 機能の id（4rtofl/Gasho.Epic#262）。つないだときに `features` の `beta` で Gasho サーバーに言う。
 * 有効かどうかは Gasho サーバーが決め、`beta` で知らせる（`AppState.betaEnabled`）。
 */
val BETA_FEATURES: List<String> = listOf(PROMPT_TOOLS, UNIFIED_ACCOUNTS, SESSION_TAB_PIN, SENJU, REPLY_DATA_TABLE)
