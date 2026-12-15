// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import gasho.core.protocol.SkillInfo

// Web の `lib/slash.ts` の写し（Gasho.Web de26cba）。入力欄の `/` の候補: 文字が「/」と名前の始めだけのあいだ、セッションの
// Claude Code のスキルとコマンドのうち、その名前になりうるものを、Claude Code の `/` のメニューと同じように出す。

/** 文字がまだコマンドの名前だけ（後ろに何も無い）のあいだ、「/」の後ろ。ほかの文字では null。 */
internal fun slashQuery(text: String): String? = Regex("^/(\\S*)$").find(text)?.groupValues?.get(1)

/** 打った名前がなりうるコマンドと、その名前のどこに打った文字があるか（下線を引く所）。 */
internal data class SlashMatch(val command: SkillInfo, val at: Int)

/**
 * 名前が打った文字で始まるコマンド、次に名前の一部（「:」「-」「_」の後ろ）が打った文字で始まるもの（「review」で
 * 「impl-review」、「beer」で「anthropic-skills:beer-style」）。大文字と小文字は区別しない。それぞれの中は、最後の「:」の後ろの
 * 名前の順（プラグインや claude.ai のスキル「anthropic-skills:…」が、ほかの前に固まらず、間に入る）。
 */
internal fun matchSlash(commands: List<SkillInfo>, query: String): List<SlashMatch> {
    val q = query.lowercase()
    val found = commands.mapNotNull { command ->
        val name = command.name.lowercase()
        if (name.startsWith(q)) return@mapNotNull Triple(command, 0, 0)
        Regex("[:_-]").findAll(name).firstNotNullOfOrNull { sep ->
            val at = sep.range.first + 1
            if (name.startsWith(q, at)) Triple(command, at, 1) else null
        }
    }
    fun order(c: SkillInfo) = c.name.substring(c.name.lastIndexOf(':') + 1) + "\u0000" + c.name
    return found
        .sortedWith(compareBy<Triple<SkillInfo, Int, Int>> { it.third }.thenBy { order(it.first) })
        .map { (command, at) -> SlashMatch(command, at) }
}
