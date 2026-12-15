// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable

// セッションのリポジトリ（ブランチのグラフ）と、フォルダーの中のファイル。

/** commit を指すブランチかタグ（`GitRef`）。 */
@Serializable
data class GitRef(
    val name: String,
    val kind: GitRefKind,
)

@Serializable
data class GitCommit(
    val hash: String,
    val parents: List<String>,
    val subject: String,
    val author: String,
    val at: RoundedLong,
    val refs: List<GitRef>,
)

@Serializable
data class GitBranch(
    val name: String,
    val remote: Boolean,
    val hash: String,
    val upstream: String? = null,
    val ahead: RoundedInt? = null,
    val behind: RoundedInt? = null,
    val upstreamGone: Boolean? = null,
)

/** セッションのリポジトリのブランチと最近の履歴（`GitGraph`）。 */
@Serializable
data class GitGraph(
    val root: String,
    val head: String? = null,
    val headHash: String? = null,
    val branches: List<GitBranch>,
    val commits: List<GitCommit>,
    val truncated: Boolean,
    val changes: Changes? = null,
    val github: GitHubRepo? = null,
) {
    /** セッションのフォルダーの、commit していない変更の数。 */
    @Serializable
    data class Changes(val staged: RoundedInt, val unstaged: RoundedInt, val untracked: RoundedInt)
}

/** セッションのフォルダーの中のフォルダーにあるもの（`DirEntry`）。 */
@Serializable
data class DirEntry(
    val name: String,
    val kind: DirEntryKind,
    val size: RoundedLong? = null,
    val mtime: RoundedLong? = null,
    val link: Boolean? = null,
    val outside: Boolean? = null,
)

/** フォルダーの中身（`DirListing`）。`path` はセッションのフォルダーからの `/` 区切り（そのものは `""`）。 */
@Serializable
data class DirListing(
    val path: String,
    val entries: List<DirEntry>,
    val truncated: Boolean,
)

/** 書いたばかりのテキストのファイル（`FileStamp`）。 */
@Serializable
data class FileStamp(
    val hash: String,
    val size: RoundedLong,
    val mtime: RoundedLong,
)

/** gasho-daemon が読んだファイル（`FileContent`）。 */
@Serializable
data class FileContent(
    val path: String,
    val size: RoundedLong,
    val mtime: RoundedLong,
    val hash: String? = null,
    val text: String? = null,
    val image: Image? = null,
    val binary: Boolean? = null,
    val tooLarge: Boolean? = null,
    val writable: Boolean,
) {
    /** 画像の種類と、base64 にしたデータ。 */
    @Serializable
    data class Image(val mime: String, val data: String)
}
