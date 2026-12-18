// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.visuals

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 4rtofl/Gasho.Epic#647 の見本（`visuals/fixtures.json`。試作の `check.ts` の結果。Web と gasho-daemon も同じ見本で揃える）で、
 * ブロックの読み取りと表を確かめる。`visuals/tables.json` は、試作の `table.ts` の `toTable` が、`ok` の見本から作った表。
 */
class ReplyVisualFixturesTest {
    private fun resource(name: String): String =
        checkNotNull(javaClass.classLoader.getResource("visuals/$name")) { "visuals/$name が無い" }.readText()

    private val fixtures = Json.parseToJsonElement(resource("fixtures.json")).jsonArray.map { it.jsonObject }
    private val tables = Json.parseToJsonElement(resource("tables.json")).jsonObject

    private val JsonObject.name get() = getValue("name").jsonPrimitive.content
    private val JsonObject.code get() = getValue("json").jsonPrimitive.content

    /** 見本を検査したときに Off だった Beta 機能（`off`）。無ければどれも On。 */
    private val JsonObject.dataTable get() = (get("off") as? JsonArray)?.none { it.jsonPrimitive.content == "reply-data-table" } ?: true

    /** 整えたあとのブロック（`block`）の、コードブロックの中身。 */
    private val JsonObject.blockCode get() = getValue("block").jsonPrimitive.content.removePrefix("```$VISUAL_LANG\n").removeSuffix("\n```")

    @Test
    fun ok_の見本は_どれも表になり_試作の表と同じ() {
        val ok = fixtures.filter { it.getValue("ok").jsonPrimitive.boolean }
        assertTrue(ok.size >= 20, "ok の見本が少ない: ${ok.size}")
        for (f in ok) {
            val visual = assertNotNull(readReplyVisual(f.code, f.dataTable), "${f.name} が表にならない")
            val want = tables.getValue(f.name).jsonObject
            assertEquals(f.getValue("component").jsonPrimitive.content, visual.component, f.name)
            assertEquals(want.text("title") ?: VISUAL_COMPONENTS.getValue(visual.component), visual.title, "${f.name} の題")
            assertEquals(want.text("caption"), visual.caption, "${f.name} の補足")
            assertEquals(want.text("source"), visual.source, "${f.name} の出どころ")
            assertEquals(want.strings("head"), visual.table.head, "${f.name} の見出し")
            assertEquals(want.getValue("numeric").jsonArray.map { it.jsonPrimitive.boolean }, visual.table.numeric, "${f.name} の数の列")
            assertEquals(want.getValue("rows").jsonArray.map { r -> r.jsonArray.map { it.jsonPrimitive.content } }, visual.table.rows, "${f.name} の行")
            assertEquals(want.text("note"), visual.table.note, "${f.name} の注記")
        }
    }

    @Test
    fun data_table_の見本は_整えたあとのブロックも同じ表になる() {
        val ok = fixtures.filter { it.getValue("component").jsonPrimitive.content == DATA_TABLE && it.getValue("ok").jsonPrimitive.boolean }
        assertEquals(6, ok.size, "data-table の ok の見本の数")
        for (f in ok) {
            val raw = assertNotNull(readReplyVisual(f.code, dataTable = true), f.name)
            assertEquals(raw, readReplyVisual(f.blockCode, dataTable = true), "${f.name} の整えたあとのブロック")
            assertNull(readReplyVisual(f.code, dataTable = false), "${f.name} を Off で表にした")
        }
    }

    @Test
    fun data_table_の誤りの見本は_どれもコードブロックのまま() {
        val err = fixtures.filter { it.name.startsWith("err:table-") }
        assertEquals(13, err.size, "data-table の誤りの見本の数")
        for (f in err) assertNull(readReplyVisual(f.code, f.dataTable), "${f.name} を表にした")
    }

    @Test
    fun JSON_の誤り_無い部品_返答で使えない部品の見本は_コードブロックのまま() {
        val names = listOf(
            "scenario:broken:1", // 最後の「,」
            "err:comment", // JSON にコメント
            "err:not-object",
            "err:no-component",
            "scenario:broken:2", // pie-chart
            "scenario:broken:4", // live-line-chart
            "err:pull-to-refresh",
            "scenario:broken:3", // 数を文字列で書いた
            "err:v2",
            "err:earnings-bad-currency",
            "err:area-ranges-shape",
        )
        val byName = fixtures.associateBy { it.name }
        for (name in names) assertNull(readReplyVisual(byName.getValue(name).code), "$name を表にした")
    }

    @Test
    fun 誤りの見本も_落ちずに読む() {
        // 形の検査に落ちても、表に要る項目と型が合うもの（負の値・合計 0 など）は表にしてよい。どれも例外を投げない。
        for (f in fixtures) {
            readReplyVisual(f.code, dataTable = false)
            readReplyVisual(f.code, dataTable = true)
        }
    }

    private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun JsonObject.strings(key: String): List<String> = (getValue(key) as JsonArray).map { it.jsonPrimitive.content }
}
