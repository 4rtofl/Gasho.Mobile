// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.worktree

import gasho.core.protocol.HubUpdateStep
import gasho.core.protocol.LatestVersions
import gasho.core.protocol.ServerInfo

// Web の `apps/web/src/lib/server-update.ts` の、Gasho サーバーを Gasho から更新する（`hub.update`）ところの写し（Gasho.Web de26cba）。
// ドロワーの「端末」の「更新」の札と、端末の画面の更新の欄に使う。画面を新しい版に読み直す `outOfDate`・`onOutOfDate` は、
// 画面を Gasho サーバーから読まないアプリには無い。

/** ほかの形で起動した Gasho サーバーを、Gasho から更新できるようにするコマンド。 */
const val HUB_INSTALL_COMMAND: String = "npx @4rtofl/gasho-hub@latest service install"

/** Gasho サーバーの更新の段の言葉（Web の `HUB_STEP_LABEL`）。知らない段は、Web と同じく何も出さない。 */
fun hubStepLabel(step: HubUpdateStep): String = when (step) {
    HubUpdateStep.Install -> "新しいバージョンを取り込んでいます"
    HubUpdateStep.Check -> "起動できるか、データベースを開けるかを確かめています"
    HubUpdateStep.Drain -> "処理中の命令が終わるのを待っています"
    HubUpdateStep.Restart -> "切り替えて、起動し直しています"
    HubUpdateStep.Trial -> "新しいバージョンを確かめています（1分ほど。起動できなければ、自動で前のバージョンに戻ります）"
    else -> ""
}

/** Gasho サーバーを、今、更新できる版。無ければ null。 */
fun hubUpdateTo(server: ServerInfo?, latest: LatestVersions?): String? {
    val to = latest?.hub.truthy() ?: return null
    if (server == null || !server.update.canUpdate) return null
    val progress = server.update.progress
    if (progress != null && progress.step != HubUpdateStep.Trial) return null
    return if (compareVersions(to, server.version) > 0) to else null
}

/**
 * ドロワー（「端末」の札）が知らせる版: 更新できる版。ただし、Gasho サーバーがその版からひとりでに戻ったとき（起動できなかった。
 * 行に理由を出し、更新はまだ選べる）は知らせない。
 */
fun hubUpdateToTell(server: ServerInfo?, latest: LatestVersions?): String? {
    val to = hubUpdateTo(server, latest) ?: return null
    return if (server?.update?.rolledBack?.from != to) to else null
}

/** 動かしている版より新しい Gasho サーバーが公開されているか（Gasho から更新できてもできなくても）。 */
fun hubNewerPublished(server: ServerInfo?, latest: LatestVersions?): Boolean {
    val to = latest?.hub.truthy() ?: return false
    return server != null && compareVersions(to, server.version) > 0
}

/** Gasho サーバーの 2 つの版のあいだの変更（GitHub、[releaseChangesUrl]）。 */
fun hubChangesUrl(from: String, to: String): String = releaseChangesUrl("hub", from, to)
