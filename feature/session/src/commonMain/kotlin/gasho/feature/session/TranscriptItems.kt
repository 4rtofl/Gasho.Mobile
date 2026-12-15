// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import gasho.core.protocol.Compaction
import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptRole
import gasho.core.state.ShellOutput
import gasho.core.state.shellCommand
import gasho.core.state.shellOutput

// Web の `lib/transcript-items.ts` の写し（Gasho.Web de26cba）。会話に出すものを、出す順に並べる。Claude Code は、ツールの呼び出しと
// その結果を 1 つずつ別の発言として記録するので、ツールを次々に呼ぶエージェントは画面を畳みで埋める。続けて呼んだツールは（Bash・Read・
// Edit… が混ざっていても）1 つにまとめて出す。シェルモードのコマンドと出力（2 つのあなたの発言として記録される）と、要約の 2 つの
// 発言（Claude Code が会話を要約した所と、その要約）も、それぞれ 1 つにまとめて出す。

/** 会話の 1 行。[key] は、ページを足しても変わらない（開いた畳みが閉じない、見ている位置が動かない）。 */
sealed interface TranscriptItem {
    val key: String

    data class Entry(override val key: String, val entry: TranscriptEntry) : TranscriptItem

    /** 続けて呼んだ 2 つ以上のツール（古い順）。 */
    data class Tools(override val key: String, val calls: List<TranscriptBlock.ToolUse>, val isSidechain: Boolean) : TranscriptItem

    /** シェルモードのコマンドとその出力。会話のページがその間で切れていると、どちらかが無い（コマンドが先に記録される）。 */
    data class Shell(override val key: String, val command: String?, val output: ShellOutput?, val ts: String?) : TranscriptItem

    /**
     * 要約: Claude Code が会話を要約した所と、そこから続ける要約。ページがその間で切れているとき、まだ記録されていないときは、要約が
     * 無い。要約の発言から key を取るので、要約した所のページが来ても開いたままになる。
     */
    data class Compaction(override val key: String, val summary: String?, val ts: String?) : TranscriptItem
}

/** 畳みで出すツールの呼び出し。Claude が送ったファイルは、それだけでそのまま出す。 */
private fun TranscriptBlock.isToolCall(): Boolean = this is TranscriptBlock.ToolUse && sent == null

/** 文字だけのあなたの発言の文字（シェルモードの記録はそう）。 */
private fun userText(e: TranscriptEntry?): String? {
    val only = if (e != null && e.role == TranscriptRole.User && e.isSidechain != true && e.blocks.size == 1) e.blocks[0] else null
    return (only as? TranscriptBlock.Text)?.text
}

private class Run(val key: String, val isSidechain: Boolean) {
    val entries = mutableListOf<TranscriptItem.Entry>()
    val calls = mutableListOf<TranscriptBlock.ToolUse>()
}

/**
 * 出す順の会話の行。続けて呼んだツールは、ツールにかかわらず 1 つにまとめる。呼び出しの間の結果は、まとまりを切らない（呼び出しが
 * すべて読み込んである結果だけの発言は何も出さない。結果はそれぞれ呼び出しの畳みの中に出す）ので、外す。[start] は `entries[0]` が
 * 会話の全体で何番目か（uuid の無い発言の key に使う）。まとまりは最初の発言から key を取るので、呼び出しが足されても key（と開いた
 * 状態）が変わらない。
 */
fun transcriptItems(entries: List<TranscriptEntry>, start: Int, called: (String?) -> Boolean): List<TranscriptItem> {
    val items = mutableListOf<TranscriptItem>()
    var run: Run? = null
    fun endRun() {
        val r = run ?: return
        if (r.calls.size > 1) items += TranscriptItem.Tools("tools:${r.key}", r.calls.toList(), r.isSidechain) else items += r.entries
        run = null
    }
    var i = 0
    while (i < entries.size) {
        val entry = entries[i]
        val key = entry.uuid.ifEmpty { "i${start + i}" }
        val blocks = entry.blocks
        if (blocks.all { it is TranscriptBlock.ToolResult && called(it.toolUseId) }) {
            i++
            continue
        }
        if (entry.compaction != null) {
            endRun()
            // 要約は、要約した所のすぐあとに記録される。
            val next = if (entry.compaction == Compaction.Mark && entries.getOrNull(i + 1)?.compaction == Compaction.Summary) entries[i + 1] else null
            if (next != null) i++
            val summary = if (entry.compaction == Compaction.Summary) entry else next
            val text = summary?.blocks?.filterIsInstance<TranscriptBlock.Text>()?.joinToString("\n\n") { it.text }
            val summaryKey = if (summary != null) summary.uuid.ifEmpty { "i${start + i}" } else key
            items += TranscriptItem.Compaction("compaction:$summaryKey", text, entry.ts)
            i++
            continue
        }
        val isSidechain = entry.isSidechain == true
        val text = userText(entry)
        val command = text?.let(::shellCommand)
        val output = if (command == null && text != null) shellOutput(text) else null
        val current = run
        if (command != null || output != null) {
            endRun()
            // コマンドの出力は、そのすぐあとに記録される。
            val next = if (command != null) userText(entries.getOrNull(i + 1)) else null
            val its = next?.let(::shellOutput)
            if (its != null) i++
            items += TranscriptItem.Shell(key, command, output ?: its, entry.ts)
        } else if (!blocks.all { it.isToolCall() }) {
            endRun()
            items += TranscriptItem.Entry(key, entry)
        } else if (current != null && current.isSidechain == isSidechain) {
            current.entries += TranscriptItem.Entry(key, entry)
            current.calls += blocks.filterIsInstance<TranscriptBlock.ToolUse>()
        } else {
            endRun()
            run = Run(key, isSidechain).also {
                it.entries += TranscriptItem.Entry(key, entry)
                it.calls += blocks.filterIsInstance<TranscriptBlock.ToolUse>()
            }
        }
        i++
    }
    endRun()
    return items
}

/**
 * 読み込んだ会話の、ツールの呼び出しの id ごとの結果（Web の `transcript.tsx` の `toolResultsOf`）。結果は呼び出しの畳みの中に出す。
 * 呼び出しが読み込まれていない（前のページの）結果は、それだけで出す。ファイルを送った呼び出しの結果は、エラーのときだけファイルと一緒に出す。
 */
class ToolResults(entries: List<TranscriptEntry>) {
    private val calls = HashSet<String>()
    private val results = HashMap<String, TranscriptBlock.ToolResult>()

    init {
        for (e in entries) {
            for (b in e.blocks) {
                if (b is TranscriptBlock.ToolUse && !b.id.isNullOrEmpty()) calls += b.id!!
                else if (b is TranscriptBlock.ToolResult && !b.toolUseId.isNullOrEmpty()) results[b.toolUseId!!] = b
            }
        }
    }

    fun of(id: String?): TranscriptBlock.ToolResult? = if (id.isNullOrEmpty()) null else results[id]

    fun called(id: String?): Boolean = !id.isNullOrEmpty() && id in calls
}
