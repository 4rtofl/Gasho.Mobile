// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol.reference

import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentOperation
import gasho.core.protocol.AgentStatus
import gasho.core.protocol.BackgroundTaskKind
import gasho.core.protocol.BetaMissingReason
import gasho.core.protocol.BetaPart
import gasho.core.protocol.BetaResult
import gasho.core.protocol.BetaStatus
import gasho.core.protocol.ClientToHub
import gasho.core.protocol.Compaction
import gasho.core.protocol.DaemonUpdateStep
import gasho.core.protocol.DirEntryKind
import gasho.core.protocol.EffortLevel
import gasho.core.protocol.GitRefKind
import gasho.core.protocol.Hibernation
import gasho.core.protocol.HubToClient
import gasho.core.protocol.HubUpdateStep
import gasho.core.protocol.InputFeature
import gasho.core.protocol.NotificationKind
import gasho.core.protocol.PermissionDecision
import gasho.core.protocol.PlanMode
import gasho.core.protocol.PluginCommand
import gasho.core.protocol.PluginDaemonState
import gasho.core.protocol.PluginMethodKind
import gasho.core.protocol.PluginPermission
import gasho.core.protocol.PluginSettingScope
import gasho.core.protocol.PluginSettingSpec
import gasho.core.protocol.PluginThemeName
import gasho.core.protocol.RcMode
import gasho.core.protocol.ScreenAction
import gasho.core.protocol.ScreenLevel
import gasho.core.protocol.SenjuPlatform
import gasho.core.protocol.SenjuPolicy
import gasho.core.protocol.ReleaseChannel
import gasho.core.protocol.SentFileKind
import gasho.core.protocol.SessionCommand
import gasho.core.protocol.SessionModel
import gasho.core.protocol.SessionStatus
import gasho.core.protocol.SwitchField
import gasho.core.protocol.TaggedClass
import gasho.core.protocol.TaggedUnionSerializer
import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptRole
import gasho.core.protocol.UsageAgent
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementNames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * 写した元の index.ts と Kotlin の型のずれを見つける。元の protocol が変わったら、core/protocol/reference/index.ts を
 * 差し替えてこのテストを流すと、足りない型・`type` の値・文字列の値・フィールドが失敗に並ぶ。
 */
class ReferenceProtocolTest {
    private val ts = ReferenceProtocol.load()

    @Test
    fun たどれない型で_type_か_t_の値を持つのは写さない_4_つだけ() {
        val notCopied = ts.declarations.values.filter { it.name !in ts.reachable && hasDiscriminator(it) }.map { it.name }.toSet()

        assertEquals(KotlinProtocol.notCopied.keys, notCopied, "/ws/client を流れない union だけを写さない（docs/decisions.md）")
    }

    @Test
    fun union_の_type_の値が_Kotlin_の型と同じ() {
        val problems = buildList {
            for ((name, variants) in reachableUnions()) {
                val kotlin = KotlinProtocol.unions[name] ?: run { add("Kotlin の型が無い union: $name"); continue }
                val direct = variants.mapNotNull { it.tag }.toSet()
                val nested = variants.mapNotNull { it.nested }.flatMap { tagsOf(it) }.toSet()
                val kotlinDirect = kotlin.cases.filterIsInstance<TaggedClass<*>>().map { it.type }.toSet()
                val kotlinNested = kotlin.types - kotlinDirect
                val key = variants.firstNotNullOfOrNull { it.key } ?: "type"
                if (kotlin.key != key) add("$name: 形を分けるフィールドは $key（Kotlin は ${kotlin.key}）")
                addDifference("$name の $key の値", direct, kotlinDirect)
                addDifference("$name の中の別の union の $key の値", nested, kotlinNested)
            }
        }
        assertNoProblems(problems)
    }

