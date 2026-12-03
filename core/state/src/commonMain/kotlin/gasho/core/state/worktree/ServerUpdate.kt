package gasho.core.state.worktree

import gasho.core.protocol.HubUpdateStep
import gasho.core.protocol.LatestVersions
import gasho.core.protocol.ServerInfo

// Web の `apps/web/src/lib/server-update.ts` の `hubUpdateTo`・`hubUpdateToTell` の写し（Gasho.Web 26464e6）。
// ドロワーの「端末」の「更新」の札に使う。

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
