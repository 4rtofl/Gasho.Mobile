// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.files

import gasho.core.state.files.Eol
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Web の `test/file-text.test.ts` の写し（Gasho.Web de26cba）。
class FileTextTest {
    @Test
    fun 入力欄が改行と_BOM_をどう変えても_ファイルにあったもので保存する() {
        val lf = "a\nb\n"
        assertEquals(EditableText(lf, Eol.Lf, bom = false), toEditable(lf))
        assertEquals(lf, fromEditable(lf, Eol.Lf, bom = false))

        val win = "﻿一\r\n二\r\n"
        val e = toEditable(win)
        assertEquals(EditableText("一\n二\n", Eol.CrLf, bom = true), e)
        assertEquals(win, fromEditable(e.value, e.eol, e.bom))
        // 入力欄で打った行も、ほかの行と同じ改行で終わる。
        assertEquals("﻿一\r\n二\r\n三\r\n", fromEditable("${e.value}三\n", e.eol, e.bom))
        // 入力欄が何を返しても（貼り付けた "\r\n" も）、ファイルの改行にする。
        assertEquals("x\ny\nz", fromEditable("x\r\ny\rz", Eol.Lf, bom = false))

        // 混ざっていれば、多い方の改行。
        assertEquals(Eol.CrLf, toEditable("a\r\nb\r\nc\n").eol)
        assertEquals(Eol.Lf, toEditable("a\nb\nc\r\n").eol)
        assertEquals(Eol.Lf, toEditable("").eol)
    }

    @Test
    fun セッションのフォルダーの中のパスは_スラッシュでつなぎ_分ける() {
        assertEquals("a.md", joinPath("", "a.md"))
        assertEquals("src/lib/a.ts", joinPath("src/lib", "a.ts"))
        assertEquals("src/lib", parentPath("src/lib/a.ts"))
        assertEquals("", parentPath("a.ts"))
        assertEquals("a.ts", baseName("src/lib/a.ts"))
        assertEquals("a.ts", baseName("a.ts"))
        assertEquals(emptyList(), pathSteps(""))
        assertEquals(listOf("apps" to "apps", "web" to "apps/web", "src" to "apps/web/src"), pathSteps("apps/web/src"))
    }

    @Test
    fun 大きさと行の数() {
        assertEquals("0 B", formatBytes(0))
        assertEquals("1023 B", formatBytes(1023))
        assertEquals("1.5 KB", formatBytes(1536))
        assertEquals("200 KB", formatBytes(200L * 1024))
        assertEquals("3.3 MB", formatBytes((3.25 * 1024 * 1024).toLong()))
        // 1 MB を少しでも超えたら「1.0 MB」にしない。
        assertEquals("1.0 MB", formatBytes(1024L * 1024))
        assertEquals("1.1 MB", formatBytes(1_100_000))
        assertEquals("1.1 MB", formatBytes(1024L * 1024 + 1))
        assertEquals(0, lineCount(""))
        assertEquals(1, lineCount("a"))
        assertEquals(1, lineCount("a\n"))
        assertEquals(2, lineCount("a\nb"))
        // ファイルの表示と同じく、どの改行でも数える。
        assertEquals(2, lineCount("a\r\nb\r\n"))
        assertEquals(3, lineCount("a\rb\rc\r"))
        assertEquals(2, lineCount("a\rb"))
    }

    @Test
    fun 新しいファイルの名前は_前後に空白や制御文字の無い_一つの名前() {
        for (ok in listOf("memo.md", ".env.local", "日本語のメモ.txt", "a b.txt", "-x")) assertNull(newFileNameProblem(ok), ok)
        fun problem(name: String) = assertNotNull(newFileNameProblem(name), name)
        assertTrue("入れて" in problem(""))
        assertTrue("入れて" in problem("  "))
        assertTrue("空白" in problem(" a.md"))
        assertTrue("使えません" in problem(".."))
        assertTrue("/" in problem("docs/a.md"))
        assertTrue("制御文字" in problem("a\tb"))
        assertTrue("長すぎ" in problem("あ".repeat(86)))
    }
}
