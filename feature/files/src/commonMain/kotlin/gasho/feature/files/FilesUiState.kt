// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.files

import gasho.core.protocol.DirEntry
import gasho.core.protocol.DirEntryKind
import gasho.core.protocol.FileContent
import gasho.core.state.AppState
import gasho.core.state.FileKey
import gasho.core.state.files.Eol
import gasho.core.state.files.FileDraft
import gasho.core.state.files.isDirty
import gasho.core.state.format.clockTime
import gasho.core.state.format.relativeTime
import gasho.core.state.panel.panelMissingText
import gasho.core.state.panel.panelSession
import gasho.core.state.worktree.basename
import kotlinx.datetime.TimeZone

// Web の `views/files.tsx` の写し（Gasho.Web de26cba）。セッションのフォルダーの中のフォルダーとファイルを、セッションの
// パネルに出す。読み書きは gasho-daemon が working server で、セッションのフォルダーの中だけで行う。

/** パネルを出すセッション（題の下の場所、working server の名前とつながっているか、セッションのフォルダーの名前）。 */
data class PanelPlace(val subtitle: String, val machineName: String, val online: Boolean, val root: String)

/** フォルダーの中のもの 1 つ（`EntryRow`）。 */
data class EntryUi(
    val name: String,
    /** セッションのフォルダーからの場所。 */
    val path: String,
    val icon: EntryIcon,
    /** 開けない理由（フォルダーの外を指すリンク・リンク切れ・開けないもの）。開けるなら null。 */
    val why: String?,
    /** ファイルの大きさ（「2.3 KB」）。 */
    val size: String?,
    /** ファイルの更新（「2 時間前」）。 */
    val time: String?,
    /** 書いていて保存していない変更がある。 */
    val unsaved: Boolean,
)

enum class EntryIcon { Folder, FolderLink, File, FileLink, Image, Other }

/** フォルダーのパネル（`FolderPanel`）。 */
sealed interface FolderUiState {
    data class Missing(val text: String) : FolderUiState

    data class Shown(
        val place: PanelPlace,
        /** 出しているフォルダー（`""` はセッションのフォルダー）。 */
        val path: String,
        val loading: Boolean,
        val error: String?,
        /** 読めた中身。まだ読めていなければ null。 */
        val entries: List<EntryUi>?,
        val truncated: Boolean,
        /** 「12:00 に読み込み」。 */
        val loadedAt: String?,
    ) : FolderUiState
}

/** ファイルの出し方（`shows`）: Markdown と SVG は、文字のほかに表示したものでも出す。 */
enum class FileShows { Markdown, Svg }

/** ファイルのパネル（`FilePanel`）。 */
sealed interface FileUiState {
    data class Missing(val title: String, val text: String) : FileUiState

    data class Shown(
        val place: PanelPlace,
        val path: String,
        val name: String,
        val loading: Boolean,
        val error: String?,
        /** 読めたファイル。まだ読めていなければ null。 */
        val file: FileContent?,
        /** 大きさ・更新・行の数（「178 B」「更新 1 時間前」「6 行」）。 */
        val size: String?,
        val updated: String?,
        val lines: String?,
        /** 改行が CRLF のファイル。 */
        val crlf: Boolean,
        val shows: FileShows?,
        /** 書いているもの。書いていなければ null。 */
        val draft: FileDraft?,
        /** 書き始めたあとで読み直したファイルが、書き始めた版と違う。 */
        val stale: Boolean,
        val wrap: Boolean,
        val source: Boolean,
    ) : FileUiState {
        val dirty: Boolean get() = draft.isDirty
    }
}

private fun place(state: AppState, machine: String, sessionId: String): PanelPlace? {
    val (m, s) = panelSession(state, machine, sessionId) ?: return null
    return PanelPlace("${m.name} · ${s.cwd}", m.name, m.connected, basename(s.cwd))
}

/** 読み込んだ時刻（Web の `toLocaleTimeString("ja-JP", { hour: "2-digit", minute: "2-digit" })`）。 */
internal fun loadedAt(at: Long?, zone: TimeZone): String? = at?.let { "${clockTime(it, zone)} に読み込み" }

/** フォルダー [path] のパネルに出すもの。[drafts] は書いているファイル（「未保存」を付ける）。 */
fun folderUiState(state: AppState, machine: String, sessionId: String, path: String, drafts: Map<FileKey, FileDraft>, now: Long, zone: TimeZone): FolderUiState {
    val place = place(state, machine, sessionId) ?: return FolderUiState.Missing(panelMissingText(state, machine))
    val d = state.dirs[FileKey(machine, sessionId, path)]
    val dir = d?.dir
    return FolderUiState.Shown(
        place = place,
        path = path,
        loading = d?.loading == true,
        error = d?.error,
        entries = dir?.entries?.map { e ->
            val p = joinPath(path, e.name)
            entryUi(e, p, now, zone, unsaved = drafts[FileKey(machine, sessionId, p)].isDirty)
        },
        truncated = dir?.truncated == true,
        loadedAt = loadedAt(d?.at, zone),
    )
}

private fun entryUi(e: DirEntry, path: String, now: Long, zone: TimeZone, unsaved: Boolean): EntryUi {
    val link = e.link == true
    val icon = when (e.kind) {
        DirEntryKind.Dir -> if (link) EntryIcon.FolderLink else EntryIcon.Folder
        DirEntryKind.File -> if (link) EntryIcon.FileLink else if (isImageName(e.name)) EntryIcon.Image else EntryIcon.File
        else -> EntryIcon.Other
    }
    // 開けないものは、そのわけを言う。
    val why = when {
        e.outside == true -> "フォルダーの外"
        e.kind != DirEntryKind.Dir && e.kind != DirEntryKind.File -> if (link) "リンク切れ" else "開けません"
        else -> null
    }
    val file = why == null && e.kind == DirEntryKind.File
    return EntryUi(
        name = e.name,
        path = path,
        icon = icon,
        why = why,
        size = e.size?.takeIf { file }?.let(::formatBytes),
        time = e.mtime?.takeIf { file && e.size != null }?.let { relativeTime(it, now, zone) },
        unsaved = unsaved,
    )
}

/** ファイル [path] のパネルに出すもの。[draft] は書いているもの、[wrap]・[source] は端末で選んだもの。 */
fun fileUiState(
    state: AppState,
    machine: String,
    sessionId: String,
    path: String,
    draft: FileDraft?,
    wrap: Boolean,
    source: Boolean,
    now: Long,
    zone: TimeZone,
): FileUiState {
    val name = baseName(path)
    val place = place(state, machine, sessionId) ?: return FileUiState.Missing(name, panelMissingText(state, machine))
    val f = state.files[FileKey(machine, sessionId, path)]
    val file = f?.file
    val text = file?.text
    return FileUiState.Shown(
        place = place,
        path = path,
        name = name,
        loading = f?.loading == true,
        error = f?.error,
        file = file,
        size = file?.let { formatBytes(it.size) },
        updated = file?.let { "更新 ${relativeTime(it.mtime, now, zone)}" },
        lines = text?.let { "${lineCount(it)} 行" },
        crlf = text != null && toEditable(text).eol == Eol.CrLf,
        shows = when {
            isMarkdown(path) -> FileShows.Markdown
            isSvg(path) -> FileShows.Svg
            else -> null
        },
        draft = draft,
        stale = draft != null && file?.hash != null && draft.baseHash != null && file.hash != draft.baseHash,
        wrap = wrap,
        source = source,
    )
}
