// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.client.SentResult
import gasho.core.protocol.CommandResult
import gasho.core.protocol.SessionCommand
import gasho.core.state.AppStore
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// Web の `lib/folders.ts` の写し（Gasho.Web de26cba）。新しいセッションの欄と clone のダイアログで作るフォルダーと clone するリポジトリの名前、
// clone 先のフォルダー（gasho-daemon の folders.ts と同じ決まり）と、セッションを始めるフォルダーの候補。Web の正規表現は、
// iOS（Kotlin/Native）で文字の組の読み方が JVM と違うことがあるので、1 文字ずつ見る処理にした。

/** clone の答えを待つ時間。gasho-daemon は 10 分で clone を止めるので、それより少し長い。 */
val CLONE_WAIT = 660_000.milliseconds

/** フォルダーを作る答えを待つ時間（Gasho サーバーより少し長い）。 */
private val FOLDER_WAIT = 20.seconds

/** リポジトリを登録・解除する答えを待つ時間（Gasho サーバーより少し長い）。 */
private val REPO_WAIT = 20.seconds

/** [name] が新しいフォルダーの名前にならない理由。なれば null。パスでなく、1 つのフォルダーの名前。 */
fun folderNameProblem(name: String): String? = when {
    name.isEmpty() -> "フォルダーの名前を入れてください。"
    name != name.jsTrim() -> "フォルダーの名前の前後に空白は使えません。"
    name == "." || name == ".." -> "この名前は使えません。"
    '/' in name -> "フォルダーの名前に / は使えません。"
    name.any { it.code < 0x20 || it.code in 0x7f..0x9f } -> "フォルダーの名前に改行や制御文字は使えません。"
    name.startsWith("-") -> "「-」で始まる名前は使えません。"
    name.encodeToByteArray().size > 255 -> "フォルダーの名前が長すぎます。"
    else -> null
}

/** [repo] を `gh repo clone` で clone できない理由。できれば null。 */
fun repoProblem(repo: String): String? = when {
    repo.jsTrim().isEmpty() -> "clone するリポジトリを入れてください。"
    repo.length > 300 -> "リポジトリの指定が長すぎます。"
    repo.startsWith("-") || !isRepoForm(repo) || repo.split('/', ':').any { it == "." || it == ".." } ->
        "リポジトリは「owner/name」か、GitHub のリポジトリの URL で指定してください。"
    else -> null
}

/** 名前を指定しないとき、[repo] の clone が入るフォルダー: リポジトリの名前から「.git」を除いたもの。 */
fun repoFolderName(repo: String): String? {
    val last = repo.trimEnd('/').split('/', ':').last()
    val name = if (last.endsWith(".git", ignoreCase = true)) last.dropLast(4) else last
    return name.takeIf { it.isNotEmpty() && folderNameProblem(it) == null }
}

/** フォルダー [parent] の中のフォルダー [name]。 */
fun childPath(parent: String, name: String): String = "${parent.trimEnd('/')}/$name"

/** [repo] を、[parent] の中のフォルダー [name]（空ならリポジトリの名前）に clone できない理由。できれば null。 */
fun cloneProblem(parent: String, repo: String, name: String): String? {
    repoProblem(repo)?.let { return it }
    return when {
        parent.isEmpty() -> "clone 先のフォルダーを入れてください。"
        !parent.startsWith("/") -> "clone 先のフォルダーを絶対パスで入れてください。"
        name.isNotEmpty() -> folderNameProblem(name)
        repoFolderName(repo) != null -> null
        else -> "フォルダーの名前を入れてください。"
    }
}

/** [repo] の clone が入る所（分かっているところまで）。[parent] が絶対パスになるまでは null。 */
fun clonePath(parent: String, repo: String, name: String): String? =
    if (parent.startsWith("/")) childPath(parent, name.ifEmpty { null } ?: repoFolderName(repo) ?: "…") else null

/**
 * セッションを始めるフォルダーの候補: Claude Code が信頼しているもの、それを入れているフォルダー（新しいフォルダーや clone を
 * 置ける所。そこで始めるときは Claude Code が先に聞く）、この欄で作ったもの。2 段下のフォルダー（`/Users/rg` のような
 * ホームのフォルダー）は、入れているフォルダーとしては出さない（Claude Code はホームのフォルダーを信頼したままにせず、毎回聞く）。
 */
