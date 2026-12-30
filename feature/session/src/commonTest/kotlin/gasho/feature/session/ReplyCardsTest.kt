// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import gasho.core.protocol.ReplyCard
import kotlin.test.Test
import kotlin.test.assertEquals

/** 返答を、文と、G2RUSL の札の行に分ける（4rtofl/Gasho.Epic#1460）。 */
class ReplyCardsTest {
    private val gear = ReplyCard(ticket = "6tqf2d", source = "<Card/>", words = "歯車の比\n歯数：12")
    private val plan = ReplyCard(ticket = "abc123", source = "<Card/>", words = "どの案で進めますか")

    private fun text(s: String) = ReplyPart.Text(s)

    private fun card(c: ReplyCard) = ReplyPart.Card(c.words)

    @Test
    fun 札だけの行を_付いてきた文に替え_前後の文を残す() {
        assertEquals(
            listOf(text("比で決まります。\n"), card(gear), text("\n動かしてみてください。")),
            replyParts("比で決まります。\n\n[g2:6tqf2d]\n\n動かしてみてください。", listOf(gear)),
        )
        // 空行を挟まない札、行の端の空白、CRLF。
        assertEquals(listOf(text("前"), card(gear), text("後")), replyParts("前\n[g2:6tqf2d]\n後", listOf(gear)))
        assertEquals(listOf(text("前"), card(gear)), replyParts("前\r\n  [g2:6tqf2d]\t\r\n", listOf(gear)))
        assertEquals(listOf(card(gear)), replyParts("[g2:6tqf2d]", listOf(gear)))
    }

    @Test
    fun 札が_2_つあれば_それぞれの文に替える_同じ札が_2_度出ても替える() {
        assertEquals(
            listOf(card(plan), text("と"), card(gear), card(plan)),
            replyParts("[g2:abc123]\nと\n[g2:6tqf2d]\n\n[g2:abc123]", listOf(gear, plan)),
        )
    }

    @Test
    fun 文の付いていない札は_行のまま残す() {
        val reply = "前\n\n[g2:zzzzzz]\n\n後"
        assertEquals(listOf(text(reply)), replyParts(reply, null))
        assertEquals(listOf(text(reply)), replyParts(reply, emptyList()))
        assertEquals(listOf(text(reply)), replyParts(reply, listOf(gear)))
        // 文が空の札も、題が無いので行のまま。
        assertEquals(listOf(text("[g2:6tqf2d]")), replyParts("[g2:6tqf2d]", listOf(gear.copy(words = " \n"))))
        // 付いている札だけを替える。
        assertEquals(listOf(text("[g2:zzzzzz]"), card(gear)), replyParts("[g2:zzzzzz]\n[g2:6tqf2d]", listOf(gear)))
    }

    @Test
    fun 札だけでない行と_崩れた札は_そのまま() {
        for (reply in listOf("札は [g2:6tqf2d] です", "`[g2:6tqf2d]`", "[g2:6tqf2d", "g2:6tqf2d]", "[g2:]", "[g2:6TQF2D]", "- [g2:6tqf2d]")) {
            assertEquals(listOf(text(reply)), replyParts(reply, listOf(gear)), reply)
        }
    }

    @Test
    fun コードの囲みの中の札は_そのまま() {
        for (reply in listOf(
            "```\n[g2:6tqf2d]\n```",
            "~~~text\n[g2:6tqf2d]\n~~~",
            // 短い囲みと別の記号では閉じない。
            "````\n```\n[g2:6tqf2d]\n````",
            "```\n~~~\n[g2:6tqf2d]\n```",
            // 書いている途中の、閉じていない囲み。
            "```\n[g2:6tqf2d]",
            // 箇条書きと引用の中の囲み。
            "1. 例\n   ```\n   [g2:6tqf2d]\n   ```",
            "- ```\n  [g2:6tqf2d]\n  ```",
        )) {
            assertEquals(listOf(text(reply)), replyParts(reply, listOf(gear)), reply)
        }
        // 囲みを閉じたあとの札は替える。
        assertEquals(listOf(text("```\na\n```"), card(gear)), replyParts("```\na\n```\n[g2:6tqf2d]", listOf(gear)))
        assertEquals(listOf(text("- ```\n  a\n  ```"), card(gear)), replyParts("- ```\n  a\n  ```\n[g2:6tqf2d]", listOf(gear)))
        // 文中のコード（1 行の「```」）は囲みではない。
        assertEquals(listOf(text("```a```"), card(gear)), replyParts("```a```\n[g2:6tqf2d]", listOf(gear)))
    }

    @Test
    fun 札の無い返答は_書いたままの_1_つの文() {
        for (reply in listOf("", "\n", "前\r\n\r\n後\n", "- a\n- b\n\n```kotlin\nval a = 1\n```\n")) {
            assertEquals(listOf(text(reply)), replyParts(reply, null))
            assertEquals(listOf(text(reply)), replyParts(reply, listOf(gear)))
        }
    }
}
