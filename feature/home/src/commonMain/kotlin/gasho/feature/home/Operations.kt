// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import gasho.core.protocol.MachineHookEvent
import gasho.core.protocol.MachineInfo
import gasho.core.state.format.relativeTime
import gasho.core.state.route.Route
import gasho.core.state.worktree.basename
import gasho.core.state.worktree.jsTrim
import gasho.core.state.worktree.sessionLabel
import kotlinx.datetime.TimeZone

// Web の `apps/web/src/views/home.tsx` の `OPERATION_ICONS`・`Operations`・`operationText` の写し。
// 正規表現は JavaScript と同じ意味になるように、`\s`・`.`・`$`・`\b`・`\d` を下の決まった形に書き換えている。

/** 「最近の操作」に出す、Gasho サーバーが記録する操作の種類（Web の `OPERATION_ICONS` のキー、同じ順）。絵は画面の側で付ける。 */
internal val OPERATION_EVENTS: List<String> = listOf(
    "Gasho:session.launch",
    "Gasho:session.input",
    "Gasho:session.interrupt",
    "Gasho:session.stopTask",
    "Gasho:session.rename",
    "Gasho:session.fork",
    "Gasho:session.remove",
    "Gasho:session.end",
    "Gasho:permission.answer",
    "Gasho:folder.create",
    "Gasho:repo.clone",
    "Gasho:repo.register",
    "Gasho:repo.unregister",
    "Gasho:file.write",
    "Gasho:worktree.remove",
    "Gasho:plugin.call",
    "Gasho:plugin.enable",
    "Gasho:plugin.machines",
    "Gasho:plugin.setting",
    "Gasho:plugin.install",
    "Gasho:plugin.update",
    "Gasho:plugin.remove",
    "Gasho:daemon.update",
    "Gasho:terminal.open",
    "Gasho:terminal.close",
    "Gasho:terminal.end",
)

/** 「最近の操作」のタイルに出す操作の数（Web の `OPERATIONS_SHOWN`）。 */
internal const val OPERATIONS_SHOWN = 6

/**
 * 「最近の操作」の 1 行（Web の `Operations` の `<li>`）。[key] は「時刻-並びの番号」。[text] は何をしたか（[operationText]）、
 * [where] はセッションの名前か working server の名前、[time] は「3 分前」。[open] は押すと開くセッションで、無ければ押せない。
 */
data class OperationLine(
    val key: String,
    val event: String,
    val text: String,
    val where: String,
    val time: String,
    val open: Route.Session?,
)

/** 最近 Gasho に頼んだ操作のうち、[OPERATION_EVENTS] にあるものの最後の [OPERATIONS_SHOWN] 件を、新しい順に（Web の `Operations`）。 */
internal fun operationLines(operations: List<MachineHookEvent>, machines: List<MachineInfo>, now: Long, zone: TimeZone): List<OperationLine> =
    operations.filter { it.event in OPERATION_EVENTS }.takeLast(OPERATIONS_SHOWN).reversed().mapIndexed { i, e ->
        val m = machines.find { it.id == e.machine }
        val s = m?.sessions?.find { it.sessionId == e.sessionId }
        // 起動したセッションはまだ分からず、削除したセッションはもう無く、フォルダーの作成や clone にはセッションが無い。
        // これらは working server の名前を出す。
        val where = when {
            s != null -> sessionLabel(s)
            e.sessionId.isEmpty() || e.event == "Gasho:session.remove" ->
                m?.name ?: if (e.event.startsWith("Gasho:plugin.")) "プラグイン" else ""
            else -> "終了したセッション"
        }
        OperationLine(
            key = "${e.at}-$i",
            event = e.event,
            text = operationText(e),
            where = where,
            time = relativeTime(e.at, now, zone),
            open = s?.let { Route.Session(e.machine, it.sessionId) },
        )
    }

