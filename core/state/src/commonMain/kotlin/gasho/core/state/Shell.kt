// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.state.worktree.JS_SPACE
import gasho.core.state.worktree.jsTrim

// Web の `lib/shell.ts` の写し（Gasho.Web de26cba）。Claude Code のシェルモード: `!` で始まる入力は、Claude に送らずに、
// セッションのフォルダーでシェルのコマンドとして動く。Claude Code は、コマンドが終わってから、コマンドと出力を 2 つのあなたの発言として
// 記録する（`<bash-input>ls</bash-input>` と `<bash-stdout>…</bash-stdout><bash-stderr>…</bash-stderr>`。失敗したコマンドは、
// 出力のすべてが stderr の方に入る）。gasho-daemon は、それを長ければ切って、そのまま送る。
// JavaScript の正規表現の `$` は入力の終わりだけに当たる。Kotlin の `$` は最後の改行の前にも当たるので、`\z` を使う。
// `\s` は JavaScript と同じ空白（[JS_SPACE]）にする。

private val INPUT_RE = Regex("^[$JS_SPACE]*<bash-input>([\\s\\S]*?)(?:</bash-input>[$JS_SPACE]*)?\\z")
private const val STDOUT_OPEN = "<bash-stdout>"
private const val STDOUT_CLOSE = "</bash-stdout>"

// 標準出力の部分は、標準エラーの部分だけが後ろに続く最後の `</bash-stdout>` で終わる。出力にそのタグが入っていることがある
// （タグの名前を書いたファイルを cat した）。Claude Code は、それをそのまま記録する。
private val OUTPUT_RE = Regex("^([\\s\\S]*)</bash-stdout>[$JS_SPACE]*(?:<bash-stderr>([\\s\\S]*?)(?:</bash-stderr>)?)?\\z")

/** シェルモードのコマンドが出したもの。 */
data class ShellOutput(val stdout: String, val stderr: String)

/** 入力が、Claude Code のシェルモードのコマンドか。 */
fun isShellInput(text: String): Boolean = text.startsWith("!")

/** `!` のあとに何も無いコマンド（Claude Code は動かさない）。 */
fun emptyShellInput(text: String): Boolean = isShellInput(text) && text.substring(1).isBlank()

/** 記録されたシェルモードの入力のコマンド。ほかの文字なら null。 */
fun shellCommand(text: String): String? = INPUT_RE.find(text)?.groupValues?.get(1)

/** 記録されたシェルモードのコマンドの出力。ほかの文字なら null。途中で切られた部分は、そのまま残す。 */
fun shellOutput(text: String): ShellOutput? {
    val t = text.jsTrim()
    if (!t.startsWith(STDOUT_OPEN)) return null
    val rest = t.substring(STDOUT_OPEN.length)
    OUTPUT_RE.find(rest)?.let { m ->
        val stderr = m.groups[2]?.value ?: ""
        return ShellOutput(m.groupValues[1], stderr)
    }
    // 標準出力の部分のあとで切られた（`</bash-stdout><bash-std… (+20 chars)`）か、その中で切られた。
    val end = rest.indexOf(STDOUT_CLOSE)
    return ShellOutput(if (end < 0) rest else rest.substring(0, end), "")
}
