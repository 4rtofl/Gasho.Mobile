// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

// プラグイン（Gasho の docs/plugins.md）。アプリはプラグインの部品を動かさず、入れたものとカタログを扱う。

/** プラグインの daemon の部分の関数（`PluginMethodSpec`）。 */
@Serializable
data class PluginMethodSpec(
    val kind: PluginMethodKind,
    val timeoutSeconds: RoundedInt? = null,
)

/** プラグインの設定（`PluginSettingSpec`）。`type` で値の形が決まる。知らない `type` は [Unknown] で受ける。 */
@Serializable(with = PluginSettingSpec.Serializer::class)
sealed interface PluginSettingSpec {
    val label: String
    val description: String?
    val scope: PluginSettingScope

    @Serializable
    data class BooleanSpec(
        override val label: String,
        override val description: String? = null,
        override val scope: PluginSettingScope,
        val default: Boolean? = null,
    ) : PluginSettingSpec

    @Serializable
    data class NumberSpec(
        override val label: String,
        override val description: String? = null,
        override val scope: PluginSettingScope,
        val default: Double? = null,
        val min: Double? = null,
        val max: Double? = null,
        val step: Double? = null,
    ) : PluginSettingSpec

    @Serializable
    data class StringSpec(
        override val label: String,
        override val description: String? = null,
        override val scope: PluginSettingScope,
        val default: String? = null,
        val maxLength: RoundedInt? = null,
    ) : PluginSettingSpec

    @Serializable
    data class SelectSpec(
        override val label: String,
        override val description: String? = null,
        override val scope: PluginSettingScope,
        val default: String? = null,
        val options: List<Option>,
    ) : PluginSettingSpec {
        @Serializable
        data class Option(val value: String, val label: String)
    }

    data class Unknown(val type: String?, val json: JsonObject) : PluginSettingSpec {
        override val label: String get() = string("label") ?: ""
        override val description: String? get() = string("description")
        override val scope: PluginSettingScope get() = PluginSettingScope(string("scope") ?: "")

        private fun string(key: String): String? = (json[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    }

    object Serializer : TaggedUnionSerializer<PluginSettingSpec>(
        serialName = "gasho.PluginSettingSpec",
        cases = listOf(
            tagged("boolean", BooleanSpec.serializer()),
            tagged("number", NumberSpec.serializer()),
            tagged("string", StringSpec.serializer()),
            tagged("select", SelectSpec.serializer()),
        ),
        unknown = ::Unknown,
        unknownJson = { (it as? Unknown)?.json },
    )
}

/** プラグインの gasho-plugin.json（`PluginManifest`）。 */
@Serializable
data class PluginManifest(
    val id: String,
    val name: String,
    val version: String,
    val description: String? = null,
    val genre: String? = null,
    val api: String,
    val web: PluginWebFiles? = null,
    val daemon: DaemonFiles? = null,
    val methods: Map<String, PluginMethodSpec>? = null,
    val permissions: List<PluginPermission>? = null,
    val settings: Map<String, PluginSettingSpec>? = null,
    /** キーは [PluginThemeName] の値。 */
    val theme: Map<String, String>? = null,
) {
    @Serializable
    data class DaemonFiles(val js: String)
}

/** プラグインの Web の部分のファイル（`PluginManifest.web`・`PluginInfo.web`）。 */
@Serializable
data class PluginWebFiles(
    val js: String,
    val css: String? = null,
)

/** Gasho サーバーに入れたプラグイン（`PluginInfo`）。 */
@Serializable
data class PluginInfo(
    val id: String,
    val manifest: PluginManifest,
    val dev: Boolean,
    val enabled: Boolean,
    val hash: String? = null,
    val web: PluginWebFiles? = null,
    val values: Map<String, JsonElement>,
    val shared: Map<String, JsonElement>,
    val error: String? = null,
    /** working server ごとの daemon の部分の状態。キーは machine の id。 */
    val daemon: Map<String, PluginDaemonInfo>? = null,
)

/** 1 つの working server での、プラグインの daemon の部分（`PluginInfo.daemon` の値）。 */
@Serializable
data class PluginDaemonInfo(
    val state: PluginDaemonState,
    val error: String? = null,
)

/** ブラウザーからのプラグインの操作（`PluginCommand`）。答えは `plugin.result`。 */
@Serializable(with = PluginCommand.Serializer::class)
sealed interface PluginCommand {
    val plugin: String

    @Serializable
    data class PluginEnable(override val plugin: String, val enabled: Boolean) : PluginCommand

    @Serializable
    data class PluginSetting(override val plugin: String, val key: String, val value: JsonElement = JsonNull) : PluginCommand

    @Serializable
    data class PluginShared(override val plugin: String, val key: String, val value: JsonElement = JsonNull) : PluginCommand

    @Serializable
    data class PluginInstall(override val plugin: String) : PluginCommand

    @Serializable
    data class PluginUpdate(override val plugin: String) : PluginCommand

    @Serializable
    data class PluginRemove(override val plugin: String) : PluginCommand

    object Serializer : TaggedUnionSerializer<PluginCommand>(
        serialName = "gasho.PluginCommand",
        cases = listOf(
            tagged("plugin.enable", PluginEnable.serializer()),
            tagged("plugin.setting", PluginSetting.serializer()),
            tagged("plugin.shared", PluginShared.serializer()),
            tagged("plugin.install", PluginInstall.serializer()),
            tagged("plugin.update", PluginUpdate.serializer()),
            tagged("plugin.remove", PluginRemove.serializer()),
        ),
        unknown = { type, _ -> throw SerializationException("知らないプラグインの操作です: $type") },
        unknownJson = { null },
    )
}

/** GashoPlugins のカタログにあるプラグイン（`CatalogPlugin`）。 */
@Serializable
data class CatalogPlugin(
    val id: String,
    val name: String,
    val version: String,
    val description: String? = null,
    val genre: String? = null,
    val api: String,
    val permissions: List<PluginPermission>? = null,
    val daemon: Boolean,
    val release: String,
    val file: String,
    val sha256: String,
    val size: RoundedLong,
)

/** カタログのプラグインのジャンル（`PluginGenre`）。 */
@Serializable
data class PluginGenre(
    val id: String,
    val name: String,
)

/** プラグインのカタログ（`PluginCatalog`）。 */
@Serializable
data class PluginCatalog(
    val repo: String,
    val checkedAt: RoundedLong? = null,
    val updatedAt: String? = null,
    val plugins: List<CatalogPlugin>,
    val genres: List<PluginGenre>? = null,
    val error: String? = null,
    val loading: Boolean? = null,
)

/** プラグインの daemon の部分が、Web の部分に知らせたこと（`PluginEvent`）。 */
@Serializable
data class PluginEvent(
    val plugin: String,
    val machine: String,
    val topic: String,
    val data: JsonElement = JsonNull,
)
