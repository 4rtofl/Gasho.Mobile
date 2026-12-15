package gasho.core.client

/** アカウントをまとめて扱う（4rtofl/Gasho.Epic#777）。アプリでは、Antigravity の印を公式の多色のものにする。 */
const val UNIFIED_ACCOUNTS = "unified-accounts"

/**
 * アプリが知っている Beta 機能の id（4rtofl/Gasho.Epic#262）。つないだときに `features` の `beta` で Gasho サーバーに言う。
 * 有効かどうかは Gasho サーバーが決め、`beta` で知らせる（`AppState.betaEnabled`）。
 */
val BETA_FEATURES: List<String> = listOf(UNIFIED_ACCOUNTS)
