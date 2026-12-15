// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.composer

import gasho.core.protocol.EffortLevel
import gasho.core.protocol.InputFile
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionCommand
import gasho.core.protocol.SessionModel
import gasho.core.protocol.SwitchField
import gasho.core.state.AppStore
import gasho.core.state.SessionKey
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlin.io.encoding.Base64
import kotlin.time.Duration.Companion.seconds

// Web の `views/session.tsx` の `Composer` の送る処理と、`components/ui/prompt-input.tsx` の `addFiles`・`submit` の写し
// （Gasho.Web de26cba）。

/** 1 つの発言に添付できるファイルの数（Web の `maxFiles={5}`）。 */
const val MAX_FILES = 5

/** 1 つのファイルの大きさの上限（`maxFileSizeMB={10}`）。 */
const val MAX_FILE_MB = 10

/** 1 つの発言に添付するファイルの合計（Gasho サーバーも確かめる）。 */
const val MAX_FILES_BYTES: Long = 10L * 1024 * 1024

/** 入力欄に書ける文字の数（`maxLength={20_000}`）。 */
const val MAX_LENGTH = 20_000

/** 送った発言の答えを待つ長さ。Gasho サーバーが working server を待つ長さより少し長い。 */
private val INPUT_WAIT = 160.seconds

/**
 * [current] に [incoming] を添付した結果と、添付できなかったものの理由（Web の `addFiles`）。同じファイルは 2 度添付しない。
 * 理由は最初のものを出し、ほかにもあれば数を添える。
 */
fun addAttachments(current: List<Attachment>, incoming: List<Attachment>): Pair<List<Attachment>, String?> {
    val next = current.toMutableList()
    val problems = mutableListOf<String>()
    for (f in incoming) {
        when {
            f.size > MAX_FILE_MB * 1024L * 1024L -> problems += "${f.name} は $MAX_FILE_MB MB を超えています"
            next.any { it.sameFile(f) } -> Unit
            next.size >= MAX_FILES -> problems += "添付できるファイルは $MAX_FILES 個までです"
            else -> next += f
        }
    }
    val uniq = problems.distinct()
    val problem = uniq.firstOrNull()?.let { if (uniq.size > 1) "$it（ほかに ${uniq.size - 1} 件）" else it }
    return next to problem
}

/** 送った結果。[error] は送れなかった理由（入力欄の下に出す）、[warning] は送れたが伝えること。 */
data class SendOutcome(val error: String? = null, val warning: String? = null) {
    val ok: Boolean get() = error == null
}

/** 送るときに切り替えるもの（選んだもので、セッションが使っているものと違うものだけ）。 */
data class Switches(
    val model: SessionModel? = null,
    val effort: EffortLevel? = null,
    val ultracode: Boolean? = null,
    val fast: Boolean? = null,
)

/**
 * 入力欄のまわりの状態（下書き・ここから送った発言・スキル）と、送る処理。アプリに 1 つ持つ。送る処理はアプリの scope で動かすので、
 * 答えが来る前に画面を離れても、送った発言は答えに合わせて片付く（Web は、画面が無くなっても Promise が続く）。
 */
class Composer(private val store: AppStore) {
    val drafts = ComposerDrafts()
    val pending = PendingMessages(store.scope, store::now)
    val skills = SessionSkills(store, store.scope, store::now)

    /** /clear で新しい id に移ったセッションの、入力欄の中身と送った発言を移す。 */
    fun moveDrafts(machines: List<MachineInfo>) = moveDrafts(machines, drafts, pending)

    /**
     * [key] のセッションに [text] と [files] を送る。入力欄はすぐ空にし、送った文字を前に送った文字に足す。会話の最後には、送って
     * いる途中の発言をすぐ出す（Claude Code は、/model でモデルを切り替えるなどしてセッションに打ち込んでから記録する）。
     * 送れなければ、入力欄が空のままなら文字とファイルを戻す。接続が切れて結果が分からなければ、入力欄に戻さずに、戻せるように残す
     * （セッションに打ち込まれていれば 2 度送ることになる）。[entries]: 送るときの会話の発言の数。
     */
    fun send(key: SessionKey, text: String, files: List<Attachment>, switches: Switches, entries: Int): Deferred<SendOutcome> {
        val sentText = text.trim()
        drafts.update(key) { d ->
            d.copy(
                text = "",
                attachments = emptyList(),
                history = if (sentText.isEmpty()) d.history else (listOf(sentText) + d.history.filter { it != sentText }).take(30),
            )
        }
        return store.scope.async(start = CoroutineStart.UNDISPATCHED) {
            val outcome = deliver(key, sentText, files, switches, entries)
            if (!outcome.ok) {
                // 書いたものを無くさないよう、入力欄に戻す。
                drafts.update(key) { d ->
                    d.copy(text = d.text.ifEmpty { text }, attachments = d.attachments.ifEmpty { files })
                }
            }
            outcome
        }
    }

