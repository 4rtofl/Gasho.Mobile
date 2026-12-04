package gasho.core.state

/** 動いているアプリ: どの端末のもの（[platform]。「iOS」「Android」「デスクトップ」）と、その版（[version]）。設定の画面の版の欄に出す。 */
data class AppBuild(val platform: String, val version: String)