    @Test
    fun union_の形ごとのフィールドが_Kotlin_の型と同じ() {
        val problems = buildList {
            for ((name, variants) in reachableUnions()) {
                val kotlin = KotlinProtocol.unions[name] ?: continue
                val classes = kotlin.cases.filterIsInstance<TaggedClass<*>>().associateBy { it.type }
                for (variant in variants) {
                    val tag = variant.tag ?: continue
                    val kotlinClass = classes[tag] ?: continue
                    addAll(compareFields("$name の \"$tag\"", variant.fields, kotlinClass.serializer.descriptor))
                    addAll(compareInner(name, variant.fields))
                }
            }
        }
        assertNoProblems(problems)
    }

    @Test
    fun interface_のフィールドが_Kotlin_の型と同じ() {
        val problems = buildList {
            for (name in ts.reachable.sorted()) {
                if (ts.declarations[name] !is TsInterface || name in KotlinProtocol.writtenElsewhere) continue
                val fields = ts.interfaceFields(name)
                val kotlin = KotlinProtocol.objects[name] ?: run { add("Kotlin の型が無い interface: $name"); continue }
                addAll(compareFields(name, fields, kotlin))
                addAll(compareInner(name, fields))
            }
        }
        assertNoProblems(problems)
    }

    @Test
    fun 文字列の値の型の値が_Kotlin_の型と同じ() {
        val problems = buildList {
            for (name in ts.reachable.sorted()) {
                val alias = ts.declarations[name] as? TsAlias ?: continue
                val values = ts.literalValues(alias.type) ?: continue
                val kotlin = KotlinProtocol.values[name] ?: run { add("Kotlin の型が無い文字列の値の型: $name"); continue }
                addDifference("$name の値", values, kotlin.toSet())
            }
        }
        assertNoProblems(problems)
    }

    // ---- 比べ方 ----

    private fun reachableUnions(): List<Pair<String, List<ReferenceProtocol.Variant>>> = ts.reachable.sorted().mapNotNull { name ->
        val alias = ts.declarations[name] as? TsAlias ?: return@mapNotNull null
        ts.variantsOf(alias.type)?.let { name to it }
    }

    private fun tagsOf(union: String): Set<String> {
        val alias = ts.declarations[union] as TsAlias
        return ts.variantsOf(alias.type).orEmpty().flatMap { v -> listOfNotNull(v.tag) + (v.nested?.let(::tagsOf) ?: emptySet()) }.toSet()
    }

    private fun hasDiscriminator(decl: TsDecl): Boolean {
        fun scan(type: TsType): Boolean = when (type) {
            is TsType.Obj -> type.fields.any { (it.name in ReferenceProtocol.DISCRIMINATORS && it.type is TsType.Lit) || scan(it.type) }
            is TsType.Union -> type.options.any(::scan)
            is TsType.Inter -> type.parts.any(::scan)
            is TsType.Arr -> scan(type.element)
            else -> false
        }
        return when (decl) {
            is TsInterface -> decl.fields.any { it.name in ReferenceProtocol.DISCRIMINATORS && it.type is TsType.Lit }
            is TsAlias -> scan(decl.type)
        }
    }

    /** フィールドの名前・省けるか・値の種類を比べる。 */
    private fun compareFields(where: String, fields: Map<String, TsField>, kotlin: SerialDescriptor): List<String> = buildList {
        val names = kotlin.elementNames.toList()
        addDifference("$where のフィールド", fields.keys, names.toSet())
        for ((index, name) in names.withIndex()) {
            val field = fields[name] ?: continue
            val element = kotlin.getElementDescriptor(index)
            // `unknown` は JSON.stringify が undefined を書かないので、Kotlin では省けるものとして読む。
            if (field.type != TsType.Ref("unknown")) {
                if (field.optional != kotlin.isElementOptional(index)) add("$where.$name: index.ts では${if (field.optional) "省ける" else "省けない"}（Kotlin では逆）")
                if (field.optional != element.isNullable) {
                    add("$where.$name: ${if (field.optional) "省けるフィールドは null を既定にする" else "省けないフィールドは null にしない"}（受ける側の決まり 2）")
                }
            }
            kindProblem(field.type, element)?.let { add("$where.$name: $it") }
        }
    }

