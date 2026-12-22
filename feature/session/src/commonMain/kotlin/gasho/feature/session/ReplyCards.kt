// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import gasho.core.protocol.ReplyCard

// 返答の G2RUSL の札（4rtofl/Gasho.Epic#1460）。返答には `[g2:6tqf2d]` だけの行があり、gasho-daemon が、その札の描いた姿の文を
// 付けて送ってくる（[ReplyCard]）。アプリは動く部品を描かず、札の行の代わりにこの文を出す。

/** 返答を札の行で分けたもの。 */
sealed interface ReplyPart {
    /** Markdown の文。 */
    data class Text(val text: String) : ReplyPart

    /** 札の行。[words] は描いた姿の文で、1 行目が題。 */
    data class Card(val words: String) : ReplyPart
}

private const val TICKET_START = "[g2:"
private const val TICKET_END = "]"

/** コードの囲みの始まりの行。箇条書きや引用の中の囲みは、前にその記号が付く。「```a```」は文中のコードなので、囲みではない。 */
private val FENCE_START = Regex("^(?:\\s|>|[-*+]\\s|\\d{1,9}[.)]\\s)*(`{3,}(?=[^`]*$)|~{3,})")
private val FENCE_END = Regex("^[\\s>]*(`{3,}|~{3,})\\s*$")

/**
 * [text] を、[cards] の付いた札の行で分ける。札は、前後の空白を除いて `[g2:<ticket>]` だけの行で、コードの囲みの中は除く。
 * [cards] に無い札と、描いた姿の文が空の札は、行のまま文に残す。替える札が無ければ、[text] をそのまま 1 つの文で返す。
 */
fun replyParts(text: String, cards: List<ReplyCard>?): List<ReplyPart> {
    val whole = listOf(ReplyPart.Text(text))
    val words = cards.orEmpty().filter { it.words.isNotBlank() }.associate { it.ticket to it.words }
    if (words.isEmpty() || TICKET_START !in text) return whole

    val parts = mutableListOf<ReplyPart>()
    val lines = mutableListOf<String>()
    fun flush() {
        if (lines.any { it.isNotBlank() }) parts += ReplyPart.Text(lines.joinToString("\n"))
        lines.clear()
    }
    // 開いている囲みの記号（「```」など）。
    var fence: String? = null
    for (line in text.lineSequence()) {
        val open = fence
        if (open != null) {
            val end = FENCE_END.find(line)?.groupValues?.get(1)
            if (end != null && end[0] == open[0] && end.length >= open.length) fence = null
            lines += line
            continue
        }
        val found = ticketOf(line)?.let(words::get)
        if (found != null) {
            flush()
            parts += ReplyPart.Card(found)
        } else {
            fence = FENCE_START.find(line)?.groupValues?.get(1)
            lines += line
        }
    }
    flush()
    return if (parts.any { it is ReplyPart.Card }) parts else whole
}

/** 札だけの行なら、その札。 */
private fun ticketOf(line: String): String? {
    val s = line.trim()
    return if (s.startsWith(TICKET_START) && s.endsWith(TICKET_END)) s.substring(TICKET_START.length, s.length - TICKET_END.length) else null
}