fun folderChoices(trusted: List<String>, made: List<String> = emptyList(), withHolders: Boolean = true): List<String> {
    val holders = if (withHolders) trusted.mapNotNull { dir -> parentOf(dir)?.takeIf { segments(it).size >= 3 } } else emptyList()
    return (trusted + holders + made).distinct().sorted()
}

/** working server の [parent] の中に、フォルダー [name] を作る。答えの `path` が作ったフォルダー。 */
suspend fun createFolder(store: AppStore, machine: String, parent: String, name: String): CommandResult =
    store.sendCommand(machine, SessionCommand.FolderCreate(parent, name), FOLDER_WAIT).result

/**
 * working server の [parent] の中に、[repo] を clone する（[name] が null ならリポジトリの名前のフォルダー）。答えの `path` が
 * clone したフォルダー。途中で Gasho サーバーとの接続が切れたら、結果が分からない（[SentResult.unknown]）。working server では
 * clone が続いていることがある。
 */
suspend fun cloneRepo(store: AppStore, machine: String, parent: String, repo: String, name: String?): SentResult =
    store.sendCommand(machine, SessionCommand.RepoClone(parent, repo, name), CLONE_WAIT)

/** working server に、フォルダー [path] のリポジトリを登録する（worktree のフォルダーや、worktree を並べた親フォルダーでもよい）。 */
suspend fun registerRepo(store: AppStore, machine: String, path: String): SentResult =
    store.sendCommand(machine, SessionCommand.RepoRegister(path), REPO_WAIT)

/** working server に登録したリポジトリ [path] を解除する。 */
suspend fun unregisterRepo(store: AppStore, machine: String, path: String): SentResult =
    store.sendCommand(machine, SessionCommand.RepoUnregister(path), REPO_WAIT)

private fun segments(dir: String): List<String> = dir.split('/').filter { it.isNotEmpty() }

/** [dir] を入れているフォルダー。`/` と、そのすぐ下のフォルダーなら null。 */
private fun parentOf(dir: String): String? {
    val parts = segments(dir)
    return if (parts.size >= 2) "/" + parts.dropLast(1).joinToString("/") else null
}

/** `[A-Za-z0-9_.-]+` */
private fun isSegment(s: String): Boolean = s.isNotEmpty() && s.all { it.isAsciiLetterOrDigit() || it == '_' || it == '.' || it == '-' }

/** `[A-Za-z0-9.-]+` */
private fun isHost(s: String): Boolean = s.isNotEmpty() && s.all { it.isAsciiLetterOrDigit() || it == '.' || it == '-' }

private fun Char.isAsciiLetterOrDigit(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

/** `gh repo clone` に渡せる形: 「name」「owner/name」「host/owner/name」、https の URL、SSH のアドレス。 */
private fun isRepoForm(repo: String): Boolean {
    // `^seg(/seg){0,2}$`
    val parts = repo.split('/')
    if (parts.size in 1..3 && parts.all(::isSegment)) return true
    // `^https://host(:port)?/seg/seg/?$`
    if (repo.startsWith("https://")) {
        val rest = repo.removePrefix("https://").let { if (it.endsWith("/")) it.dropLast(1) else it }.split('/')
        if (rest.size == 3 && isSegment(rest[1]) && isSegment(rest[2])) {
            val host = rest[0].substringBefore(':')
            val port = if (':' in rest[0]) rest[0].substringAfter(':') else null
            if (isHost(host) && (port == null || (port.isNotEmpty() && port.all { it in '0'..'9' }))) return true
        }
        return false
    }
    // `^(ssh://)?git@host[:/]seg/seg$`
    val ssh = repo.removePrefix("ssh://")
    if (!ssh.startsWith("git@")) return false
    val afterAt = ssh.removePrefix("git@")
    val cut = afterAt.indexOfFirst { it == ':' || it == '/' }
    if (cut <= 0) return false
    val tail = afterAt.substring(cut + 1).split('/')
    return isHost(afterAt.substring(0, cut)) && tail.size == 2 && tail.all(::isSegment)
}
