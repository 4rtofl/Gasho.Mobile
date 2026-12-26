// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import gasho.core.protocol.MachineInfo
import gasho.core.protocol.PlanLimits
import gasho.core.protocol.PlanUsage
import gasho.core.protocol.PlanUsageWindow
import gasho.core.protocol.UsageWindow
import gasho.core.testing.SampleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/** Web の `test/plan-usage.test.ts` の写し（スマホの書き方だけ）。リセットの時刻は、日本の時間帯で読む。 */
class PlanUsageTest {
    private val tokyo = TimeZone.of("Asia/Tokyo")
    private fun at(iso: String) = Instant.parse(iso).toEpochMilliseconds()
    private val weekReset = at("2026-11-18T08:00:00Z")
    private val week = PlanUsageWindow(36.0, weekReset)

    @Test
    fun 割合は_70_未満は周りと同じ_70_から黄_90_から赤() {
        assertEquals(Tone.Normal, toneOf(0))
        assertEquals(Tone.Normal, toneOf(69))
        assertEquals(Tone.Warn, toneOf(70))
        assertEquals(Tone.Warn, toneOf(89))
        assertEquals(Tone.Danger, toneOf(90))
        assertEquals(Tone.Danger, toneOf(100))
        assertEquals(0, clampPercent(-3.0))
        assertEquals(36, clampPercent(36.4))
        // /usage と同じく切り捨てる: 使い切る前に、使い切ったと出さない。
        assertEquals(99, clampPercent(99.7))
        assertEquals(100, clampPercent(140.0))
    }

    @Test
    fun トークンは_3_桁ごとに区切り_下の欄では短く書く() {
        assertEquals("72.4k", shortTokens(72_400))
        assertEquals("200k", shortTokens(200_000))
        assertEquals("1M", shortTokens(1_000_000))
        assertEquals("950", shortTokens(950))
        assertEquals("45,615", tokens(45_615))
        assertEquals("1,000,000", tokens(1_000_000))
        assertEquals("0", tokens(0))
    }

    @Test
    fun status_line_の上限は_working_server_で最後に返答したセッションのもの() {
        val mac = SampleWorld.macStudio(0)
        val s = mac.sessions.first()
        fun machine(vararg limits: PlanLimits?): MachineInfo = mac.copy(sessions = limits.mapIndexed { i, l -> s.copy(sessionId = "s$i", limits = l) })
        assertNull(latestStatusLineLimits(machine()))
        val older = PlanLimits(sevenDay = UsageWindow(35.0, weekReset), at = 100)
        val newer = PlanLimits(sevenDay = UsageWindow(36.0, weekReset), at = 200)
        assertEquals(newer, latestStatusLineLimits(machine(older, null, newer)))
    }

    private val read = PlanUsage(
        at = 500,
        available = true,
        fiveHour = PlanUsageWindow(0.0),
        sevenDay = week,
        sevenDaySonnet = PlanUsageWindow(4.0, weekReset),
        models = listOf(PlanUsage.ModelUsageWindow(0.0, weekReset, "Fable")),
    )

    @Test
    fun 詳しい表示は_get_usage_の上限を_5_時間から_モデルごとを最後に出す() {
        assertEquals(
            LimitsView.Shown(
                LimitsView.Source.Usage,
                500,
                listOf(
                    LimitRow("five-hour", LimitKind.FiveHour, "5時間の上限", window = PlanUsageWindow(0.0)),
                    LimitRow("seven-day", LimitKind.SevenDay, "週の上限（すべてのモデル）", window = week),
                    LimitRow("seven-day-sonnet", LimitKind.SevenDaySonnet, "週の上限（Sonnet）", window = PlanUsageWindow(4.0, weekReset)),
                    LimitRow("model:Fable", LimitKind.Model, "週の上限（Fable）", model = "Fable", window = PlanUsageWindow(0.0, weekReset)),
                ),
            ),
            limitsView(read, PlanLimits(sevenDay = UsageWindow(35.0, weekReset), at = 400)),
        )
    }

