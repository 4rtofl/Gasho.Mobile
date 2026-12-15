// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.GitHubRepo
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// Web の `apps/web/src/lib/remembered-worktrees.ts` の、保存の形と計算の写し（Gasho.Web 26464e6）。
// セッションが無くなった worktree を、外すまでドロワーに残す。Web はブラウザーの localStorage に置き、アプリは同じキーで
// 端末の設定に置く（読み書きは画面の側）。

/** 覚えた worktree を保存するキー。中身は [RememberedWorktree] の JSON の配列。 */
const val REMEMBERED_WORKTREES_KEY = "gasho.worktrees"

/** 覚えておく worktree の数の上限。古いものから落とす。 */
const val MAX_REMEMBERED_WORKTREES = 100

private fun keyOf(r: RememberedWorktree): String = worktreeKey(r.machine, r.path)

/** 文字列か、無いか（Web の `r.repo === undefined || typeof r.repo === "string"`）。null を書いたものは形が違う。 */
private fun JsonObject.optionalString(key: String): Boolean = key !in this || this[key].stringValue() != null

private fun JsonElement.toGitHubRepo(): GitHubRepo? {
    val o = this as? JsonObject ?: return null
    return GitHubRepo(owner = o["owner"].stringValue() ?: return null, name = o["name"].stringValue() ?: return null, url = o["url"].stringValue() ?: return null)
}

/** 保存したものの 1 つを読む。形が違えば null（Web の `valid()`）。 */
private fun JsonElement.toRemembered(): RememberedWorktree? {
    val o = this as? JsonObject ?: return null
    if (!o.optionalString("repo") || !o.optionalString("branch") || !o.optionalString("repoFolder")) return null
    val github = o["github"]?.let { it.toGitHubRepo() ?: return null }
    return RememberedWorktree(
        machine = o["machine"].stringValue() ?: return null,
        path = o["path"].stringValue() ?: return null,
        label = o["label"].stringValue() ?: return null,
        repo = o["repo"].stringValue(),
        subfolders = o["subfolders"].booleanValue() ?: return null,
        branch = o["branch"].stringValue(),
        repoFolder = o["repoFolder"].stringValue(),
        github = github,
    )
}

/** 保存した文字列を読む。形の違うものは除く。保存していない・読めないときは空。 */
fun readRememberedWorktrees(saved: String?): List<RememberedWorktree> {
    val array = parseSaved(saved ?: "[]") as? JsonArray ?: return emptyList()
    return array.mapNotNull { it.toRemembered() }
}

/** 保存する文字列（[MAX_REMEMBERED_WORKTREES] まで）。Web の `rememberedOf` と同じ順にフィールドを書き、無いものは書かない。 */
fun writeRememberedWorktrees(list: List<RememberedWorktree>): String = JsonArray(
    list.take(MAX_REMEMBERED_WORKTREES).map { r ->
        buildJsonObject {
            put("machine", r.machine)
            put("path", r.path)
            put("label", r.label)
            put("subfolders", r.subfolders)
            r.repo?.let { put("repo", it) }
            r.branch?.let { put("branch", it) }
            r.repoFolder?.let { put("repoFolder", it) }
            r.github?.let { g -> put("github", buildJsonObject { put("owner", g.owner); put("name", g.name); put("url", g.url) }) }
        }
    },
).toString()

/**
 * [current] に [items] を覚えさせた次の一覧: 新しいものは先頭に、もう覚えているものは（ブランチを切り替えたときなど）
 * その場で書き換える。同じものは 2 つにしない。何も変わらなければ [current] をそのまま返す（Web はこのとき書かない）。
 * Web の `App.tsx` は、セッションのある worktree の [rememberedOf]（[worktreesByLastUse] に覚えたものを渡さずに作ったもの）を渡す。
 */
fun rememberWorktrees(current: List<RememberedWorktree>, items: List<RememberedWorktree>): List<RememberedWorktree> {
    val updated = LinkedHashMap<String, RememberedWorktree>()
    for (r in current) updated[keyOf(r)] = r
    val added = mutableListOf<RememberedWorktree>()
    var changed = false
    for (r in items) {
        val old = updated[keyOf(r)]
        if (old == null) {
            if (added.none { keyOf(it) == keyOf(r) }) added += r
            changed = true
        } else if (old != r) {
            updated[keyOf(r)] = r
            changed = true
        }
    }
    if (!changed) return current
    return (added + current.map { updated[keyOf(it)] ?: it }).take(MAX_REMEMBERED_WORKTREES)
}

/** worktree をドロワーから外した次の一覧（セッションがあるあいだは、また出る）。Web は変わらなくても書く。 */
fun forgetWorktree(current: List<RememberedWorktree>, machine: String, path: String): List<RememberedWorktree> =
    current.filter { !(it.machine == machine && it.path == path) }.take(MAX_REMEMBERED_WORKTREES)

/** worktree を始めたフォルダー（[launchFolders]）を、worktree の key ごとに保存するキー。子のセッションが無くなっても、親の下に残すため。中身は `[key, フォルダー]` の JSON の配列の配列。 */
const val REMEMBERED_PARENTS_KEY = "gasho.worktreeParents"

/** 覚えておくフォルダーの数の上限。古いものから落とす。 */
const val MAX_REMEMBERED_PARENTS = 300

/** 保存した文字列を読む（保存した順）。形の違うものは除く。保存していない・読めないときは空。 */
fun readRememberedParents(saved: String?): Map<String, String> {
    val array = parseSaved(saved ?: "[]") as? JsonArray ?: return emptyMap()
    val out = LinkedHashMap<String, String>()
    for (e in array) {
        val pair = e as? JsonArray ?: continue
        if (pair.size != 2) continue
        val key = pair[0].stringValue() ?: continue
        val cwd = pair[1].stringValue() ?: continue
        out[key] = cwd
    }
    return out
}

/** 保存する文字列。 */
fun writeRememberedParents(parents: Map<String, String>): String =
    JsonArray(parents.map { (k, cwd) -> JsonArray(listOf(JsonPrimitive(k), JsonPrimitive(cwd))) }).toString()

/**
 * [current] に [folders] を覚えさせた次の一覧: 新しいものと変わったものは後ろに置き、古いものから [MAX_REMEMBERED_PARENTS]
 * を超えた分を落とす。何も変わらなければ [current] をそのまま返す（Web はこのとき書かない）。
 */
fun rememberParents(current: Map<String, String>, folders: Map<String, String>): Map<String, String> {
    val changed = folders.entries.filter { (k, cwd) -> current[k] != cwd }
    if (changed.isEmpty()) return current
    val next = LinkedHashMap(current)
    for ((k, cwd) in changed) {
        next.remove(k)
        next[k] = cwd
    }
    return next.entries.toList().takeLast(MAX_REMEMBERED_PARENTS).associate { it.key to it.value }
}
