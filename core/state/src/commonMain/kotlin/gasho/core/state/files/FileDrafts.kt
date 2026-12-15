// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.files

import gasho.core.protocol.MachineInfo
import gasho.core.state.FileKey
import gasho.core.state.worktree.movedSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// Web の `lib/file-drafts.ts` の写し（Gasho.Web de26cba）。ファイルのパネルで書いているもの。アプリを開いているあいだ
// ファイルごとに残すので、ほかのファイル・パネル・セッションへ行って戻っても、書いたとおりに残っている。端末には置かない。

/** ファイルの改行（`Eol`）。 */
enum class Eol(val text: String) { Lf("\n"), CrLf("\r\n") }

/** ファイルのパネルで書いているファイル（`FileDraft`）。 */
data class FileDraft(
    /** 入力欄の文字（改行は `\n`、BOM は無し）。 */
    val value: String,
    /** 書き始めたとき（か最後に保存したとき）の文字。[value] と違うあいだは、保存していない。 */
    val original: String,
    /** その版のファイルの hash。保存はこの版の上にだけ書く（file.write の `baseHash`）。 */
    val baseHash: String?,
    /** 保存するときに戻す改行と BOM。 */
    val eol: Eol,
    val bom: Boolean,
)

/** 保存していない変更があるか。 */
val FileDraft?.isDirty: Boolean get() = this != null && value != original

/** 書いているファイルの下書き。アプリに 1 つ持つ。 */
class FileDrafts {
    private val mutable = MutableStateFlow<Map<FileKey, FileDraft>>(emptyMap())
    val drafts: StateFlow<Map<FileKey, FileDraft>> = mutable.asStateFlow()

    operator fun get(key: FileKey): FileDraft? = mutable.value[key]

    /** 下書きを始める・変える。null なら捨てる。 */
    operator fun set(key: FileKey, draft: FileDraft?) {
        mutable.update { if (draft == null) it - key else it + (key to draft) }
    }

    /**
     * /clear のあとセッションは新しい id で続く（[movedSession]）: そのセッションで書いているファイルも、開いていないものも移す
     * （Web の `lib/store.ts` の `moveDrafts` の `moveFileDrafts`）。
     */
    fun moveDrafts(machines: List<MachineInfo>) {
        for (m in machines) {
            for (id in m.sessions.flatMap { it.previousSessionIds.orEmpty() }.toSet()) {
                val to = movedSession(m, id) ?: continue
                mutable.update { all ->
                    val moving = all.filterKeys { it.machine == m.id && it.sessionId == id }
                    if (moving.isEmpty()) all else all - moving.keys + moving.mapKeys { (k, _) -> k.copy(sessionId = to.sessionId) }
                }
            }
        }
    }
}
