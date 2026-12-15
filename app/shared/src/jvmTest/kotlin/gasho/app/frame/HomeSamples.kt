// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.app.frame

import gasho.core.protocol.MachineHookEvent
import gasho.core.protocol.TokenHour
import gasho.core.protocol.TokenUsage
import gasho.core.state.AppState
import gasho.core.testing.SampleSenju
import gasho.core.testing.SampleWorld
import gasho.core.testing.SampleWorld.Ids
import gasho.core.testing.SampleWorld.MAC_STUDIO

// 回 4 のホームの見本: 過去 48 時間に使ったトークンと、最近 Gasho に頼んだ操作。Web の見本には無いので、アプリで決めた値にする。

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE

/**
 * [state] の mac-studio の 3 つのセッションに、[now] までの 48 時間の 1 時間ごとのトークンを持たせる（作業中が多く、確認待ち・待機中は少ない）。
 * キャッシュからの読み込みが一番多く、入力・出力は少ない（Claude Code の使い方に近い割合）。
 */
internal fun withTokens(state: AppState, now: Long): AppState {
    val hourNow = now / HOUR * HOUR
    fun hours(scale: Long, every: Int) = (0 until 48).filter { it % every == 0 }.map { h ->
        val n = scale * (1 + (h * 7) % 5)
        TokenHour(hourNow - h * HOUR, TokenUsage(input = n / 20, output = n / 8, cacheWrite = n / 5, cacheRead = n))
    }
    val byId = mapOf(
        Ids.BUSY to hours(42_000, 1),
        Ids.WAITING to hours(18_000, 2),
        Ids.IDLE to hours(6_500, 3),
    )
    return state.copy(
        machines = state.machines.map { m ->
            if (m.id != MAC_STUDIO) m else m.copy(sessions = m.sessions.map { s -> byId[s.sessionId]?.let { s.copy(tokenHours = it) } ?: s })
        },
    )
}

/** 最近 Gasho に頼んだ操作: 起動、指示、権限の答え、ファイルの保存、worktree の削除、プラグイン、gasho-daemon の更新、セッションの削除。 */
internal fun withOperations(state: AppState, now: Long): AppState {
    fun op(minutesAgo: Long, event: String, summary: String?, sessionId: String = "") =
        MachineHookEvent(sessionId = sessionId, event = event, at = now - minutesAgo * MINUTE, summary = summary, machine = MAC_STUDIO)
    return state.copy(
        operations = listOf(
            op(300, "Gasho:session.launch", "/Users/me/src/gasho-app [trust] (by iPhone)"),
            op(180, "Gasho:daemon.update", "0.40.2 → 0.41.0"),
            op(95, "Gasho:plugin.enable", "GitHub [on]"),
            op(52, "Gasho:worktree.remove", "/Users/me/src/gasho-app-issue-31 [branch: feat/31] [sessions: a]"),
            op(30, "Gasho:file.write", "notes/plan.md [new] [2KB]", Ids.IDLE),
            op(12, "Gasho:permission.answer", "[allow] Bash npm test", Ids.WAITING),
            op(6, "Gasho:session.remove", "古い調べもの", "gone-session"),
            op(2, "Gasho:session.input", "ログイン画面のエラーの文を、Web と同じにしてください [model: opus] (by iPhone)", Ids.BUSY),
        ),
    )
}

/** トークンと操作のある見本（オフラインの working server を含む）。 */
internal fun busyHome(now: Long): AppState = withOperations(withTokens(SampleWorld.appState(now, offline = true), now), now)

/**
 * [busyHome] に、エージェントの画面の操作（Beta 機能 senju、4rtofl/Gasho.Mobile#61）を足す。#42 が DELL-PC で続けて呼んだ 7 回
 * （「画面の操作 7 回・DELL-PC」の 1 行にまとまる）と、#3 が止まっている ubuntu-x11 を撮ろうとして断られた 1 回。
 */
internal fun screenHome(now: Long): AppState {
    val home = busyHome(now)
    fun op(minutesAgo: Long, command: String, summary: String, sessionId: String = Ids.BUSY) =
        MachineHookEvent(sessionId = sessionId, event = "Gasho:screen.$command", at = now - minutesAgo * MINUTE, summary = summary, machine = MAC_STUDIO)
    val screen = listOf(
        op(20, "screenshot", "DELL-PC: 撮る → 済み"),
        op(19, "click", "DELL-PC: 押す (412, 236) → 済み"),
        op(18, "type_text", "DELL-PC: 打つ「ログインできません」 → 済み"),
        op(17, "key", "DELL-PC: キー Enter → 済み"),
        op(16, "wait", "待つ 2 秒"),
        op(15, "zoom", "DELL-PC: 寄る (380, 200, 320, 120) → 済み"),
        op(14, "scroll", "DELL-PC: 回す ↓ 3 → 済み"),
        op(9, "screenshot", "ubuntu-x11: 撮る → 断られた（止まっている）", Ids.WAITING),
    )
    return SampleSenju.world(home.copy(operations = (home.operations + screen).sortedBy { it.at }), now, ask = null)
}
