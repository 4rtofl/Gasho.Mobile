// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.format

import gasho.core.protocol.EffortLevel
import gasho.core.protocol.GitHubRepo
import gasho.core.protocol.PermissionRequestInfo
import gasho.core.protocol.RcMode
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionStatus
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

/**
 * Web の `apps/web/test/format.test.ts` の写し（`sessionLabel` の分は worktree/SessionLabelTest.kt）。
 * Web の `new Date(2026, 11, 4, 9, 0)` のような手元の時刻は、日本時間の日時として作る。足した例の値は、node（v25.9.0、ICU 78.3）で
 * Web の関数が出す文字を確かめたもの。
 */
class FormatTest {
    private val tokyo = TimeZone.of("Asia/Tokyo")
    private val now = utc("2026-11-14T16:00:00Z")

    private fun utc(iso: String): Long = Instant.parse(iso).toEpochMilliseconds()

    /** 日本時間の日時。月は 1 から数える（Web の `new Date(2026, 11, 4)` は 12 月 4 日）。 */
    private fun tokyo(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime(year, month, day, hour, minute).toInstant(tokyo).toEpochMilliseconds()

    private fun session(
        cwd: String = "/src/app",
        waitingFor: String? = null,
        permissionRequests: List<PermissionRequestInfo>? = null,
        github: GitHubRepo? = null,
        gitBranch: String? = null,
    ) = SessionInfo(
        sessionId = "0123456789abcdef",
        cwd = cwd,
        status = SessionStatus.Waiting,
        rcMode = RcMode.None,
        prLinks = emptyList(),
        waitingFor = waitingFor,
        permissionRequests = permissionRequests,
        github = github,
        gitBranch = gitBranch,
    )

    private fun ask(toolName: String) = PermissionRequestInfo(id = "p", toolName = toolName, input = "", at = 0)

    private val github = GitHubRepo(owner = "4rtofl", name = "Gasho", url = "https://github.com/4rtofl/Gasho")

    @Test
    fun 続いている時間は_秒_分_時間と分_日で書く() {
        assertEquals("40秒", elapsedTime(now - 40_000, now))
        assertEquals("12分", elapsedTime(now - 12 * 60_000 - 5_000, now))
        assertEquals("1時間5分", elapsedTime(now - 65 * 60_000, now))
        assertEquals("2時間", elapsedTime(now - 2 * 3600_000, now))
        assertEquals("2日", elapsedTime(now - 50 * 3600_000L, now))
        // working server の時計が少し進んでいるとき。
        assertEquals("0秒", elapsedTime(now + 3_000, now))
    }

    @Test
    fun どれだけ前かは_45_秒まではたった今_そのあと分_時間_日で_前にも後にも書く() {
        assertEquals("-", relativeTime(null, now, tokyo))
        assertEquals("-", relativeTime(0, now, tokyo))
        assertEquals("たった今", relativeTime(now - 44_000, now, tokyo))
        assertEquals("たった今", relativeTime(now + 44_000, now, tokyo))
        assertEquals("1 分前", relativeTime(now - 46_000, now, tokyo))
        assertEquals("59 分前", relativeTime(now - 59 * 60_000, now, tokyo))
        assertEquals("1 時間前", relativeTime(now - 61 * 60_000, now, tokyo))
        assertEquals("2 時間後", relativeTime(now + 2 * 3600_000, now, tokyo))
        assertEquals("昨日", relativeTime(now - 25 * 3600_000L, now, tokyo))
        assertEquals("3 日前", relativeTime(now - 3 * 86400_000L, now, tokyo))
    }

    @Test
    fun 日で書くときは暦の日付で数える_昨日は時刻にかかわらず前の日の日付() {
        val morning = tokyo(2026, 12, 4, 9, 0)
        assertEquals("昨日", relativeTime(tokyo(2026, 12, 3, 0, 30), morning, tokyo))
        assertEquals("一昨日", relativeTime(tokyo(2026, 12, 2, 23, 0), morning, tokyo))
        assertEquals("明日", relativeTime(tokyo(2026, 12, 5, 23, 0), morning, tokyo))
        val midnight = tokyo(2026, 12, 4, 0, 30)
        assertEquals("一昨日", relativeTime(tokyo(2026, 12, 2, 23, 0), midnight, tokyo))
        assertEquals("4 日前", relativeTime(tokyo(2026, 11, 30, 12, 0), midnight, tokyo))
    }

    @Test
    fun どれだけ前かの境目は_Math_round_と_Intl_RelativeTimeFormat_と同じ() {
        // 45 秒ちょうどから分。-0.75 分は 1 分。
        assertEquals("1 分前", relativeTime(now - 45_000, now, tokyo))
        // Math.round は、ちょうど真ん中を大きい方へ丸める（-59.5 は -59、59.5 は 60）。
        assertEquals("59 分前", relativeTime(now - 59 * 60_000 - 30_000, now, tokyo))
        assertEquals("60 分後", relativeTime(now + 59 * 60_000 + 30_000, now, tokyo))
        assertEquals("1 時間前", relativeTime(now - 3600_000, now, tokyo))
        assertEquals("23 時間前", relativeTime(now - 23 * 3600_000 - 1800_000, now, tokyo))
        assertEquals("24 時間後", relativeTime(now + 23 * 3600_000 + 1800_000, now, tokyo))
        // 24 時間ちょうどから日。
        assertEquals("昨日", relativeTime(now - 86400_000, now, tokyo))
        assertEquals("明日", relativeTime(now + 25 * 3600_000L, now, tokyo))
        assertEquals("明後日", relativeTime(now + 2 * 86400_000L, now, tokyo))
        assertEquals("3 日後", relativeTime(now + 3 * 86400_000L, now, tokyo))
        // 大きい数は 3 桁ごとに区切る。
        assertEquals("1,234 日前", relativeTime(now - 1234 * 86400_000L, now, tokyo))
    }

    @Test
    fun 夏時間が終わる_25_時間の日は_24_時間離れても同じ日付なら今日() {
        val newYork = TimeZone.of("America/New_York")
        // 2026-11-01 0:10（夏時間）と、その 24 時間後の 23:10（標準時）。
        val start = utc("2026-11-01T04:10:00Z")
        assertEquals("今日", relativeTime(start + 86400_000, start, newYork))
    }

    @Test
    fun 時刻は時と分で書き_時刻でないものは空にする() {
        assertEquals("01:05", clockTime("2026-11-14T16:05:00Z", tokyo))
        assertEquals("", clockTime(null, tokyo))
        assertEquals("", clockTime("not a time", tokyo))
        // ミリ秒からも、同じ時刻を書く（ホームの「送った指示」の時間帯の名前）。
        assertEquals("01:05", clockTime(1_794_672_300_000L, tokyo))
    }

    @Test
    fun 時刻の文字列は_V8_の_new_Date_と同じく読む() {
        assertEquals("01:05", clockTime("2026-11-14T16:05:00.123Z", tokyo))
        assertEquals("00:00", clockTime("2026-11-14T15:00:00Z", tokyo))
        assertEquals("16:05", clockTime("2026-11-14T16:05:00+09:00", tokyo))
        assertEquals("06:35", clockTime("2026-11-14T16:05:00-05:30", tokyo))
        assertEquals("16:05", clockTime("2026-11-14T16:05:00+0900", tokyo))
        assertEquals("01:05", clockTime("2026-11-14t16:05:00z", tokyo))
        assertEquals("01:05", clockTime("2026-11-14 16:05:00Z", tokyo))
        // 時差の無い日時は手元の時刻、日付だけは UTC。
        assertEquals("16:05", clockTime("2026-11-14T16:05:00", tokyo))
        assertEquals("09:00", clockTime("2026-11-14", tokyo))
        assertEquals("", clockTime("2026-11-14T24:00:01Z", tokyo))
        assertEquals("", clockTime("", tokyo))
    }

    @Test
    fun 日時の文字列から_V8_と同じ時刻を読む() {
        // 値は node の `new Date(text).getTime()`（TZ=Asia/Tokyo）。
        val cases = mapOf(
            "2026-11-14T16:05:00Z" to 1794672300000,
            "2026-11-14T16:05:00.9999Z" to 1794672300999,
            "2026-11-14T16:05Z" to 1794672300000,
            "2026-11-14T16:05:00.5" to 1794639900500,
            "2026-11-14T24:00" to 1794668400000,
            "2026-11-14T24:00:00.000Z" to 1794700800000,
            "2026-11-14Z" to 1794614400000,
            "2026-11" to 1793491200000,
            "2026" to 1767225600000,
            "+002026-11" to 1793491200000,
            "2026-02-29T00:00:00Z" to 1772323200000,
            "2026-02-30T00:00:00Z" to 1772409600000,
            "2026-04-31T00:00:00Z" to 1777593600000,
            "2026-11-14T16:05:00+23:59" to 1794585960000,
            "2026-11-14T16:05:00.123+09:00" to 1794639900123,
            "+275760-09-13T00:00:00Z" to 8640000000000000,
            "-271821-04-20T00:00:00Z" to -8640000000000000,
        )
        for ((text, ms) in cases) assertEquals(ms, parseJsDate(text, tokyo)?.toEpochMilliseconds(), text)
        val invalid = listOf(
            "2026-02-32T00:00:00Z", "2026-13-01T00:00:00Z", "2026-00-10T00:00:00Z", "2026-11-00T00:00:00Z",
            "2026-11-14T23:60:00Z", "2026-11-14T16:05:60Z", "2026-11-14T24:00:00.001Z", "2026-11-14T16:05:00+24:00",
            "2026-11-14T16:05:00+09:60", "2026-11-14T16:05:00+09", "2026-11-14T16Z", "2026-11-14T", "2026-11-14T1:05:00Z",
            "2026-11-14T16:05:00.Z", "2026-11-14T16:05:00 Z", " 2026-11-14T16:05:00Z", "20261114", "-000000-01-01T00:00:00Z",
            "275760-09-13T00:00:00Z", "+275760-09-13T00:00:00.001Z", "-271821-04-19T23:59:59.999Z",
        )
        for (text in invalid) assertNull(parseJsDate(text, tokyo), text)
    }

    @Test
    fun V8_が読む_ISO_8601_でない形は読まない() {
        // Web（V8）は "16:05"・"01:05"・"09:00" を出す。ここは ISO 8601 の形だけを読む。
        assertEquals("", clockTime("2026/11/14 16:05", tokyo))
        assertEquals("", clockTime("Sat Nov 14 2026 16:05:00 GMT+0000", tokyo))
        assertEquals("", clockTime("2026-1-14", tokyo))
    }

    @Test
    fun 状態の言葉は_STATUS_LABEL_と同じ_知らない状態は何も出さない() {
        assertEquals("作業中", statusLabel(SessionStatus.Busy))
        assertEquals("確認待ち", statusLabel(SessionStatus.Waiting))
        assertEquals("待機中", statusLabel(SessionStatus.Idle))
        assertEquals("不明", statusLabel(SessionStatus.Unknown))
        assertEquals("", statusLabel(SessionStatus("sleeping")))
    }

    @Test
    fun 確認待ちのセッションが待っているものは_Gasho_が持つ質問か計画_ほかは_claude_agents_の言葉() {
        assertEquals("質問への回答を待っています", waitingText(session(permissionRequests = listOf(ask("Bash"), ask("AskUserQuestion")))))
        assertEquals("計画の承認を待っています", waitingText(session(permissionRequests = listOf(ask("ExitPlanMode")))))
        assertEquals("権限の確認", waitingText(session(permissionRequests = listOf(ask("Bash")), waitingFor = "permission prompt")))
        assertEquals("回答待ち", waitingText(session(waitingFor = "input needed")))
        assertEquals("something new", waitingText(session(waitingFor = "something new")))
        assertEquals("確認を待っています", waitingText(session()))
    }

    @Test
    fun 待っているものの言葉は_無ければ_null_知らない言葉はそのまま() {
        assertNull(waitingLabel(null))
        assertNull(waitingLabel(""))
        assertEquals("権限の確認", waitingLabel("permission prompt"))
        assertEquals("回答待ち", waitingLabel("input needed"))
        assertEquals("something new", waitingLabel("something new"))
        assertEquals("確認を待っています", waitingText(session(waitingFor = "")))
    }

    @Test
    fun リポジトリは_GitHub_なら_owner_name_ほかはフォルダー_リポジトリの外の_HEAD_はブランチにしない() {
        assertEquals("4rtofl/Gasho", repoLabel(session(github = github)))
        assertEquals("app", repoLabel(session(cwd = "/src/app/")))
        assertNull(branchLabel(session(gitBranch = "HEAD")))
        assertEquals("HEAD", branchLabel(session(gitBranch = "HEAD", github = github)))
        assertEquals("feat/x", branchLabel(session(gitBranch = "feat/x")))
        assertNull(branchLabel(session()))
        assertNull(branchLabel(session(gitBranch = "")))
    }

    @Test
    fun GitHub_のブランチとコミットへのリンクは_ブランチの_スラッシュ_を残してほかを符号にする() {
        assertEquals("https://github.com/4rtofl/Gasho/tree/feat/126-unit%20tests%231", githubTreeUrl(github, "feat/126-unit tests#1"))
        assertEquals("https://github.com/4rtofl/Gasho/commit/f56b3ce", githubCommitUrl(github, "f56b3ce"))
        assertEquals("\$1.00", formatCost(1.005))
        assertNull(formatCost(null))
    }

    @Test
    fun リンクの符号は_encodeURIComponent_と同じ() {
        val tree = "https://github.com/4rtofl/Gasho/tree/"
        assertEquals(tree + "%E6%97%A5%E6%9C%AC%E8%AA%9E", githubTreeUrl(github, "日本語"))
        assertEquals(tree + "a%2Bb%3Dc%26d%3F", githubTreeUrl(github, "a+b=c&d?"))
        assertEquals(tree + "-_.!~*'()", githubTreeUrl(github, "-_.!~*'()"))
        assertEquals(tree + "a//b", githubTreeUrl(github, "a//b"))
        assertEquals(tree + "%F0%9F%98%80", githubTreeUrl(github, "😀"))
        assertEquals(tree + "%252F", githubTreeUrl(github, "%2F"))
        assertEquals(tree, githubTreeUrl(github, ""))
        // Web は URIError を投げる。ここは U+FFFD にして書く。
        assertEquals(tree + "a%EF%BF%BD", githubTreeUrl(github, "a\uD800"))
    }

    @Test
    fun 額は_toFixed_2_と同じく_double_の値そのものを丸める() {
        assertEquals("\$0.00", formatCost(0.0))
        assertEquals("\$0.00", formatCost(-0.0))
        assertEquals("\$-0.00", formatCost(-0.001))
        assertEquals("\$-0.01", formatCost(-0.005))
        assertEquals("\$0.01", formatCost(0.005))
        assertEquals("\$0.01", formatCost(0.015))
        assertEquals("\$0.03", formatCost(0.025))
        assertEquals("\$0.13", formatCost(0.125))
        assertEquals("\$0.04", formatCost(0.045))
        assertEquals("\$1.25", formatCost(1.255))
        assertEquals("\$1.45", formatCost(1.45))
        assertEquals("\$2.67", formatCost(2.675))
        assertEquals("\$10.23", formatCost(10.235))
        assertEquals("\$0.30", formatCost(0.1 + 0.2))
        assertEquals("\$100.00", formatCost(99.995))
        assertEquals("\$1234.50", formatCost(1234.5))
        assertEquals("\$-1234.57", formatCost(-1234.567))
        assertEquals("\$1000000000000000.25", formatCost(1e15 + 0.3))
        assertEquals("\$4503599627370496.00", formatCost(2.0.pow(52) + 0.5))
        assertEquals("\$73786976294838206464.00", formatCost(2.0.pow(66)))
        assertEquals("\$100000000000000000000.00", formatCost(1e20))
        assertEquals("\$123456789012345683968.00", formatCost(123456789012345680000.0))
        assertEquals("\$1e+21", formatCost(1e21))
        assertEquals("\$1.5e+22", formatCost(1.5e22))
        assertEquals("\$0.00", formatCost(Double.MIN_VALUE))
        assertEquals("\$NaN", formatCost(Double.NaN))
        assertEquals("\$Infinity", formatCost(Double.POSITIVE_INFINITY))
        assertEquals("\$-Infinity", formatCost(Double.NEGATIVE_INFINITY))
    }

    @Test
    fun effort_の名前は_EFFORTS_の_name_知らない段はその値() {
        assertEquals("Low", effortName(EffortLevel.Low))
        assertEquals("Medium", effortName(EffortLevel.Medium))
        assertEquals("High", effortName(EffortLevel.High))
        assertEquals("xHigh", effortName(EffortLevel.Xhigh))
        assertEquals("Max", effortName(EffortLevel.Max))
        assertEquals("ultra", effortName(EffortLevel("ultra")))
    }
}