    private suspend fun deliver(key: SessionKey, text: String, files: List<Attachment>, switches: Switches, entries: Int): SendOutcome {
        if (files.sumOf { it.size } > MAX_FILES_BYTES) return SendOutcome(error = "添付できるのは、合わせて 10MB までです。")
        val names = files.map { it.name }
        val sentAt = store.now()
        val id = pending.add(key, text, names, entries)
        val encoded = files.map { InputFile(it.name, Base64.encode(it.bytes)) }
        val r = store.sendCommand(
            key.machine,
            SessionCommand.SessionInput(
                sessionId = key.sessionId,
                text = text,
                model = switches.model,
                effort = switches.effort,
                ultracode = switches.ultracode,
                fast = switches.fast,
                files = encoded.ifEmpty { null },
            ),
            INPUT_WAIT,
        )
        if (r.unknown) {
            // /clear のあとなら、新しい会話の最初の発言から探す（[PendingMessages.move]）。
            val after = pending.remove(key, id)?.after ?: entries
            val unsent = Unsent(id, text, files, SentAs(text, names, after, sentAt))
            drafts.update(key) { it.copy(unsent = it.unsent + unsent) }
            return SendOutcome()
        }
        if (!r.ok) {
            pending.remove(key, id)
            return SendOutcome(error = r.error ?: "送れませんでした。")
        }
        pending.settle(key, id, if (r.result.queued == true) PendingState.Queued else PendingState.Sent)
        // 切り替えられなかったものは、セッションのままにする: 選んだものを外し、セッションのものを出し直す。送っているあいだに
        // 選び直したものは、次の発言のためのものなので残す。
        for (field in r.result.unapplied.orEmpty()) {
            drafts.update(key) { d ->
                val p = d.picks
                d.copy(
                    picks = when (field) {
                        SwitchField.Model -> if (p.model == switches.model) p.copy(model = null) else p
                        SwitchField.Effort -> if (p.effort == switches.effort) p.copy(effort = null) else p
                        SwitchField.Ultracode -> if (p.ultracode == switches.ultracode) p.copy(ultracode = null) else p
                        SwitchField.Fast -> if (p.fast == switches.fast) p.copy(fast = null) else p
                        // 知らないもの（新しい gasho-daemon が足したもの）は、選んだものに無い。
                        else -> p
                    },
                )
            }
        }
        return SendOutcome(warning = r.result.warning)
    }

    /**
     * 結果が来なかった発言のいちばん古いものを、入力欄に戻す（Web の `putBack`）。送ったときのまま 1 つずつ戻し、1 つずつ送り直す。
     * 書いていた文字は、その前に残す。ファイルは、入力欄が取れるだけ戻し（[canAttach] でなければ戻さない）、残りは次に戻せるように残す。
     * 添付できなかった理由を返す。
     */
    fun putBack(key: SessionKey, canAttach: Boolean): String? {
        val d = drafts.of(key)
        val first = d.unsent.firstOrNull() ?: return null
        val typed = d.text.trimEnd()
        val text = when {
            first.text.isEmpty() -> d.text
            typed.isEmpty() -> first.text
            else -> "$typed\n${first.text}"
        }
        val (attachments, problem) = if (canAttach) addAttachments(d.attachments, first.files) else d.attachments to null
        val left = first.files.filter { f -> attachments.none { it.sameFile(f) } }
        drafts.update(key) {
            it.copy(
                text = text,
                attachments = attachments,
                unsent = if (left.isNotEmpty()) it.unsent.map { u -> if (u.id == first.id) u.copy(text = "", files = left) else u } else it.unsent.filter { u -> u.id != first.id },
            )
        }
        return problem
    }

    /**
     * セッションが選んだもので動くようになったら、選んだものを外してセッションに付いていく（Web の `Composer` の useEffect）。
     * [current] はセッションのモデル（[currentModel]）。
     */
    fun followSession(key: SessionKey, current: String?, effort: EffortLevel?, ultracode: Boolean, fast: Boolean) {
        val p = drafts.drafts.value[key]?.picks ?: return
        val next = p.copy(
            model = p.model.takeUnless { it != null && it.value == current },
            effort = p.effort.takeUnless { it != null && it == effort },
            ultracode = p.ultracode.takeUnless { it != null && it == ultracode },
            fast = p.fast.takeUnless { it != null && it == fast },
        )
        if (next != p) drafts.update(key) { it.copy(picks = next) }
    }
}
