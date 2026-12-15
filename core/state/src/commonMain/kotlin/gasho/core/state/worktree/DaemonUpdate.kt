// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.DaemonUpdateStep
import gasho.core.protocol.LatestVersions
import gasho.core.protocol.MachineInfo
import kotlin.math.roundToLong
import kotlin.math.sign
import kotlin.time.Duration.Companion.minutes

// Web の `apps/web/src/lib/daemon-update.ts` の写し（Gasho.Web de26cba）。Gasho から gasho-daemon を更新する（`daemon.update`）:
// working server の行が言うことと、更新があるか。ドロワーの「端末」の「更新」の札と、端末の画面の更新の欄に使う。

/** Gasho から更新できるかを言わない古い gasho-daemon を、Gasho から更新できるようにするコマンド。 */
const val INSTALL_COMMAND: String = "npx @4rtofl/gasho-daemon@latest service install"

/** 動かし直してから、行が working server のログを見るよう勧めるまでの時間。 */
const val RESTART_SLOW_MS: Long = 2 * 60_000L

/** 更新の段の言葉（Web の `STEP_LABEL`）。知らない段は、Web と同じく何も出さない。 */
fun stepLabel(step: DaemonUpdateStep): String = when (step) {
    DaemonUpdateStep.Install -> "新しいバージョンを取り込んでいます"
    DaemonUpdateStep.Check -> "起動できるか確かめています"
    DaemonUpdateStep.Wait -> "送るのを待っている入力を、送り終えるまで待っています"
    DaemonUpdateStep.Restart -> "切り替えて、動かし直しています"
    DaemonUpdateStep.Trial -> "新しいバージョンを確かめています"
    else -> ""
}

/** 確かめる長さを画面の言い方で: ちょうどの分なら分、ほかは秒。 */
fun trialLength(ms: Long): String = if (ms % 60_000 == 0L) "${ms / 60_000}分" else "${(ms / 1000.0).roundToLong()}秒"

/** 新しい gasho-daemon を確かめているあいだ、working server の行が言うこと。gasho-daemon が言えば長さも。 */
fun trialLabel(trialMs: Long?): String {
    val length = if (trialMs != null) "${trialLength(trialMs)}ほど。" else ""
    return "${stepLabel(DaemonUpdateStep.Trial)}（${length}起動できなければ、自動で前のバージョンに戻ります）"
}

/** [a] が [b] より古ければ -1、同じなら 0、新しければ 1（x.y.z。無い部分は 0、数でない部分も 0）。 */
fun compareVersions(a: String, b: String): Int {
    val pa = a.split('.').map { jsParseInt(it) ?: 0.0 }
    val pb = b.split('.').map { jsParseInt(it) ?: 0.0 }
    for (i in 0 until 3) {
        val d = (pa.getOrNull(i) ?: 0.0) - (pb.getOrNull(i) ?: 0.0)
        if (d != 0.0) return d.sign.toInt()
    }
    return 0
}

/** working server の gasho-daemon を、今、更新できる版。無ければ null。 */
fun updateTo(m: MachineInfo, latest: LatestVersions?): String? {
    val to = latest?.daemon.truthy() ?: return null
    val u = m.update
    if (!m.connected || u == null || !u.canUpdate) return null
    val progress = u.progress
    if (progress != null && progress.step != DaemonUpdateStep.Trial) return null
    val now = m.daemonVersion.truthy()
    return if (now == null || compareVersions(to, now) > 0) to else null
}

/**
 * ドロワー（「端末」の札）が知らせる版: 更新できる版。ただし、gasho-daemon がその版からひとりでに戻ったとき（起動できなかった。
 * 行に理由を出し、更新はまだ選べる）は知らせない。
 */
fun updateToTell(m: MachineInfo, latest: LatestVersions?): String? {
    val to = updateTo(m, latest) ?: return null
    return if (m.update?.rolledBack?.from != to) to else null
}