    /** フィールドの中の object の型と、文字列の値を並べた型を比べる（`Owner.field` の名前で探す）。 */
    private fun compareInner(owner: String, fields: Map<String, TsField>): List<String> = buildList {
        for (field in fields.values) {
            val key = "$owner.${field.name}"
            val inner = unwrap(field.type)
            val literals = (inner as? TsType.Union)?.let { ts.literalValues(it) }
            val objectFields = if (inner is TsType.Obj || inner is TsType.Inter) ts.fieldsOf(inner) else null
            when {
                literals != null -> {
                    val kotlin = KotlinProtocol.values[key] ?: run { add("Kotlin の型が無い文字列の値: $key"); null }
                    if (kotlin != null) addDifference("$key の値", literals, kotlin.toSet())
                }
                objectFields != null -> {
                    val kotlin = KotlinProtocol.objects[key] ?: run { add("Kotlin の型が無い object: $key"); null }
                    if (kotlin != null) {
                        addAll(compareFields(key, objectFields, kotlin))
                        addAll(compareInner(key, objectFields))
                    }
                }
            }
        }
    }

    /** 配列の要素と、Record・Partial の値の型。 */
    private fun unwrap(type: TsType): TsType = when {
        type is TsType.Arr -> unwrap(type.element)
        type is TsType.Ref && type.name in setOf("Record", "Partial") -> unwrap(type.args.last())
        else -> type
    }

    private fun kindProblem(type: TsType, kotlin: SerialDescriptor): String? {
        val name = kotlin.serialName.removeSuffix("?")
        return when {
            type is TsType.Arr -> if (kotlin.kind != StructureKind.LIST) "配列のはずが ${kotlin.kind}" else kindProblem(type.element, kotlin.getElementDescriptor(0))
            type == TsType.Ref("number") -> if (name !in NUMBERS) "数は ${NUMBERS.joinToString("・")} のどれかで読む（今は $name）" else null
            type == TsType.Ref("string") -> if (kotlin.kind != PrimitiveKind.STRING) "文字列のはずが $name" else null
            type == TsType.Ref("boolean") || type is TsType.BoolLit -> if (kotlin.kind != PrimitiveKind.BOOLEAN) "真偽値のはずが $name" else null
            ts.literalValues(type) != null ->
                if (!kotlin.isInline || kotlin.getElementDescriptor(0).kind != PrimitiveKind.STRING) "文字列の値は、知らない値も持てる value class で読む（今は $name）" else null
            else -> null
        }
    }

    private fun MutableList<String>.addDifference(what: String, ts: Set<String>, kotlin: Set<String>) {
        (ts - kotlin).takeIf { it.isNotEmpty() }?.let { add("${what}のうち Kotlin に無いもの: ${it.sorted().joinToString()}") }
        (kotlin - ts).takeIf { it.isNotEmpty() }?.let { add("${what}のうち index.ts に無いもの: ${it.sorted().joinToString()}") }
    }

    private fun assertNoProblems(problems: List<String>) {
        if (problems.isNotEmpty()) fail("index.ts と Kotlin の型が ${problems.size} か所違います:\n" + problems.joinToString("\n") { "- $it" })
    }

    private companion object {
        /** TypeScript の number を読む型（docs/decisions.md の「数の型」）。 */
        val NUMBERS = setOf("gasho.RoundedInt", "gasho.RoundedLong", "kotlin.Double")
    }
}

