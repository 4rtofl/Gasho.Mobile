// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.composer

import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptRole
import gasho.core.state.SessionKey
import gasho.core.state.format.parseJsDate
import gasho.core.state.isShellInput
import gasho.core.state.shellCommand
import gasho.core.state.worktree.JS_SPACE
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlin.random.Random

// Web の `lib/pending.ts` の写し（Gasho.Web de26cba）。この端末から送った発言のうち、会話にまだ出ていないもの。Claude Code は、
// gasho-daemon がセッションに打ち込んでから発言を記録する。それまでに時間がかかることがある（先に /model でモデルを切り替える、
// 作業中なので working server で待つ）。そのあいだ、会話の最後に、送っている途中の発言として出す。Claude Code が記録した発言が来たら、
// それに置き換わる。

/** 送った発言の、どこまで進んだか。 */
enum class PendingState {
    /** working server がまだ答えていない。 */
    Sending,

    /** working server で、セッションの作業が終わるまで待っている。 */
    Queued,

    /** セッションに打ち込んだ（会話にすぐ出る）。 */
    Sent,
}

data class PendingMessage(
    val id: String,
    /** 送った文字（前後の空白を除く）。ファイルだけを送ったときは空。 */
    val text: String,
    /** 一緒に送ったファイルの名前。 */
    val files: List<String>,
    /** 送ったときの会話の発言の数。発言は、その後ろに記録される。 */
    val after: Int,
    val state: PendingState,
    /**
     * セッションの作業中に打ち込んだ（[PendingState.Sent]）。Claude Code は今の手順が終わるまで持っていて、そのときに記録する。
     * セッションが作業しているあいだは出し続ける（[PendingMessages.sessionWorking]）。
     */
    val whileWorking: Boolean = false,
    /** 最後に [state] が変わった時刻（この端末の時計）。 */
    val at: Long,
)

/**
 * セッションに打ち込んでから（working server で待っていたものは、待っているものが無くなってから）、会話に出なくても、ここから
 * 出す長さ。Claude Code は、セッションを変えるだけのスラッシュコマンドなどを、別の形で記録する。
 */
const val SENT_GRACE_MS: Long = 20_000

/** 発言の初めのこの文字数（空白を除く）が、会話の発言に入っていれば、その発言とする。 */
private const val HEAD = 24

private val SPACES = Regex("[$JS_SPACE]+")

private fun squeeze(s: String): String = s.replace(SPACES, "")

private fun rawText(e: TranscriptEntry): String = e.blocks.joinToString("") { (it as? TranscriptBlock.Text)?.text ?: "" }

/**
 * 会話に発言が出ているか: 送ったときの発言の後ろに記録された発言で、送った発言の初めの文字を持つもの。Claude Code は、シェルの
 * コマンドの「!」を落とし（タグの中に記録する）、スラッシュコマンドは、それで始まるお知らせになり、ファイルだけを送ると、Gasho の
 * 添付のフォルダーのパスになる。[start] は `entries[0]` の、会話の全体での位置。
 */
fun recorded(text: String, after: Int, entries: List<TranscriptEntry>, start: Int): Boolean {
    val head = squeeze(text.replace(Regex("^[$JS_SPACE]*!"), "")).take(HEAD)
    val command = text.startsWith("/")
    for (i in maxOf(0, after - start) until entries.size) {
        val e = entries[i]
        if (e.isSidechain == true) continue
        val t = squeeze(rawText(e))
        if (e.role == TranscriptRole.User && (if (head.isNotEmpty()) head in t else "/gasho/attachments/" in t)) return true
        if (e.role == TranscriptRole.System && command && head.isNotEmpty() && t.startsWith(head)) return true
    }
    return false
}

/** 発言と一緒に送ったファイルを、gasho-daemon が文の後ろに書いたもの: 「@<添付のフォルダー>/<セッション>/<時刻>-<番号>-<名前>」。 */
private val ATTACHED_RE = Regex("@([^$JS_SPACE]*/gasho/attachments/[^$JS_SPACE]+)")

private val LETTER_OR_NUMBER = Regex("\\p{L}|\\p{N}")

/**
 * gasho-daemon がファイルを置くときの名前（gasho-daemon の managed.ts の `safeFileName`。JavaScript の
 * `replace(/[^\p{L}\p{N}._-]+/gu, "_")`）。正規表現の `[^\p{L}\p{N}._-]` は、iOS（Kotlin/Native）では `.` を残さないので、
 * 1 文字ずつ見る。サロゲートの組は、JavaScript の `u` と同じく 1 文字として見る。
 */
fun savedName(name: String): String {
    val base = name.split('/', '\\').last().normalizeNfc()
    val out = StringBuilder()
    var replacing = false
    var i = 0
    while (i < base.length) {
        val n = if (base[i].isHighSurrogate() && i + 1 < base.length && base[i + 1].isLowSurrogate()) 2 else 1
        val ch = base.substring(i, i + n)
        if (ch == "." || ch == "_" || ch == "-" || LETTER_OR_NUMBER.matches(ch)) {
            out.append(ch)
            replacing = false
        } else if (!replacing) {
            out.append('_')
            replacing = true
        }
        i += n
    }
    return out.toString().trimStart('.', '_').takeLast(100).ifEmpty { "file" }
}

