// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.designsystem.markdown

// Web の `components/markdown.tsx` が描く形（react-markdown + remark-gfm + remark-breaks）。JetBrains markdown の木から作る
// （[parseMarkdown]）。描くのは Markdown.kt。

/** 段落・見出し・コードなどの塊。 */
sealed interface MdBlock {
    data class Paragraph(val inlines: List<MdInline>) : MdBlock

    data class Heading(val level: Int, val inlines: List<MdInline>) : MdBlock

    /** フェンスのコード。[language] は情報文字列の最初の語（無ければ `text`）。 */
    data class Code(val language: String, val code: String) : MdBlock

    data class Quote(val blocks: List<MdBlock>) : MdBlock

    /**
     * 箇条書き。[tasks] は、チェックの付く項目を含む（Web の `contains-task-list`。印を出さない）。[loose] は、項目のあいだか
     * 項目の中に空行がある（項目の段落に上下の空きを付ける）。
     */
    data class Bullets(val ordered: Boolean, val start: Int, val tasks: Boolean, val loose: Boolean, val items: List<MdItem>) : MdBlock

    data class Table(val aligns: List<MdAlign>, val header: List<List<MdInline>>, val rows: List<List<List<MdInline>>>) : MdBlock

    data object Rule : MdBlock
}

/** 箇条書きの 1 項目。[checked] はチェックの付く項目なら、付いているか。 */
data class MdItem(val checked: Boolean?, val blocks: List<MdBlock>)

enum class MdAlign { None, Left, Center, Right }

/** 段落の中の文字。 */
sealed interface MdInline {
    data class Text(val text: String) : MdInline

    data class Code(val text: String) : MdInline

    data class Strong(val children: List<MdInline>) : MdInline

    data class Emph(val children: List<MdInline>) : MdInline

    data class Strike(val children: List<MdInline>) : MdInline

    /** リンク。[href] は [safeHref] を通したもの。null なら開けない（点線の下線の文字）。 */
    data class Link(val href: String?, val children: List<MdInline>) : MdInline

    /** 画像の代わりのリンク（`画像：説明`）。会話を開いても、ほかのサーバーから何も読まない。 */
    data class ImageLink(val href: String?, val label: String) : MdInline

    /** 改行（1 つの改行も改行にする。remark-breaks）。 */
    data object Break : MdInline
}

/** [inlines] の文字だけ（画像の説明に使う）。 */
fun plainText(inlines: List<MdInline>): String = buildString {
    fun walk(list: List<MdInline>) {
        for (i in list) when (i) {
            is MdInline.Text -> append(i.text)
            is MdInline.Code -> append(i.text)
            is MdInline.Strong -> walk(i.children)
            is MdInline.Emph -> walk(i.children)
            is MdInline.Strike -> walk(i.children)
            is MdInline.Link -> walk(i.children)
            is MdInline.ImageLink -> append(i.label)
            MdInline.Break -> append('\n')
        }
    }
    walk(inlines)
}