/** 1 件の操作を文にする（Web の `operationText`）。指示ならその文、ほかは何をしたか。頼んだ端末（「(by …)」）は外す。 */
internal fun operationText(e: MachineHookEvent): String {
    val summary = BY_DEVICE.replaceFirst(e.summary.orEmpty(), "")
    return when (e.event) {
        // プラグイン（docs/plugins.md）: 「Name [on]」「Name：動かす所」「Name：項目 = 値」「Name：したこと」。
        "Gasho:plugin.enable" ->
            "プラグインを${if (summary.endsWith("[on]")) "有効" else "無効"}にした：${ON_OFF.replaceFirst(summary, "")}"
        "Gasho:plugin.machines" -> "プラグインを動かす working server を変更：$summary"
        "Gasho:plugin.setting" -> "プラグインの設定を変更：${SETTING_VALUE.replaceFirst(summary, "")}"
        // 「Name 1.2.0」「Name 1.2.0 → 1.3.0」「Name」（開発中のものは「Name [link]」）。
        "Gasho:plugin.install" -> "プラグインを追加：$summary"
        "Gasho:plugin.update" -> "プラグインを更新：$summary"
        "Gasho:plugin.remove" -> "プラグインを外した：${LINK.replaceFirst(summary, "")}"
        "Gasho:plugin.call" -> summary
        // プラグインのターミナル（プラグインの API 1.22）: 「Name：フォルダー」。プラグインの名前だけを出す。
        "Gasho:terminal.open", "Gasho:terminal.close", "Gasho:terminal.end" -> {
            val what = when (e.event) {
                "Gasho:terminal.open" -> "ターミナルを開いた"
                "Gasho:terminal.close" -> "ターミナルを閉じた"
                else -> "ターミナルを終了"
            }
            val plugin = summary.substringBefore("：")
            if (plugin.isNotEmpty()) "$what：$plugin" else what
        }
        // 「0.15.0 → 0.16.0」: 動いていた版と、頼んだ版。
        "Gasho:daemon.update" -> "gasho-daemon を更新：$summary"
        // フォルダーを、最後の名前で。Claude Code に信頼させたときは「[trust]」が付く。
        "Gasho:session.launch", "Gasho:folder.create" -> {
            val dir = TRUST.replaceFirst(summary, "")
            val what = when {
                e.event == "Gasho:folder.create" -> "フォルダーを作成"
                dir == summary -> "起動"
                else -> "信頼して起動"
            }
            "$what：${basename(dir)}"
        }
        // 「owner/name → 置いた所」。
        "Gasho:repo.clone" -> "clone：${summary.substringBefore(" → ")}"
        // 渡したフォルダー: リポジトリそのもの、またはその worktree の中のフォルダー。
        "Gasho:repo.register" -> "リポジトリを登録：${basename(summary)}"
        "Gasho:repo.unregister" -> "リポジトリを解除：${basename(summary)}"
        // 「notes/a.md [new] [1KB]」: セッションのフォルダーの中のパス、新しく作ったか、大きさ。
        "Gasho:file.write" -> {
            val file = FILE_MARKS.replaceFirst(summary, "")
            val what = if ("[new]" in summary.substring(file.length)) "ファイルを作成" else "ファイルを保存"
            "$what：${file.substringAfterLast('/')}"
        }
        "Gasho:session.interrupt" -> "作業を止めた"
        // 止めたものと、その種類（「[shell]」）。すべて止めたときは「[all]」。
        "Gasho:session.stopTask" -> {
            val title = TASK_KIND.replaceFirst(summary, "")
            if (title.isNotEmpty()) "バックグラウンドのタスクを止めた：$title" else "バックグラウンドのタスクをすべて止めた"
        }
        // 新しい名前、フォークの名前、削除したセッションの名前。
        "Gasho:session.rename" -> if (summary.isNotEmpty()) "名前を変更：$summary" else "名前を変えた"
        "Gasho:session.fork" -> if (summary.isNotEmpty()) "フォーク：$summary" else "フォークした"
        "Gasho:session.remove" -> if (summary.isNotEmpty()) "削除：$summary" else "セッションを削除した"
        "Gasho:session.end" -> "Gasho の外の会話を終了：$summary"
        // 「/path [branch: b] [force] [sessions: a, b] [via: plugin]」: worktree のフォルダーを、最後の名前で。
        "Gasho:worktree.remove" -> {
            val dir = WORKTREE_MARKS.replaceFirst(summary, "")
            "worktree を削除${if ("[force]" in summary) "（変更を捨てて）" else ""}：${basename(dir)}"
        }
        "Gasho:permission.answer" -> answerText(summary)
        else -> inputText(summary)
    }
}

/**
 * 権限の確認への答え。「[allow] Bash npm test」は答えと、ツールと頼まれたこと。「[answer] Color → Blue」は Claude の質問への回答、
 * 「[approve] 題」「[revise] 直すこと」は計画の承認と差し戻し。答えずに断った質問と計画は、Claude を止めたと書く。
 */
