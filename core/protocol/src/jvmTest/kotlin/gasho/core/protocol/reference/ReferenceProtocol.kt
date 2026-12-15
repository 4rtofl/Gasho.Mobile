// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol.reference

import java.io.File

/**
 * 参照用に置いた元の index.ts（core/protocol/reference/index.ts）を読み、`HubToClient`・`ClientToHub` からたどれる型を
 * Kotlin の型と比べられる形にする。
 */
class ReferenceProtocol(source: String) {
    val declarations: Map<String, TsDecl> = parseDeclarations(source).associateBy { it.name }

    /** `HubToClient`・`ClientToHub` から、フィールドの型・`extends`・型引数をたどって届く宣言の名前。 */
    val reachable: Set<String> = buildSet {
        val queue = ArrayDeque(ROOTS)
        while (queue.isNotEmpty()) {
            val name = queue.removeFirst()
            if (!add(name)) continue
            val decl = declarations[name] ?: error("index.ts に $name がありません")
            queue += referencesOf(decl).filter { it !in this }
        }
    }

    fun interfaceFields(name: String): Map<String, TsField> {
        val decl = declarations[name] as? TsInterface ?: error("$name は interface ではありません")
        return decl.extends.flatMap { interfaceFields(it).values }.plus(decl.fields).associateBy { it.name }
    }

    /** object の型（`{ … }`、interface、それらの `&`）のフィールド。union を含む `&` と、object でない型は null。 */
    fun fieldsOf(type: TsType): Map<String, TsField>? = when (type) {
        is TsType.Obj -> type.fields.associateBy { it.name }
        is TsType.Inter -> type.parts.map { fieldsOf(it) ?: return null }.fold(emptyMap()) { all, part -> all + part }
        is TsType.Ref -> when (val decl = declarations[type.name]) {
            is TsInterface -> interfaceFields(decl.name)
            is TsAlias -> fieldsOf(decl.type)
            null -> null
        }
        else -> null
    }

    /** 文字列の値だけの型（`"a" | "b"`、それを組み合わせた別名）の値。そうでなければ null。 */
    fun literalValues(type: TsType): Set<String>? = when (type) {
        is TsType.Lit -> setOf(type.value)
        is TsType.Union -> type.options.map { literalValues(it) ?: return null }.flatten().toSet()
        is TsType.Ref -> (declarations[type.name] as? TsAlias)?.let { literalValues(it.type) }
        else -> null
    }

    /**
     * `type`（か `t`）の値で形が決まる union の形。union の中の 1 つが別の union との `&`（`{ requestId } & SessionCommand`）なら、
     * その形は [Variant.nested] に別の union の名前を持つ。union でなければ null。
     */
    fun variantsOf(type: TsType): List<Variant>? {
        val (common, union) = when (type) {
            is TsType.Union -> emptyMap<String, TsField>() to type
            is TsType.Inter -> {
                val unions = type.parts.filterIsInstance<TsType.Union>()
                if (unions.size != 1) return null
                type.parts.filter { it !is TsType.Union }.map { fieldsOf(it) ?: return null }.fold(emptyMap<String, TsField>()) { a, b -> a + b } to unions.single()
            }
            else -> return null
        }
        val variants = union.options.map { option ->
            val fields = fieldsOf(option)
            if (fields != null) {
                val key = DISCRIMINATORS.firstOrNull { (fields[it]?.type as? TsType.Lit) != null } ?: return null
                Variant(key, (fields.getValue(key).type as TsType.Lit).value, common + fields - key, nested = null)
            } else {
                val parts = (option as? TsType.Inter)?.parts ?: return null
                val nested = parts.filterIsInstance<TsType.Ref>().singleOrNull { variantsOf(declarations[it.name].aliasType() ?: return@singleOrNull false) != null }
                    ?: return null
                val extra = parts.filter { it != nested }.map { fieldsOf(it) ?: return null }.fold(emptyMap<String, TsField>()) { a, b -> a + b }
                Variant(key = null, tag = null, fields = common + extra, nested = nested.name)
            }
        }
        return variants
    }

    data class Variant(val key: String?, val tag: String?, val fields: Map<String, TsField>, val nested: String?)

    private fun TsDecl?.aliasType(): TsType? = (this as? TsAlias)?.type

    private fun referencesOf(decl: TsDecl): List<String> = when (decl) {
        is TsInterface -> decl.extends + decl.fields.flatMap { referencesOf(it.type) }
        is TsAlias -> referencesOf(decl.type)
    }

    private fun referencesOf(type: TsType): List<String> = when (type) {
        is TsType.Ref -> listOf(type.name).filter { it !in TS_BUILTINS } + type.args.flatMap { referencesOf(it) }
        is TsType.Obj -> type.fields.flatMap { referencesOf(it.type) }
        is TsType.Arr -> referencesOf(type.element)
        is TsType.Tuple -> type.elements.flatMap { referencesOf(it) }
        is TsType.Union -> type.options.flatMap { referencesOf(it) }
        is TsType.Inter -> type.parts.flatMap { referencesOf(it) }
        is TsType.Lit, is TsType.BoolLit -> emptyList()
    }

    companion object {
        val ROOTS = listOf("HubToClient", "ClientToHub")
        val DISCRIMINATORS = listOf("type", "t")

        /** core/protocol のテストの作業フォルダー（モジュールのフォルダー）から読む。 */
        fun load(): ReferenceProtocol = ReferenceProtocol(File("reference/index.ts").readText())
    }
}
