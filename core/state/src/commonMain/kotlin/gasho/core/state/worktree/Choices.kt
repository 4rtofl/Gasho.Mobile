// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

// Web の `apps/web/src/lib/flag.ts` の `useChoices` の、保存の形と読み方の写し（Gasho.Web 26464e6）。
// Web はブラウザーの localStorage に置き、アプリは同じキーで端末の設定に置く（読み書きは画面の側）。

/** ドロワーを絞り込むリポジトリを保存するキー（Web の `App.tsx` の `WORKTREE_REPO_KEY`）。中身は [RepoChoice.key] の JSON の配列。 */
const val WORKTREE_REPO_KEY = "gasho.worktreeRepo"

/**
 * いくつか選べるもの（id）を保存した文字列を読む。中身は JSON の配列。1 つしか選べなかったころに保存した値は、その id
 * だけを選んだものとして読む。null（保存していない）は何も選んでいない。
 */
fun savedChoices(saved: String?): List<String> {
    if (saved == null) return emptyList()
    return parseSaved(saved).stringList() ?: listOf(saved)
}

/** 選んだものを保存する文字列。何も選んでいなければ null（キーを消す）。 */
fun writeChoices(values: List<String>): String? = if (values.isNotEmpty()) jsonOfStrings(values) else null
