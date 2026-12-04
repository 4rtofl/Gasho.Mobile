package gasho.core.state.composer

/** Unicode の NFC に正規化した文字（JavaScript の `normalize("NFC")`）。 */
internal expect fun String.normalizeNfc(): String
