// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.markdown

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Web の `test/markdown.test.tsx` の写し（描いた結果ではなく、読んだ形で確かめる）と、`safeHref` の例。 */
class MarkdownParseTest {
    private fun links(blocks: List<MdBlock>): List<MdInline> = blocks.filterIsInstance<MdBlock.Paragraph>().flatMap { p ->
        fun walk(list: List<MdInline>): List<MdInline> = list.flatMap { i ->
            when (i) {
                is MdInline.Link -> listOf(i)
                is MdInline.ImageLink -> listOf(i)
                is MdInline.Strong -> walk(i.children)
                is MdInline.Emph -> walk(i.children)
                is MdInline.Strike -> walk(i.children)
                else -> emptyList()
            }
        }
        walk(p.inlines)
    }

    @Test
    fun Claude_の発言の_HTML_は描かず_スクリプトを動かすリンクは文字にする() {
        val blocks = parseMarkdown("前 <img src=\"https://evil.test/x.png\" onerror=\"alert(1)\"> <script>alert(1)</script> 後\n\n[開く](javascript:alert(1)) と [GitHub](https://github.com/4rtofl/Gasho)")
        assertEquals("前  alert(1) 後", plainText((blocks[0] as MdBlock.Paragraph).inlines))
        assertEquals(
            listOf(MdInline.Link(null, listOf(MdInline.Text("開く"))), MdInline.Link("https://github.com/4rtofl/Gasho", listOf(MdInline.Text("GitHub")))),
            links(blocks),
        )
        // あなたの発言は、打ったままの文字で出す。
        assertEquals("<div> と <Foo>", plainText((parseMarkdown("<div> と <Foo>", keepHtml = true)[0] as MdBlock.Paragraph).inlines))
    }

    @Test
    fun 画像は読まずにリンクにする() {
        assertEquals(listOf(MdInline.ImageLink("https://example.test/a.png", "画像：図")), links(parseMarkdown("![図](https://example.test/a.png)")))
        assertEquals(listOf(MdInline.ImageLink(null, "画像：")), links(parseMarkdown("![](javascript:x)")))
    }

    @Test
    fun 一つの改行も改行にし_表とチェックの付く箇条書きとコードを読む() {
        val blocks = parseMarkdown(
            listOf("1 行目", "2 行目", "", "| 名前 | 数 |", "| --- | --: |", "| テスト | 3 |", "", "- [x] 済んだ", "- [ ] まだ", "", "```ts", "const a = 1;", "```").joinToString("\n"),
        )
        assertEquals(MdBlock.Paragraph(listOf(MdInline.Text("1 行目"), MdInline.Break, MdInline.Text("2 行目"))), blocks[0])
        val table = blocks[1] as MdBlock.Table
        assertEquals(listOf(listOf(MdInline.Text("名前")), listOf(MdInline.Text("数"))), table.header)
        assertEquals(listOf(MdAlign.None, MdAlign.Right), table.aligns)
        assertEquals(listOf(listOf(listOf(MdInline.Text("テスト")), listOf(MdInline.Text("3")))), table.rows)
        val tasks = blocks[2] as MdBlock.Bullets
        assertEquals(listOf(true, false), tasks.items.map { it.checked })
        assertEquals(true, tasks.tasks)
        assertEquals(MdBlock.Code("ts", "const a = 1;"), blocks[3])
    }

    @Test
    fun 強調と打ち消しとコードと_remark_の読まない書き方() {
        val p = parseMarkdown("**太** *斜* ~~消~~ `a  b` \\* &amp; \$x\$ ==h==")[0] as MdBlock.Paragraph
        assertEquals(
            listOf(
                MdInline.Strong(listOf(MdInline.Text("太"))), MdInline.Text(" "),
                MdInline.Emph(listOf(MdInline.Text("斜"))), MdInline.Text(" "),
                MdInline.Strike(listOf(MdInline.Text("消"))), MdInline.Text(" "),
                MdInline.Code("a  b"), MdInline.Text(" * & \$x\$ ==h=="),
            ),
            p.inlines,
        )
    }

    @Test
    fun 空行のある箇条書きと番号の始まりと引用() {
        val blocks = parseMarkdown("3. 三\n4. 四\n\n- a\n\n- b\n\n> 引用\n> 続き\n\n> [!NOTE]\n> 注意")
        val ordered = blocks[0] as MdBlock.Bullets
        assertEquals(true to 3, ordered.ordered to ordered.start)
        assertEquals(false, ordered.loose)
        assertEquals(true, (blocks[1] as MdBlock.Bullets).loose)
        assertEquals(MdBlock.Quote(listOf(MdBlock.Paragraph(listOf(MdInline.Text("引用"), MdInline.Break, MdInline.Text("続き"))))), blocks[2])
        assertEquals(MdBlock.Quote(listOf(MdBlock.Paragraph(listOf(MdInline.Text("[!NOTE]"), MdInline.Break, MdInline.Text("注意"))))), blocks[3])
    }

    @Test
    fun リンクにしてよいのは_http_https_mailto_と相対の行き先だけ() {
        assertEquals("https://github.com/4rtofl/Gasho", safeHref("https://github.com/4rtofl/Gasho"))
        assertEquals("https://example.com/", safeHref("  HTTPS://Example.COM "))
        assertEquals("https://evil.com/", safeHref("//evil.com"))
        assertEquals("http://www.a.com/", safeHref("http:\\\\www.a.com"))
        assertEquals("mailto:a@b.c", safeHref("mailto:a@b.c"))
        assertEquals("/docs", safeHref("/docs"))
        assertEquals("#section", safeHref("#section"))
        assertEquals("https://a.com/x%20y?q=%E3%81%82#f", safeHref("https://a.com/x y?q=あ#f"))
        for (bad in listOf(null, "", " ", "javascript:alert(1)", "JaVaScRiPt:x", "java\tscript:x", "data:text/html,x", "https://trusted.com@evil.com", "https://u:p@a.com", "ftp://a.com")) {
            assertNull(safeHref(bad), bad)
        }
    }

    @Test
    fun 入力欄では_記号の範囲と中身の形を_書いた文字の位置のまま返す() {
        val text = "ボタンの色を **濃く** してください。\n`primary` を使う\n\n## 見出し\n> 引用\n- 項目\n```kt\nval a = 1\n```"
        val looks = editorLooks(text)
        fun of(look: EditorLook) = text.substring(look.from, look.to)
        assertEquals(listOf("**", "**", "`", "`", "##", ">", "-", "```kt", "```"), looks.filterIsInstance<EditorLook.Mark>().map(::of))
        assertEquals("**濃く**", of(looks.filterIsInstance<EditorLook.Strong>().single()))
        assertEquals("`primary`", of(looks.filterIsInstance<EditorLook.Code>().single()))
        assertEquals("## 見出し", of(looks.filterIsInstance<EditorLook.Heading>().single()))
        assertEquals("> 引用", of(looks.filterIsInstance<EditorLook.Quote>().single()))
        assertEquals(listOf("```kt", "val a = 1", "```"), looks.filterIsInstance<EditorLook.CodeLine>().map(::of))
    }
}