private fun answerText(summary: String): String {
    val m = ANSWER.find(summary)
    var rest = m?.groupValues?.get(2).orEmpty()
    var what = when (m?.groupValues?.get(1)) {
        "allow" -> "許可"
        "always" -> "今後も許可"
        "deny" -> "拒否"
        "answer" -> "質問に回答"
        "approve" -> "計画を承認"
        "revise" -> "計画の修正を依頼"
        else -> "権限の確認に回答"
    }
    val stopped = if (m?.groupValues?.get(1) == "deny") STOPPED.find(rest) else null
    if (stopped != null) {
        what = if (stopped.groupValues[1] == "AskUserQuestion") "質問に答えずに止めた" else "計画を承認せずに止めた"
        rest = stopped.groupValues[2]
    }
    return if (rest.isNotEmpty()) "$what：$rest" else what
}

/** 送った指示の文。モデル・effort・Ultracode・Fast・ファイル・送ったプラグインの札は外す。文が無ければ、送ったファイルの数。 */
private fun inputText(summary: String): String {
    val text = INPUT_MARKS.replace(summary, "").jsTrim()
    val files = FILE_MARK.findAll(summary).count()
    return text.ifEmpty { if (files > 0) "ファイルを $files 件送った" else "指示を送った" }
}

/** JavaScript の `\s`（ECMAScript の WhiteSpace と LineTerminator。`jsTrim` が消す文字と同じ）。Kotlin の `\s` は ASCII の空白だけなので使わない。 */
private const val S = "[\t\n\u000B\u000C\r    -     　﻿]"

/** JavaScript の `.`（行の終わりの文字のほか）。Kotlin の `.` は U+0085 にも当たらないので使わない。 */
private const val DOT = "[^\n\r  ]"

/** JavaScript の `$`（m の旗なし）、文字列の終わり。Kotlin の `$` は終わりの改行の前でも当たるので使わない。 */
private const val END = "(?![\\s\\S])"

/** 頼んだ端末（Web の `/\s*\(by [^)]*\)\s*$/`）。 */
private val BY_DEVICE = Regex("""$S*\(by [^)]*\)$S*$END""")

/** プラグインの有効・無効（`/\s*\[(on|off)\]$/`）。 */
private val ON_OFF = Regex("""$S*\[(on|off)\]$END""")

/** 設定の値（`/ = .*$/`）。 */
private val SETTING_VALUE = Regex(""" = $DOT*$END""")

/** 開発中のプラグイン（`/\s*\[link\]$/`）。 */
private val LINK = Regex("""$S*\[link\]$END""")

/** Claude Code に信頼させた（`/\s*\[trust\]$/`）。 */
private val TRUST = Regex("""$S*\[trust\]$END""")

/** 作ったか、大きさ（`/(\s*\[(new|\d+KB)\])+$/`）。 */
private val FILE_MARKS = Regex("""($S*\[(new|[0-9]+KB)\])+$END""")

/** 止めたタスクの種類（`/\s*\[(all|shell|monitor|agent|workflow)\]$/`）。 */
private val TASK_KIND = Regex("""$S*\[(all|shell|monitor|agent|workflow)\]$END""")

/** 消した worktree の札（`/(\s*\[(branch|sessions|via): [^\]]*\]|\s*\[force\])+$/`）。 */
private val WORKTREE_MARKS = Regex("""($S*\[(branch|sessions|via): [^\]]*\]|$S*\[force\])+$END""")

/** 権限の確認への答え（`/^\[(allow|always|deny|answer|approve|revise)\]\s*(.*)$/`）。 */
private val ANSWER = Regex("""^\[(allow|always|deny|answer|approve|revise)\]$S*($DOT*)$END""")

/**
 * 答えずに断った質問と計画（`/^(AskUserQuestion|ExitPlanMode)\b\s*(.*)$/`）。JavaScript の `\b` は ASCII の英数字と `_` の境目なので、
 * その形で書く（Kotlin の `\b` は JVM の版によって、かなや漢字も英数字とみなす）。
 */
private val STOPPED = Regex("""^(AskUserQuestion|ExitPlanMode)(?![A-Za-z0-9_])$S*($DOT*)$END""")

/** 指示に付く札（`/\s*\[(model|effort|ultracode|fast|file|via): [^\]]*\]/g`）。 */
private val INPUT_MARKS = Regex("""$S*\[(model|effort|ultracode|fast|file|via): [^\]]*\]""")

/** 送ったファイル 1 つ（`/\[file: /g`）。 */
private val FILE_MARK = Regex("""\[file: """)
