// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Web の `apps/web/src/lib/session-list-prefs.ts` の、worktree の入れ子の設定（`useNestingPrefs`・`setNesting`・`foldParent`）
// の保存の形と計算の写し（Gasho.Web 26464e6）。Web はブラウザーの localStorage に置き、アプリは同じキーで端末の設定に置く
// （読み書きは画面の側）。同じファイルのプラグインの一覧と分け方の設定は、アプリではプラグインを動かさないので写さない。

/** worktree を始めた worktree の下に入れるか（`WorktreeNesting.kt`）と、畳んだ親を保存するキー。中身は `{"on":…,"folded":[…]}`。 */
const val NESTING_KEY = "gasho.worktreeNesting"

/** 覚えておく畳んだ親の数の上限。古いものから落とす。 */
const val MAX_FOLDED_PARENTS = 200

data class NestingPrefs(
    /** 入れ子にするか。ここで切らない限り入れ子にする。 */
    val on: Boolean = true,
    /** 畳んだ親の key（[worktreeKey]）。 */
    val folded: List<String> = emptyList(),
)

/** 保存した文字列を読む。保存していない・読めない・形が違うときは既定（入れ子にする、畳んだ親は無い）。 */
fun readNestingPrefs(saved: String?): NestingPrefs {
    val v = parseSaved(saved ?: "null") as? JsonObject ?: return NestingPrefs()
    return NestingPrefs(on = v["on"].booleanValue() != false, folded = v["folded"].stringList().orEmpty())
}

/** 保存する文字列。 */
fun writeNestingPrefs(prefs: NestingPrefs): String =
    JsonObject(mapOf("on" to JsonPrimitive(prefs.on), "folded" to JsonArray(prefs.folded.map(::JsonPrimitive)))).toString()

/** 入れ子にするかを変えた次の設定。変わらなければ [now] をそのまま返す（Web はこのとき書かない）。 */
fun setNesting(now: NestingPrefs, on: Boolean): NestingPrefs = if (now.on != on) now.copy(on = on) else now

/** 親を畳んだ・開いた次の設定。畳んだ親は後ろに足し、[MAX_FOLDED_PARENTS] を超えた古いものを落とす。Web は変わらなくても書く。 */
fun foldParent(now: NestingPrefs, key: String, folded: Boolean): NestingPrefs {
    val rest = now.folded.filter { it != key }
    return now.copy(folded = if (folded) (rest + key).takeLast(MAX_FOLDED_PARENTS) else rest)
}
