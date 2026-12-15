// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.protocol.BetaInfo
import gasho.core.protocol.BetaPart
import gasho.core.protocol.ReleaseChannel

/**
 * アプリが Beta 機能 [id]（`BETA_FEATURES` のどれか）を使うか（Gasho.GPUI の `beta_enabled`）。Beta のチャネルで、On で、
 * 要る部分が gasho-web のほかはそろっているとき。Gasho サーバーは画面を、それを配った gasho-web の版で判じるが、アプリは
 * gasho-web が配ったものではない。アプリには、何と言っても `web` が足りないと知らせるので、それは除いて見る。
 * 知らせが無いあいだ（古い Gasho サーバーも）は false。
 */
fun BetaInfo?.betaEnabled(id: String): Boolean {
    val beta = this?.takeIf { it.channel == ReleaseChannel.Beta } ?: return false
    val feature = beta.features.firstOrNull { it.id == id } ?: return false
    return feature.enabled || (feature.on && feature.missing.all { it.part == BetaPart.Web })
}

/** [betaEnabled] を、Gasho サーバーが知らせた今の Beta 機能で見る。 */
fun AppState.betaEnabled(id: String): Boolean = beta.betaEnabled(id)
