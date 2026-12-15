// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

/**
 * アプリが知っている Beta 機能の id（4rtofl/Gasho.Epic#262）。つないだときに `features` の `beta` で Gasho サーバーに言う。
 * 有効かどうかは Gasho サーバーが決め、`beta` で知らせる（`AppState.betaEnabled`）。今は無い（一覧の機能はすべて正規版になった、
 * 4rtofl/Gasho.Epic#750）。
 */
val BETA_FEATURES: List<String> = emptyList()