/** index.ts の名前と Kotlin の型の対応。 */
private object KotlinProtocol {
    /** たどれない union のうち、写さないものと理由。 */
    val notCopied = mapOf(
        "DaemonToHub" to "gasho-daemon から gasho-hub へ",
        "HubToDaemon" to "gasho-hub から gasho-daemon へ",
        "ToHost" to "gasho-daemon からプラグインの daemon の部分へ",
        "FromHost" to "プラグインの daemon の部分から gasho-daemon へ",
        "ScreenCommand" to "gasho-daemon から gasho-senju へ（DaemonToHub の screen.request の中）",
        "SenjuToHub" to "gasho-senju から gasho-hub へ",
        "HubToSenju" to "gasho-hub から gasho-senju へ",
    )

    /** たどれる interface のうち、別の Kotlin の型の中に写したもの。 */
    val writtenElsewhere = mapOf("HookEvent" to "MachineHookEvent に machine と一緒に写した")

    val unions: Map<String, TaggedUnionSerializer<*>> = mapOf(
        "HubToClient" to HubToClient.Serializer,
        "ClientToHub" to ClientToHub.Serializer,
        "SessionCommand" to SessionCommand.Serializer,
        "PluginCommand" to PluginCommand.Serializer,
        "TranscriptBlock" to TranscriptBlock.Serializer,
        "PluginSettingSpec" to PluginSettingSpec.Serializer,
    )

    val objects: Map<String, SerialDescriptor> = KOTLIN_OBJECTS

    val values: Map<String, List<String>> = mapOf(
        "SessionStatus" to SessionStatus.known.map { it.value },
        "BackgroundTaskKind" to BackgroundTaskKind.known.map { it.value },
        "RcMode" to RcMode.known.map { it.value },
        "PlanMode" to PlanMode.known.map { it.value },
        "PermissionDecision" to PermissionDecision.known.map { it.value },
        "SentFileKind" to SentFileKind.known.map { it.value },
        "NotificationKind" to NotificationKind.known.map { it.value },
        "AgentKind" to AgentKind.known.map { it.value },
        "AgentStatus" to AgentStatus.known.map { it.value },
        "AgentOperation" to AgentOperation.known.map { it.value },
        "DaemonUpdateStep" to DaemonUpdateStep.known.map { it.value },
        "HubUpdateStep" to HubUpdateStep.known.map { it.value },
        "PluginPermission" to PluginPermission.known.map { it.value },
        "PluginThemeName" to PluginThemeName.known.map { it.value },
        "PluginDaemonState" to PluginDaemonState.known.map { it.value },
        "SessionModel" to SessionModel.known.map { it.value },
        "EffortLevel" to EffortLevel.known.map { it.value },
        "UsageAgent" to UsageAgent.known.map { it.value },
        "BetaPart" to BetaPart.known.map { it.value },
        "ReleaseChannel" to ReleaseChannel.known.map { it.value },
        "BetaFeature.status" to BetaStatus.known.map { it.value },
        "BetaMissing.reason" to BetaMissingReason.known.map { it.value },
        "BetaConcluded.result" to BetaResult.known.map { it.value },
        "SwitchField" to SwitchField.known.map { it.value },
        "InputFeature" to InputFeature.known.map { it.value },
        "SessionInfo.hibernation" to Hibernation.known.map { it.value },
        "TranscriptEntry.role" to TranscriptRole.known.map { it.value },
        "TranscriptEntry.compaction" to Compaction.known.map { it.value },
        "GitRef.kind" to GitRefKind.known.map { it.value },
        "DirEntry.kind" to DirEntryKind.known.map { it.value },
        "PluginMethodSpec.kind" to PluginMethodKind.known.map { it.value },
        "PluginSettingSpec.scope" to PluginSettingScope.known.map { it.value },
        "ScreenLevel" to ScreenLevel.known.map { it.value },
        "SenjuPolicy" to SenjuPolicy.known.map { it.value },
        "SenjuPlatform" to SenjuPlatform.known.map { it.value },
        "ScreenAction" to ScreenAction.known.map { it.value },
    )
}
