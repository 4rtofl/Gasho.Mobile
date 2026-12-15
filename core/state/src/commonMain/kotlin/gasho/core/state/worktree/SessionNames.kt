// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

// Web の `apps/web/src/lib/session-names.ts` の写し（Gasho.Web 26464e6）。Gasho から始めたセッションの名前を、gasho-daemon と
// Gasho サーバーと同じく確かめる: 1 行で、60 文字まで。Claude Code の /rename は、行の残りを名前にする。ドロワーの worktree の
// 名前の変更のダイアログも、同じ決まりで確かめる。

const val MAX_SESSION_NAME = 60

/** 名前を使えない理由。使えるなら null。前後の空白は数えない。 */
fun nameProblem(name: String): String? {
    val trimmed = name.jsTrim()
    if (trimmed.isEmpty()) return "名前を入れてください。"
    if (trimmed.length > MAX_SESSION_NAME) return "名前は${MAX_SESSION_NAME}文字までです。"
    if (trimmed.any { it.isISOControl() }) return "名前に改行や制御文字は使えません。"
    return null
}

/** 別の名前を入れなければフォークに付く名前: セッションの名前に「 のフォーク」を付けたもの（gasho-daemon が付けるのと同じ）。 */
fun forkName(of: String): String {
    val suffix = " のフォーク"
    return "${of.take(MAX_SESSION_NAME - suffix.length).jsTrimEnd()}$suffix"
}
