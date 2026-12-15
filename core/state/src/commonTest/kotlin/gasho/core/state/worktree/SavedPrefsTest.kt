// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

/**
 * Web の `apps/web/test/flag.test.ts` の写しと、Web にテストの無い入れ子の設定（`session-list-prefs.ts` の
 * `gasho.worktreeNesting`）と、JSON の読み方の確かめ。
 */
class SavedPrefsTest {
    @Test
    fun いくつか選んだものを読み直し_1_つしか選べなかったころの値はそれを選んだものとして読む() {
        val app = worktreeKey("mac", "/src/app")
        val lib = worktreeKey("ubuntu", "/src/lib")
        assertEquals(emptyList<String>(), savedChoices(null))
        assertEquals(listOf(app, lib), savedChoices(writeChoices(listOf(app, lib))))
        assertEquals(listOf(app), savedChoices(app))
        // JSON だが、id の配列ではない。
        assertEquals(listOf("42"), savedChoices("42"))
        assertNull(writeChoices(emptyList()))
    }

    @Test
    fun 入れ子の設定は既定で入れ子にし_畳んだ親は後ろに足して_200_を超えた古いものを落とす() {
        val default = NestingPrefs(on = true, folded = emptyList())
        assertEquals(default, readNestingPrefs(null))
        for (bad in listOf("{", "null", "[]", "\"on\"")) assertEquals(default, readNestingPrefs(bad), bad)
        assertEquals(NestingPrefs(on = false, folded = listOf("a")), readNestingPrefs("""{"on":false,"folded":["a"]}"""))
        // false でなければ入れ子にする。畳んだ親が文字列の配列でなければ、無いものとして読む。
        assertEquals(default, readNestingPrefs("""{"on":"false","folded":["a",1]}"""))

        val off = setNesting(default, false)
        assertEquals("""{"on":false,"folded":[]}""", writeNestingPrefs(off))
        assertSame(off, setNesting(off, false))

        var prefs = foldParent(default, "a", true)
        prefs = foldParent(prefs, "b", true)
        prefs = foldParent(prefs, "a", true)
        assertEquals(listOf("b", "a"), prefs.folded)
        assertEquals(listOf("a"), foldParent(prefs, "b", false).folded)
        val many = (0 until 200).fold(default) { p, i -> foldParent(p, "k$i", true) }
        assertEquals(listOf("k1", "k199", "new"), foldParent(many, "new", true).folded.let { listOf(it.first(), it[it.size - 2], it.last()) })
        assertEquals(200, foldParent(many, "new", true).folded.size)
        assertEquals(prefs, readNestingPrefs(writeNestingPrefs(prefs)))
    }

    @Test
    fun 保存した文字列は_JSON_parse_と同じく読み_引用符の無い文字は読めない() {
        assertEquals(listOf("abc"), savedChoices("abc"))
        assertEquals(listOf("[abc]"), savedChoices("[abc]"))
        assertEquals(listOf("[\"a\",]"), savedChoices("[\"a\",]"))
        assertEquals(listOf("a", "b"), savedChoices(" [\"a\", \"b\"] "))
        assertNull(parseSaved("01"))
        assertNull(parseSaved("{a:1}"))
        assertEquals("1.5e3", parseSaved("1.5e3").toString())
    }
}