/** ここから送った発言の、送ったときの形: そのときの会話の発言の数と、時刻（この端末の時計）。 */
data class SentAs(val text: String, val files: List<String>, val after: Int, val at: Long)

/** 発言が、送ったときの形のままか: 文の全体（空白を除く）だけで、ほかに何も無く、ファイルも同じ。 */
private fun isAsSent(m: SentAs, e: TranscriptEntry): Boolean {
    if (e.isSidechain == true || (e.role != TranscriptRole.User && e.role != TranscriptRole.System)) return false
    val shell = isShellInput(m.text)
    val text = squeeze(if (shell) m.text.substring(1) else m.text)
    val raw = rawText(e)
    if (e.role == TranscriptRole.System) return m.text.startsWith("/") && m.files.isEmpty() && squeeze(raw) == text
    if (shell) return squeeze(shellCommand(raw) ?: "") == text
    if (squeeze(raw.replace(ATTACHED_RE, "")) != text) return false
    // 一緒に送ったファイル。順番と名前で比べる。
    val files = ATTACHED_RE.findAll(raw).map { it.groupValues[1].substringAfterLast('/') }.toList()
    return files.size == m.files.size && files.withIndex().all { (k, file) ->
        val name = "${k + 1}-${savedName(m.files.getOrElse(k) { "" })}"
        file == name || file.endsWith("-$name")
    }
}

/**
 * 結果が来なかった発言（古い順）が、送ったときの形で会話のどこに出ているか: 会話の全体での位置か、-1。[recorded] より厳しい。
 * 会話に出るまでしか残さないので、送ったあとに（送ったときの発言の後ろに、その時刻より後に）、前の発言に見つけた発言より後ろに
 * 記録された発言を探す。同じ短い文（「はい」「続けて」）はよく送り直し、送ったときに前の発言をまだ読んでいないこともある。
 * [start] は `entries[0]` の、会話の全体での位置。[zone] は、時刻にタイムゾーンの無い発言を読むときの、この端末のタイムゾーン。
 */
fun recordedAsSent(list: List<SentAs>, entries: List<TranscriptEntry>, start: Int, zone: TimeZone): List<Int> {
    var from = 0
    return list.map { m ->
        for (i in maxOf(0, m.after - start, from) until entries.size) {
            val e = entries[i]
            // working server の時計。この端末の時計が進んでいれば、セッションに届いた発言も残る（「閉じる」で消す）。
            val ts = e.ts?.let { parseJsDate(it, zone) }?.toEpochMilliseconds()
            if (ts != null && ts < m.at) continue
            if (isAsSent(m, e)) {
                from = i + 1
                return@map start + i
            }
        }
        -1
    }
}

/**
 * 結果が来なかった発言（古い順）のうち、会話にまだ出ていないもの（[recordedAsSent]）。1 つも出ていなければ [list] そのもの。
 * 出ている発言のあとに送った発言は、それからは、その発言の後ろを探す（出ていた発言が無くなっても、その発言を取らない）。
 */
fun notRecordedYet(list: List<Unsent>, entries: List<TranscriptEntry>, start: Int, zone: TimeZone): List<Unsent> {
    val found = recordedAsSent(list.map { it.sent }, entries, start, zone)
    if (found.all { it < 0 }) return list
    var past = -1
    val left = mutableListOf<Unsent>()
    list.forEachIndexed { i, u ->
        val at = found.getOrElse(i) { -1 }
        if (at >= 0) {
            past = maxOf(past, at)
        } else {
            left += if (past < u.sent.after) u else u.copy(sent = u.sent.copy(after = past + 1))
        }
    }
    return left
}

/**
 * ここから出すか: 会話に出たら出さない。working server で待っている発言は、セッションの待っている発言があるあいだ（[waiting]、
 * セッションの値）と、待ちに入ってからしばらく（その数が増えるのを見ていないときのため）出す。
 */
fun pendingShown(p: PendingMessage, entries: List<TranscriptEntry>, start: Int, waiting: Int, now: Long): Boolean {
    if (recorded(p.text, p.after, entries, start)) return false
    if (p.state == PendingState.Queued) return waiting > 0 || now - p.at < SENT_GRACE_MS
    return true
}

/**
 * セッションごとの、ここから送った発言（Web の `lib/pending.ts` の `lists`）。[scope] で、会話に出なかった発言を [SENT_GRACE_MS]
 * のあとに消す。
 */
class PendingMessages(private val scope: CoroutineScope, private val clock: () -> Long) {
    private val mutable = MutableStateFlow<Map<SessionKey, List<PendingMessage>>>(emptyMap())
    val lists: StateFlow<Map<SessionKey, List<PendingMessage>>> = mutable.asStateFlow()
    private val timers = mutableMapOf<String, Job>()