/** working server が動かしている版より新しい gasho-daemon が公開されているか（Gasho から更新できてもできなくても）。 */
fun newerPublished(m: MachineInfo, latest: LatestVersions?): Boolean {
    val to = latest?.daemon.truthy() ?: return false
    val now = m.daemonVersion.truthy() ?: return false
    return compareVersions(to, now) > 0
}

/** Rust の版（1.x から）のリリースを置くリポジトリ。TypeScript の版（0.x）は旧モノレポ 4rtofl/Gasho.Legacy のもの。 */
private fun rustRepository(program: String) = if (program == "hub") "4rtofl/Gasho.Hub" else "4rtofl/Gasho.Daemon"

private fun isRust(version: String) = (jsParseInt(version.split('.')[0]) ?: 0.0) >= 1

/**
 * gasho-daemon（`daemon`）か Gasho サーバー（`hub`）の 2 つの版のあいだの変更（GitHub）。リリースのタグは `<program>-v<版>` で、
 * TypeScript の版（0.x）は旧モノレポ 4rtofl/Gasho.Legacy に、Rust の版（1.x から）はそれぞれのリポジトリにある。TypeScript の版と Rust の版の
 * あいだは GitHub で比べられない（リポジトリが 2 つ）ので、新しい方のリリース。
 */
fun releaseChangesUrl(program: String, from: String, to: String): String {
    fun repository(v: String) = if (isRust(v)) rustRepository(program) else "4rtofl/Gasho.Legacy"
    fun tag(v: String) = "$program-v$v"
    if (isRust(from) != isRust(to)) {
        val newer = if (compareVersions(from, to) > 0) from else to
        return "https://github.com/${repository(newer)}/releases/tag/${tag(newer)}"
    }
    return "https://github.com/${repository(to)}/compare/${tag(from)}...${tag(to)}"
}

/** gasho-daemon の 2 つの版のあいだの変更（GitHub）。 */
fun changesUrl(from: String, to: String): String = releaseChangesUrl("daemon", from, to)

/** 更新が触れる、working server で待っているもの: 送るのを待っている入力と、権限の確認。 */
data class PendingWork(val inputs: Int, val requests: Int)

fun pendingWork(m: MachineInfo): PendingWork {
    var inputs = 0
    var requests = 0
    for (s in m.sessions) {
        inputs += s.pendingInputs ?: 0
        // セッションの画面から読んだ質問（`question:…`）は、動かし直したあとも読み直す。Claude Code のフックで
        // 待たせている権限の確認は、そうならない。
        requests += s.permissionRequests.orEmpty().count { !it.id.startsWith("question:") }
    }
    return PendingWork(inputs, requests)
}

/** 「すべて更新」が、1 台の working server の更新を待ってから次へ進むまでの時間。 */
val UPDATE_ALL_WAIT = 10.minutes

/** 「すべて更新」が次へ進む前に待つ、1 台の working server の更新の今（[updateOutcome]）。 */
enum class UpdateOutcome {
    /** まだ終わっていない。 */
    Running,

    /** 新しい版を動かしている（確かめている途中か、そのあと）。 */
    Done,

    /** 何も変えずに失敗した（行に理由を出す）。 */
    Failed,

    /** working server の登録が無くなった。 */
    Gone,
}

/**
 * 「すべて更新」が始めた working server の更新の今。[failedBefore] は、始める前に行が出していた失敗の時刻。[seen] は、更新の
 * 進み具合を一度でも見たか（`daemon.update` の答えは、working server の様子が始めたと言うより前に来ることがある）。
 */
fun updateOutcome(m: MachineInfo?, version: String, failedBefore: Long?, seen: Boolean): UpdateOutcome {
    if (m == null) return UpdateOutcome.Gone
    val u = m.update
    if (!m.connected) return UpdateOutcome.Running
    val failed = u?.failed
    if (failed != null && failed.version == version && failed.at != failedBefore) return UpdateOutcome.Failed
    val progress = u?.progress
    if (progress != null && progress.step != DaemonUpdateStep.Trial) return UpdateOutcome.Running
    return if (seen || m.daemonVersion == version) UpdateOutcome.Done else UpdateOutcome.Running
}
