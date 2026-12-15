// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.format

import gasho.core.protocol.EffortLevel
import gasho.core.protocol.GitHubRepo
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionStatus
import gasho.core.state.worktree.basename
import gasho.core.state.worktree.truthy
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.time.Instant

// Web の `apps/web/src/lib/format.ts` の写し（Gasho.Web e72a2cc）。`sessionLabel`・`basename` は worktree/SessionLabel.kt にある。
// `effortName` は `apps/web/src/components/session-controls.tsx` の `EFFORTS` の `name`。

/**
 * Web の `relativeTime`。[ms] が今（[now]）からどれだけ前か後か。45 秒未満は「たった今」、1 時間未満は分、1 日未満は時間で
 * （「1 分前」「2 時間後」）、それより離れたら [zone] での暦の日付の差で（「昨日」「一昨日」「明日」「3 日前」）。null と 0 は「-」。
 */
fun relativeTime(ms: Long?, now: Long, zone: TimeZone): String {
    if (ms == null || ms == 0L) return "-"
    val sec = (ms - now).toDouble() / 1000
    val a = abs(sec)
    if (a < 45) return "たった今"
    if (a < 3600) return jaRelative(jsRound(sec / 60).toLong(), RelativeUnit.Minute)
    if (a < 86400) return jaRelative(jsRound(sec / 3600).toLong(), RelativeUnit.Hour)
    return jaRelative(dayNumber(ms, zone) - dayNumber(now, zone), RelativeUnit.Day)
}

/** [ms] の、[zone] での日付の、1970-01-01 からの日数（夏時間の切り替わりをまたいでも 1 日に 1 ずつ増える）。 */
private fun dayNumber(ms: Long, zone: TimeZone): Long = Instant.fromEpochMilliseconds(ms).toLocalDateTime(zone).date.toEpochDays()

private enum class RelativeUnit(val word: String) { Minute("分"), Hour("時間"), Day("日") }

/** `Intl.RelativeTimeFormat("ja", { numeric: "auto" }).format(value, unit)`。数と単位の間は空白 1 つ、数は 3 桁ごとに区切る。 */
private fun jaRelative(value: Long, unit: RelativeUnit): String {
    if (unit == RelativeUnit.Day) {
        when (value) {
            -2L -> return "一昨日"
            -1L -> return "昨日"
            0L -> return "今日"
            1L -> return "明日"
            2L -> return "明後日"
        }
    }
    if (value == 0L) return "1 ${unit.word}以内"
    val count = groupDigits(if (value < 0) (-value).toString() else value.toString())
    return "$count ${unit.word}${if (value < 0) "前" else "後"}"
}

/** Web の `elapsedTime`。続いていることが [since] からどれだけ経ったか（「40秒」「12分」「1時間5分」「2日」）。先の時刻は「0秒」。 */
fun elapsedTime(since: Long, now: Long): String {
    val sec = maxOf(0L, (now - since).floorDiv(1000L))
    if (sec < 60) return "${sec}秒"
    val min = sec / 60
    if (min < 60) return "${min}分"
    val hours = min / 60
    if (hours < 24) return if (min % 60 != 0L) "${hours}時間${min % 60}分" else "${hours}時間"
    return "${hours / 24}日"
}

/**
 * Web の `clockTime`。ISO 8601 の日時を、[zone] での「時:分」で（`01:05`）。null・空・日時でない文字列は空の文字列。
 * Web は `new Date(iso)` が読める形をすべて読むが、ここは ISO 8601 の形だけを読む（JsDate.kt）。
 */
fun clockTime(iso: String?, zone: TimeZone): String {
    if (iso.isNullOrEmpty()) return ""
    val t = parseJsDate(iso, zone)?.toLocalDateTime(zone) ?: return ""
    return "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
}

/**
 * エポックからのミリ秒 [ms] の、[zone] での「時:分」（`01:05`）。Web の
 * `toLocaleTimeString("ja-JP", { hour: "2-digit", minute: "2-digit" })`（ホームの「送った指示」の時間帯の名前）と同じ文字。
 */
fun clockTime(ms: Long, zone: TimeZone): String {
    val t = Instant.fromEpochMilliseconds(ms).toLocalDateTime(zone)
    return "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"
}