    @Test
    fun get_usage_のあとの返答は_status_line_の上限を出し_無い所は_get_usage_のものを読んだ時刻と残す() {
        val newer = PlanLimits(sevenDay = UsageWindow(40.0, weekReset), at = 9_000_000)
        assertEquals(
            LimitsView.Shown(
                LimitsView.Source.StatusLine,
                9_000_000,
                listOf(
                    LimitRow("five-hour", LimitKind.FiveHour, "5時間の上限", window = PlanUsageWindow(0.0), at = 500),
                    LimitRow("seven-day", LimitKind.SevenDay, "週の上限（すべてのモデル）", window = PlanUsageWindow(40.0, weekReset)),
                    LimitRow("seven-day-sonnet", LimitKind.SevenDaySonnet, "週の上限（Sonnet）", window = PlanUsageWindow(4.0, weekReset), at = 500),
                    LimitRow("model:Fable", LimitKind.Model, "週の上限（Fable）", model = "Fable", window = PlanUsageWindow(0.0, weekReset), at = 500),
                ),
            ),
            limitsView(read, newer),
        )
    }

    @Test
    fun get_usage_が無ければ_status_line_を出し_どちらも無ければ出さず_プランが無ければ無いと出す() {
        val line = PlanLimits(sevenDay = UsageWindow(36.0, weekReset), at = 600)
        val onlyWeek = LimitsView.Shown(LimitsView.Source.StatusLine, 600, listOf(LimitRow("seven-day", LimitKind.SevenDay, "週の上限（すべてのモデル）", window = week)))
        assertEquals(onlyWeek, limitsView(null, line))
        assertNull(limitsView(null, null))
        assertEquals(LimitsView.None, limitsView(PlanUsage(at = 1, available = false, models = emptyList()), null))
        // get_usage で読めないログイン（claude setup-token）も、status line から上限を受け取る。
        assertEquals(onlyWeek, limitsView(PlanUsage(at = 700, available = false, models = emptyList()), line))
    }

    @Test
    fun リセットは_今日なら時刻_あとなら日付と曜日も書き_過ぎたらリセット済み() {
        // 東京の 11 月 15 日（日）0:00。
        val now = at("2026-11-14T15:00:00Z")
        assertEquals("17:00 にリセット", resetLabel(at("2026-11-15T08:00:00Z"), now, tokyo))
        assertEquals("11月18日（水）17:00 にリセット", resetLabel(weekReset, now, tokyo))
        assertEquals("9:05 にリセット", resetLabel(at("2026-11-15T00:05:00Z"), now, tokyo))
        // Claude.ai は週の上限を 13:59:59.7、モデルのものを 14:00:00 と言う: どちらも 23:00。
        assertEquals("11月21日（土）23:00 にリセット", resetLabel(at("2026-11-21T13:59:59.707Z"), now, tokyo))
        assertEquals("11月21日（土）23:00 にリセット", resetLabel(at("2026-11-21T14:00:00Z"), now, tokyo))
        assertEquals("リセット済み", resetLabel(now - 1, now, tokyo))
        assertEquals("リセット済み", resetLabel(now, now, tokyo))
        // 下の欄の短い書き方: 5 時間の上限は残り、ほかは今日なら時刻、あとなら日付。
        assertEquals("1h05m 後", shortReset(LimitKind.FiveHour, now + 65 * 60_000, now, tokyo))
        assertEquals("0h00m 後", shortReset(LimitKind.FiveHour, now - 1, now, tokyo))
        assertEquals("17:00 まで", shortReset(LimitKind.SevenDay, at("2026-11-15T08:00:00Z"), now, tokyo))
        assertEquals("11/21 まで", shortReset(LimitKind.Model, at("2026-11-21T13:59:59.707Z"), now, tokyo))
    }

    @Test
    fun 上限はリセットまで割合を出し_そのあとは出さない() {
        val now = at("2026-11-14T15:00:00Z")
        assertEquals(36, shownPercent(PlanUsageWindow(36.6, now + 1), now))
        assertEquals(100, shownPercent(PlanUsageWindow(104.0, now + 1), now))
        assertEquals(36, shownPercent(PlanUsageWindow(36.6), now))
        for (resetsAt in listOf(now, now - 1)) assertNull(shownPercent(PlanUsageWindow(36.0, resetsAt), now))
    }

    @Test
    fun 下の欄は_5_時間と週とモデルごとの上限を_短い名前で出す() {
        val rows = footerRows(limitsView(read, null))
        assertEquals(listOf("5h", "週", "Fable"), rows.map { shortLabel(it, phone = true) })
        assertEquals(listOf("5時間", "週", "Fable 週"), rows.map { shortLabel(it, phone = false) })
        assertEquals(emptyList(), footerRows(limitsView(PlanUsage(at = 1, available = false, models = emptyList()), null)))
        assertEquals(emptyList(), footerRows(null))
    }
}
