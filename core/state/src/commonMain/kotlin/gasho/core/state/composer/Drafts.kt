// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.composer

import gasho.core.protocol.EffortLevel
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionModel
import gasho.core.state.SessionKey
import gasho.core.state.worktree.movedSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

// Web の `lib/drafts.ts` と `components/ui/prompt-input.tsx` の `PromptDraft` の写し（Gasho.Web de26cba）。セッションごとの入力欄の
// 中身を、アプリが動いているあいだ持つ。ほかの画面へ行って戻っても（ほかのセッション・ホーム・パネル）、入力欄は離れたときのまま。
// 書いている文字、添付したファイル、前に送った文字、送るときに切り替えるモデル・Effort・Ultracode、結果が来なかった発言。
// 端末の記憶にだけ持つ（アプリを終えたら消える）。

/** 入力欄に添付したファイル（Web の `PromptAttachment`）。中身は、送るまで端末の記憶に持つ。 */
class Attachment(
    val id: String,
    val name: String,
    val size: Long,
    /** MIME の種類（分からなければ空）。 */
    val type: String,
    val bytes: ByteArray,
    /** 同じファイルを 2 度添付しないために比べる、ファイルを変えた時刻（分からなければ null）。 */
    val lastModified: Long? = null,
) {
    /** 同じファイルか（名前・大きさ・変えた時刻が同じ）。 */
    fun sameFile(other: Attachment): Boolean = name == other.name && size == other.size && lastModified == other.lastModified
}

/** 入力欄で選んだ、次の発言を送るときに（このセッションだけ）切り替えるもの。 */
data class Picks(
    val model: SessionModel? = null,
    val effort: EffortLevel? = null,
    val ultracode: Boolean? = null,
    val fast: Boolean? = null,
)

/**
 * 入力欄から送ったが、結果が来なかった発言（先に Gasho サーバーとの接続が切れた）。セッションに打ち込まれたかもしれないので、
 * 頼まれたときだけ入力欄に戻す。
 */
data class Unsent(
    val id: String,
    /** 入力欄にまだ戻していない文字（戻したら空）。 */
    val text: String,
    /** 一緒に送ったファイルのうち、入力欄にまだ戻していないもの。 */
    val files: List<Attachment>,
    /** 送ったときの形。会話に出たら見つけるため（[recordedAsSent]）。 */
    val sent: SentAs,
)

/**
 * 1 つのセッションの入力欄の中身。[id] は下書きごとに 1 つで、/clear でセッションが移っても変わらない（画面は、これで入力欄を
 * 作り直さずに、カーソルを残す）。[history] は送った文字の新しい順（Web は ↑ で呼び戻す）。[revision] は、打った文字のほかで
 * [text] が変わるたびに増える（送って空にした、送れずに戻した、入力欄に戻した）: 画面は、そのときだけ入力欄の文字を置き換える。
 */
data class ComposerDraft(
    val id: Long,
    val text: String = "",
    val revision: Int = 0,
    val attachments: List<Attachment> = emptyList(),
    val history: List<String> = emptyList(),
    val picks: Picks = Picks(),
    val unsent: List<Unsent> = emptyList(),
)

/** セッションごとの入力欄の中身（Web の `drafts`）。 */
class ComposerDrafts {
    private val mutable = MutableStateFlow<Map<SessionKey, ComposerDraft>>(emptyMap())
    val drafts: StateFlow<Map<SessionKey, ComposerDraft>> = mutable.asStateFlow()
    private var serial = 0L

    /** [key] のセッションの下書き。無ければ空の下書きを作って置く。 */
    fun of(key: SessionKey): ComposerDraft {
        mutable.value[key]?.let { return it }
        val made = ComposerDraft(id = ++serial)
        mutable.update { if (key in it) it else it + (key to made) }
        return mutable.value.getValue(key)
    }

    /** [key] のセッションの下書きを変える。入力欄が無くなってから（送った発言の答えが来たとき）変えても残る。 */
    fun update(key: SessionKey, change: (ComposerDraft) -> ComposerDraft) {
        val current = of(key)
        val changed = change(current)
        val next = if (changed.text != current.text) changed.copy(revision = current.revision + 1) else changed
        if (next != current) mutable.update { it + (key to next) }
    }

    /** 入力欄に打った文字を残す（[ComposerDraft.revision] は変えない）。 */
    fun typed(key: SessionKey, text: String) {
        val current = of(key)
        if (current.text != text) mutable.update { it + (key to current.copy(text = text)) }
    }

    /**
     * /clear のあと、セッションは新しい id で続く: 入力欄も移る。[to] に前からある下書きは、終わったセッション（このセッションが開き
     * 直した会話）のものなので、動いているセッションの下書きで置き換える。結果が来なかった発言のうち、セッションで待っていたものは
     * 新しい会話に打ち込まれるので、その最初の発言から探す（[PendingMessages.move] と同じ）。
     */
    fun move(from: SessionKey, to: SessionKey) {
        val d = mutable.value[from] ?: return
        val moved = if (d.unsent.isEmpty()) d else d.copy(unsent = d.unsent.map { it.copy(sent = it.sent.copy(after = 0)) })
        mutable.update { it - from + (to to moved) }
    }
}

/**
 * /clear のあとセッションは新しい id で続く（[movedSession]）: 入力欄の中身と、まだ打ち込んでいない送った発言も一緒に移す。
 * 画面に出ていないセッションも、画面が新しい id へ移る前に移す（Web の `lib/store.ts` の `moveDrafts`）。
 */
fun moveDrafts(machines: List<MachineInfo>, drafts: ComposerDrafts, pending: PendingMessages) {
    for (m in machines) {
        for (id in m.sessions.flatMap { it.previousSessionIds.orEmpty() }.toSet()) {
            val to = movedSession(m, id) ?: continue
            val from = SessionKey(m.id, id)
            val into = SessionKey(m.id, to.sessionId)
            drafts.move(from, into)
            pending.move(from, into)
        }
    }
}