/** Web の `STATUS_LABEL`。セッションの状態の言葉（作業中・確認待ち・待機中・不明）。知らない状態は、Web と同じく何も出さない（空の文字列）。 */
fun statusLabel(status: SessionStatus): String = when (status) {
    SessionStatus.Busy -> "作業中"
    SessionStatus.Waiting -> "確認待ち"
    SessionStatus.Idle -> "待機中"
    SessionStatus.Unknown -> "不明"
    else -> ""
}

/** Web の `waitingLabel`。確認待ちのセッションが何を待っているか（`claude agents` の言葉を日本語に）。知らない言葉はそのまま、無ければ null。 */
fun waitingLabel(waitingFor: String?): String? = when (val w = waitingFor.truthy()) {
    null -> null
    "permission prompt" -> "権限の確認"
    "input needed" -> "回答待ち"
    else -> w
}

/** Web の `waitingText`。ホームの画面の、確認待ちの説明。Gasho が持っている最後の確認が質問か計画なら、それを言う。 */
fun waitingText(s: SessionInfo): String = when (s.permissionRequests?.lastOrNull()?.toolName) {
    "AskUserQuestion" -> "質問への回答を待っています"
    "ExitPlanMode" -> "計画の承認を待っています"
    else -> waitingLabel(s.waitingFor) ?: "確認を待っています"
}

/** Web の `repoLabel`。GitHub のリポジトリなら `owner/name`、ほかはフォルダーの名前。 */
fun repoLabel(s: SessionInfo): String = s.github?.let { "${it.owner}/${it.name}" } ?: basename(s.cwd)

/** Web の `branchLabel`。ブランチの名前。Claude Code が git の外で書く「HEAD」と、無いときは null。 */
fun branchLabel(s: SessionInfo): String? {
    val branch = s.gitBranch.truthy() ?: return null
    return if (branch == "HEAD" && s.github == null) null else branch
}

/** Web の `formatCost`。ドルの額を小数 2 桁で（`$1.00`）。丸めは JavaScript の `toFixed(2)` と同じ（1.005 は 1.00）。null は null。 */
fun formatCost(usd: Double?): String? = usd?.let { "$" + jsToFixed(it, 2) }

/** Web の `githubTreeUrl`。GitHub のブランチのページ。`/` で分けた部分ごとに `encodeURIComponent` する（`feat/x` は `/` のまま）。 */
fun githubTreeUrl(repo: GitHubRepo, branch: String): String =
    "${repo.url}/tree/${branch.split('/').joinToString("/") { encodeUriComponent(it) }}"

/** Web の `githubCommitUrl`。GitHub のコミットのページ。 */
fun githubCommitUrl(repo: GitHubRepo, hash: String): String = "${repo.url}/commit/${encodeUriComponent(hash)}"

/** session-controls.tsx の `EFFORTS` の `name`（Low・Medium・High・xHigh・Max）。知らない段は、その値をそのまま返す。 */
fun effortName(effort: EffortLevel): String = when (effort) {
    EffortLevel.Low -> "Low"
    EffortLevel.Medium -> "Medium"
    EffortLevel.High -> "High"
    EffortLevel.Xhigh -> "xHigh"
    EffortLevel.Max -> "Max"
    else -> effort.value
}

private const val URI_MARKS = "-_.!~*'()"
private const val HEX = "0123456789ABCDEF"

/**
 * JavaScript の `encodeURIComponent`。英数字と `-_.!~*'()` のほかを、UTF-8 のバイトごとに `%XX` にする。
 * 対になっていないサロゲートは、JavaScript は URIError を投げるが、ここでは U+FFFD にして書く。
 */
fun encodeUriComponent(text: String): String = buildString {
    for (b in wellFormed(text).encodeToByteArray()) {
        val c = b.toInt() and 0xFF
        val ch = c.toChar()
        if (c < 0x80 && (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch in URI_MARKS)) {
            append(ch)
        } else {
            append('%').append(HEX[c shr 4]).append(HEX[c and 0xF])
        }
    }
}

/** 対になっていないサロゲートを U+FFFD にする（JavaScript の `toWellFormed()`）。 */
private fun wellFormed(text: String): String = buildString(text.length) {
    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            c.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate() -> {
                append(c).append(text[i + 1])
                i++
            }
            c.isSurrogate() -> append('�')
            else -> append(c)
        }
        i++
    }
}
