// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol.reference

// protocol の index.ts の、型の宣言だけを読む。index.ts で使っている書き方（interface・type・union・intersection・
// 配列・tuple・Record などの型引数・文字列の値）だけを扱い、知らない書き方は例外にする。

sealed interface TsType {
    data class Ref(val name: String, val args: List<TsType> = emptyList()) : TsType

    data class Lit(val value: String) : TsType

    data class BoolLit(val value: Boolean) : TsType

    data class Obj(val fields: List<TsField>) : TsType

    data class Arr(val element: TsType) : TsType

    data class Tuple(val elements: List<TsType>) : TsType

    data class Union(val options: List<TsType>) : TsType

    data class Inter(val parts: List<TsType>) : TsType
}

data class TsField(val name: String, val optional: Boolean, val type: TsType)

sealed interface TsDecl {
    val name: String
}

data class TsInterface(override val name: String, val extends: List<String>, val fields: List<TsField>) : TsDecl

data class TsAlias(override val name: String, val type: TsType) : TsDecl

/** TypeScript の組み込みの型（宣言をたどらない名前）。 */
val TS_BUILTINS = setOf("string", "number", "boolean", "unknown", "Record", "Partial")

fun parseDeclarations(source: String): List<TsDecl> = TsParser(tokenize(stripComments(source))).file()

private fun stripComments(source: String): String =
    source.replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), " ").replace(Regex("""//[^\n]*"""), " ")

private val TOKEN = Regex(""""(?:[^"\\]|\\.)*"|[A-Za-z_$][A-Za-z0-9_$]*|\d+|[{}\[\]()<>|&;:?,=]|\S""")

private fun tokenize(source: String): List<String> = TOKEN.findAll(source).map { it.value }.toList()

private class TsParser(private val tokens: List<String>) {
    private var at = 0

    private fun peek(offset: Int = 0): String? = tokens.getOrNull(at + offset)

    private fun next(): String = tokens.getOrNull(at++) ?: error("index.ts が途中で終わっています")

    private fun expect(token: String) {
        val got = next()
        check(got == token) { "index.ts の ${at - 1} 番目の字句は \"$token\" のはずが \"$got\" でした" }
    }

    private fun accept(token: String): Boolean = (peek() == token).also { if (it) at++ }

    private fun isName(token: String?): Boolean = token != null && token.first().let { it.isLetter() || it == '_' || it == '$' }

    fun file(): List<TsDecl> = buildList {
        while (peek() != null) {
            expect("export")
            when (val kind = next()) {
                "interface" -> add(declaredInterface())
                "type" -> add(declaredAlias())
                else -> error("知らない宣言です: export $kind")
            }
        }
    }

    private fun declaredInterface(): TsInterface {
        val name = next()
        val extends = buildList {
            if (accept("extends")) {
                do add(next()) while (accept(","))
            }
        }
        expect("{")
        return TsInterface(name, extends, fields())
    }

    private fun declaredAlias(): TsAlias {
        val name = next()
        expect("=")
        val type = type()
        expect(";")
        return TsAlias(name, type)
    }

    /** `{` のあとから `}` までのフィールド。 */
    private fun fields(): List<TsField> = buildList {
        while (!accept("}")) {
            val name = next()
            check(isName(name)) { "フィールドの名前ではありません: $name" }
            val optional = accept("?")
            expect(":")
            add(TsField(name, optional, type()))
            if (!accept(";")) accept(",")
        }
    }

    private fun type(): TsType {
        accept("|")
        val options = buildList {
            add(intersection())
            while (accept("|")) add(intersection())
        }
        return options.singleOrNull() ?: TsType.Union(options)
    }

    private fun intersection(): TsType {
        accept("&")
        val parts = buildList {
            add(postfix())
            while (accept("&")) add(postfix())
        }
        return parts.singleOrNull() ?: TsType.Inter(parts)
    }

    private fun postfix(): TsType {
        var type = primary()
        while (peek() == "[" && peek(1) == "]") {
            at += 2
            type = TsType.Arr(type)
        }
        return type
    }

    private fun primary(): TsType {
        val token = next()
        return when {
            token.startsWith("\"") -> TsType.Lit(token.substring(1, token.length - 1))
            token == "true" || token == "false" -> TsType.BoolLit(token == "true")
            token == "{" -> TsType.Obj(fields())
            token == "(" -> type().also { expect(")") }
            token == "[" -> TsType.Tuple(tupleElements())
            isName(token) -> TsType.Ref(token, typeArguments())
            else -> error("知らない型の書き方です: $token")
        }
    }

    private fun typeArguments(): List<TsType> = buildList {
        if (!accept("<")) return@buildList
        do add(type()) while (accept(","))
        expect(">")
    }

    private fun tupleElements(): List<TsType> = buildList {
        while (!accept("]")) {
            if (isName(peek()) && peek(1) == ":") at += 2
            add(type())
            accept(",")
        }
    }
}
