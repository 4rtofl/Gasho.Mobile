// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import gasho.core.protocol.SkillInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 入力欄の `/` の候補（Web の `test/slash.test.ts` の写し）。 */
class SlashTest {
    @Test
    fun スラッシュの候補は_名前の始めの一致を先に_最後の_コロン_の後ろの名前の順に出す() {
        val skills = listOf("impl-review", "review", "anthropic-skills:beer-style", "pr-draft", "anthropic-skills:review-x").map { SkillInfo(it) }
        assertEquals(listOf("review" to 0, "impl-review" to 5, "anthropic-skills:review-x" to 17), matchSlash(skills, "Rev").map { it.command.name to it.at })
        assertEquals("pr", slashQuery("/pr"))
        assertNull(slashQuery("/pr draft"))
    }
}
