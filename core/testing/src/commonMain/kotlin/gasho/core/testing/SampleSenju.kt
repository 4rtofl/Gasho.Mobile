// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.testing

import gasho.core.client.SENJU
import gasho.core.protocol.BetaFeature
import gasho.core.protocol.BetaInfo
import gasho.core.protocol.BetaStatus
import gasho.core.protocol.PermissionRequestInfo
import gasho.core.protocol.ReleaseChannel
import gasho.core.protocol.ScreenAsk
import gasho.core.protocol.ScreenGrant
import gasho.core.protocol.ScreenLevel
import gasho.core.protocol.ScreenSession
import gasho.core.protocol.SenjuInfo
import gasho.core.protocol.SenjuPlatform
import gasho.core.protocol.SenjuPolicy
import gasho.core.protocol.SenjuScreen
import gasho.core.state.AppState
import gasho.core.testing.SampleWorld.Ids
import gasho.core.testing.SampleWorld.MAC_STUDIO

/**
 * Senju（Beta 機能 senju、4rtofl/Gasho.Epic#782）の見本。本物の Gasho サーバーは、まだ Senju のメッセージを送らないので、画面の
 * 試験とスクリーンショットは、これを [SampleWorld] の状態に足して確かめる。Gasho.Web#271 のスクリーンショットと同じ端末をそろえる。
 */
object SampleSenju {
    const val DELL: String = "e0000000-0000-4000-8000-000000000001"
    const val MAC_MINI: String = "e0000000-0000-4000-8000-000000000002"
    const val UBUNTU: String = "e0000000-0000-4000-8000-000000000003"
    const val WIN_LAB: String = "e0000000-0000-4000-8000-000000000004"

    private const val MINUTE = 60_000L

    /** 接続中で #42 が操作している DELL-PC、人の操作が要る Mac mini、止まっている ubuntu-x11、使わせないオフラインの win-lab。 */
    fun devices(now: Long): List<SenjuInfo> = listOf(
        SenjuInfo(
            id = DELL,
            name = "DELL-PC",
            connected = true,
            lastSeen = now,
            version = "0.1.0",
            platform = SenjuPlatform.Windows,
            screens = listOf(SenjuScreen(id = "1", name = "DELL U2723QE", primary = true, width = 2560, height = 1440, scale = 1.5)),
            policy = SenjuPolicy.Ask,
            operator = ScreenSession(MAC_STUDIO, Ids.BUSY),
        ),
        SenjuInfo(
            id = MAC_MINI,
            name = "Mac mini",
            connected = true,
            lastSeen = now,
            version = "0.1.0",
            platform = SenjuPlatform.Macos,
            needsHuman = "画面収録の許可を求めています。Mac mini で「許可」を押してください。",
            screens = listOf(SenjuScreen(id = "1", primary = true, width = 1512, height = 982, scale = 2.0)),
            policy = SenjuPolicy.View,
        ),
        SenjuInfo(
            id = UBUNTU,
            name = "ubuntu-x11",
            connected = true,
            lastSeen = now,
            version = "0.1.0",
            platform = SenjuPlatform.X11,
            stopped = true,
            screens = listOf(SenjuScreen(id = "0", primary = true, width = 1440, height = 900)),
            policy = SenjuPolicy.Operate,
        ),
        SenjuInfo(
            id = WIN_LAB,
            name = "win-lab",
            connected = false,
            lastSeen = now - 3 * 60 * MINUTE,
            version = "0.1.0",
            platform = SenjuPlatform.Windows,
            screens = emptyList(),
            policy = SenjuPolicy.Off,
        ),
    )

    /** Beta 機能 senju。[on] なら有効。 */
    fun feature(on: Boolean = true): BetaFeature = BetaFeature(
        id = SENJU,
        name = "Senju で画面を操作する",
        description = "",
        epic = "4rtofl/Gasho.Epic#782",
        status = BetaStatus.Trial,
        default = false,
        requires = mapOf("web" to "1.95.0", "daemon" to "1.95.0"),
        on = on,
        chosen = true,
        enabled = on,
        missing = emptyList(),
    )

    /** 画面の道具の問い（`screen` のある問い）。[holder] があるときは、ほかのセッションが操作している。 */
    fun ask(now: Long, id: String = "perm-screen", level: ScreenLevel = ScreenLevel.View, holder: ScreenSession? = null): PermissionRequestInfo =
        PermissionRequestInfo(
            id = id,
            toolName = "mcp__gasho__screenshot",
            input = "{}",
            summary = "ubuntu-x11",
            at = now - MINUTE,
            always = "このセッションのあいだ、画面を${if (level == ScreenLevel.Operate) "操作する" else "見る"}",
            screen = ScreenAsk(device = UBUNTU, deviceName = "ubuntu-x11", level = level, holder = holder),
        )

    /**
     * [state] に Senju を足す。Beta 機能 senju を [on] にし（Off でも Senju と許可と問いは届いたものとして載せる）、#42 に DELL-PC の
     * 操作と Mac mini の見る許可を、確認待ちの「README を英語でも書く」の問いを [ask] の問いにする。
     */
    fun world(state: AppState, now: Long, on: Boolean = true, ask: PermissionRequestInfo? = ask(now)): AppState = state.copy(
        beta = BetaInfo(ReleaseChannel.Beta, listOf(feature(on)) + state.beta?.features.orEmpty(), emptyList()),
        senju = devices(now),
        machines = state.machines.map { m ->
            if (m.id != MAC_STUDIO) {
                m
            } else {
                m.copy(
                    sessions = m.sessions.map { s ->
                        when (s.sessionId) {
                            Ids.BUSY -> s.copy(
                                screenGrants = listOf(
                                    ScreenGrant(DELL, "DELL-PC", ScreenLevel.Operate),
                                    ScreenGrant(MAC_MINI, "Mac mini", ScreenLevel.View),
                                ),
                            )
                            Ids.WAITING -> if (ask == null) s else s.copy(permissionRequests = listOf(ask))
                            else -> s
                        }
                    },
                )
            }
        },
    )
}
