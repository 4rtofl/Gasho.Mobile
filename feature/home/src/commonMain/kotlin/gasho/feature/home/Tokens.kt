// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.TokenDay
import gasho.core.protocol.TokenUsage
import gasho.core.state.AppState
import gasho.core.state.format.compactNumber
import gasho.core.state.format.shareText
import gasho.core.state.sumTokenDays
import gasho.core.state.tokenDayOf
import gasho.core.state.worktree.sessionLabel
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

// Web の `views/home.tsx` の `tokenTrend`・`TokenBreakdown`・`TokenHeatmap` に出す値。

private const val HOUR = 3_600_000L

/** トークンの種類（Web の `TOKEN_KINDS`。色は画面の側で、種類ごとに決める）。 */
enum class TokenKind(val label: String) {
    Input("入力"),
    Output("出力"),
    CacheWrite("キャッシュへの書き込み"),
    CacheRead("キャッシュからの読み込み"),
    ;

    fun of(u: TokenUsage): Long = when (this) {
        Input -> u.input
        Output -> u.output
        CacheWrite -> u.cacheWrite
        CacheRead -> u.cacheRead
    }
}

/** 内訳の 1 行: 種類、量（「7.6万」）、全体に占める割合（「33.3%」）。[value] は量そのもの（棒の長さ）。 */
data class TokenKindLine(val kind: TokenKind, val value: Long, val amount: String, val share: String)

/** セッションごとの量の 1 行。[key] は「working server の id/セッションの id」。 */
data class SessionTokens(val key: String, val label: String, val total: Long, val amount: String)

/**
 * 過去 24 時間（今の時とその前の 23 時間）に、ホームに出すセッションが使ったトークン（Web の `TokenTrend`）。
 * [trend] は 2 時間ごとの 12 の値、[labels] はその時間帯（「12時〜14時」）。[kinds] は種類ごと、[sessions] はセッションごと（多い順）。
 * [previous] はその前の 24 時間の量で、使っていなければ null。
 */
data class TokenTile(
    val total: Long,
    val trend: List<Long>,
    val labels: List<String>,
    val kinds: List<TokenKindLine>,
    val sessions: List<SessionTokens>,
    val previous: Long?,
)

/** ヒートマップのタイルに出すもの（Web の `TokenHeatmap`）。 */
sealed interface TokenHeatmapState {
    /** まだ答えが届いていない（「読み込んでいます…」）。 */
    data object Loading : TokenHeatmapState

    /** 日ごとの量を送る gasho-daemon が無い。 */
    data object NotReported : TokenHeatmapState

    /** 送る gasho-daemon はあるが、まだ 1 日も使っていない。 */
    data object Empty : TokenHeatmapState

    /** すべての working server の日ごとの量（古い日から）と、最後に出す日（今日。日本時間）。 */
    data class Days(val days: List<TokenDay>, val endDate: String) : TokenHeatmapState
}

/** [machine] の [session] の組（ホームに出す順）。 */
internal data class SessionRow(val machine: MachineInfo, val s: SessionInfo)

/** [rows] のセッションが、過去 24 時間に使ったトークン（Web の `tokenTrend`）。時間帯の名前は [zone] の時で書く。 */
internal fun tokenTile(rows: List<SessionRow>, now: Long, zone: TimeZone): TokenTile {
    val hourNow = now.floorDiv(HOUR) * HOUR
    val start = hourNow - 23 * HOUR
    val steps = LongArray(12)
    val byKind = LongArray(TokenKind.entries.size)
    val bySession = mutableListOf<SessionTokens>()
    var previous = 0L
    for ((machine, s) in rows) {
        var mine = 0L
        for ((hour, u) in s.tokenHours.orEmpty()) {
            val n = TokenKind.entries.sumOf { it.of(u) }
            if (hour in start..hourNow) {
                steps[((hour - start) / (2 * HOUR)).toInt()] += n
                TokenKind.entries.forEach { byKind[it.ordinal] += it.of(u) }
                mine += n
            } else if (hour >= start - 24 * HOUR && hour < start) {
                previous += n
            }
        }
        if (mine > 0) bySession += SessionTokens("${machine.id}/${s.sessionId}", sessionLabel(s), mine, compactNumber(mine))
    }
    val total = byKind.sum()
    fun hm(ms: Long) = "${Instant.fromEpochMilliseconds(ms).toLocalDateTime(zone).hour}時"
    return TokenTile(
        total = total,
        trend = steps.toList(),
        labels = List(12) { i -> "${hm(start + i * 2 * HOUR)}〜${hm(start + (i + 1) * 2 * HOUR)}" },
        kinds = TokenKind.entries.map {
            val v = byKind[it.ordinal]
            TokenKindLine(it, v, compactNumber(v), shareText(v.toDouble(), total.toDouble()))
        },
        sessions = bySession.sortedByDescending { it.total },
        previous = previous.takeIf { it > 0 },
    )
}

/** ヒートマップのタイルに出すもの。[AppState.tokenDays] が null なら、まだ答えが届いていない。 */
internal fun tokenHeatmap(state: AppState, now: Long): TokenHeatmapState {
    val byMachine = state.tokenDays ?: return TokenHeatmapState.Loading
    val days = sumTokenDays(byMachine)
    return when {
        days.isNotEmpty() -> TokenHeatmapState.Days(days, tokenDayOf(now))
        state.tokenDaysReported -> TokenHeatmapState.Empty
        else -> TokenHeatmapState.NotReported
    }
}