    /** セッションが作業しているか（最後に [sessionWorking] で知らされた値）。 */
    private val working = mutableMapOf<SessionKey, Boolean>()

    fun of(key: SessionKey): List<PendingMessage> = mutable.value[key].orEmpty()

    private fun set(key: SessionKey, list: List<PendingMessage>) {
        mutable.value = if (list.isEmpty()) mutable.value - key else mutable.value + (key to list)
    }

    /** 発言がある所: 送ったときのセッションか、そのあと /clear で移ったセッション（[move]。working server がそのあとに答えたとき）。 */
    private fun holder(key: SessionKey, id: String): SessionKey? {
        if (of(key).any { it.id == id }) return key
        return mutable.value.entries.firstOrNull { (_, list) -> list.any { it.id == id } }?.key
    }

    private fun stopTimer(id: String) {
        timers.remove(id)?.cancel()
    }

    private fun removeLater(key: SessionKey, id: String) {
        stopTimer(id)
        timers[id] = scope.launch {
            delay(SENT_GRACE_MS)
            timers.remove(id)
            remove(key, id)
        }
    }

    /** ここから送ったばかりの発言を出す。発言の id を返す。 */
    fun add(key: SessionKey, text: String, files: List<String>, after: Int): String {
        val now = clock()
        val id = "${now.toString(36)}-${Random.nextLong().toULong().toString(36).take(6)}"
        set(key, of(key) + PendingMessage(id, text, files, after, PendingState.Sending, at = now))
        return id
    }

    /** 消した発言を返す。/clear のあとなら、その [PendingMessage.after] は新しい会話のもの（[move]）。 */
    fun remove(key: SessionKey, id: String): PendingMessage? {
        stopTimer(id)
        val at = holder(key, id) ?: return null
        val list = of(at)
        set(at, list.filter { it.id != id })
        return list.firstOrNull { it.id == id }
    }

    /**
     * working server が発言をどうしたか: セッションに打ち込んだ（[PendingState.Sent]。会話に出るころに、ここから消す）か、セッションの
     * 作業が終わるまで待たせた（[PendingState.Queued]）。[afterWork]: 待たせた発言を、作業が終わってから打ち込んだ（[noneWaiting]）。
     * セッションがもうその発言で作業していても、Claude Code はそれを持っていない。
     */
    fun settle(key: SessionKey, id: String, state: PendingState, afterWork: Boolean = false) {
        val at = holder(key, id) ?: return
        val list = of(at)
        // シェルのコマンドは動いているあいだ、ほかの発言は作業中に打ち込むと作業が終わるまで、Claude Code が記録しない（[sessionWorking]）。
        val shell = isShellInput(list.firstOrNull { it.id == id }?.text.orEmpty())
        val whileWorking = state == PendingState.Sent && !shell && !afterWork && working[at] == true
        val now = clock()
        set(at, list.map { if (it.id == id) it.copy(state = state, at = now, whileWorking = it.whileWorking || whileWorking) else it })
        if (state == PendingState.Sent) {
            stopTimer(id)
            if (!((shell || whileWorking) && working[at] == true)) removeLater(at, id)
        }
    }

    /**
     * セッションが作業しているか。Claude Code はシェルのコマンド（「!」）を終わってから記録するので、ここから打ち込んだコマンドは、
     * セッションが作業しているあいだ、動いているものとして出し続ける。作業中に打ち込んだ発言も、今の手順が終わってから記録するので
     * 同じ。セッションが止まったら、[SENT_GRACE_MS] のあとに消す（止めたコマンドは記録されない）。
     */
    fun sessionWorking(key: SessionKey, now: Boolean) {
        working[key] = now
        for (p in of(key)) {
            if (p.state != PendingState.Sent || !(isShellInput(p.text) || p.whileWorking)) continue
            stopTimer(p.id)
            if (!now) removeLater(key, p.id)
        }
    }

    /** セッションに、working server で待っている発言が無くなった: 待っていた発言は打ち込まれた。 */
    fun noneWaiting(key: SessionKey) {
        for (p in of(key)) if (p.state == PendingState.Queued) settle(key, p.id, PendingState.Sent, afterWork = true)
    }

    /**
     * /clear のあと、セッションは新しい id で続く（[ComposerDrafts.move]）。まだ打ち込んでいない発言（送っている途中・待っている）は
     * 新しい会話に打ち込まれるので、一緒に移し、新しい会話の最初の発言から探す。打ち込んだ発言は、打ち込んだ会話に出ている。
     * 移すと、/clear の前に打ち込んだ発言が、[SENT_GRACE_MS] が過ぎるまで新しい会話の最後に出てしまう。
     */
    fun move(from: SessionKey, to: SessionKey) {
        val list = mutable.value[from] ?: return
        for (p in list) if (p.state == PendingState.Sent) stopTimer(p.id)
        mutable.value -= from
        val moving = list.filter { it.state != PendingState.Sent }.map { it.copy(after = 0) }
        set(to, of(to) + moving)
    }
}
