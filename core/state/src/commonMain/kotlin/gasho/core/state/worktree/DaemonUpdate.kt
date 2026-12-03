package gasho.core.state.worktree

import gasho.core.protocol.DaemonUpdateStep
import gasho.core.protocol.LatestVersions
import gasho.core.protocol.MachineInfo
import kotlin.math.sign

// Web の `apps/web/src/lib/daemon-update.ts` の `compareVersions`・`updateTo`・`updateToTell` の写し（Gasho.Web 26464e6）。
// ドロワーの「端末」の「更新」の札に使う。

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
