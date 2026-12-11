package gasho.core.client

/** 返答の `gasho-ui` のブロックを、題と表で出す（4rtofl/Gasho.Epic#647）。 */
const val REPLY_VISUALS = "reply-visuals"

/**
 * アプリが知っている Beta 機能の id（4rtofl/Gasho.Epic#262）。つないだときに `features` の `beta` で Gasho サーバーに言う。
 * 有効かどうかは Gasho サーバーが決め、`beta` で知らせる（`AppState.betaEnabled`）。
 */
val BETA_FEATURES: List<String> = listOf(REPLY_VISUALS)
