// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.protocol.HubToClient
import gasho.core.protocol.ScreenGrant
import gasho.core.protocol.ScreenLevel
import gasho.core.protocol.ScreenSession
import gasho.core.protocol.SenjuInfo
import gasho.core.protocol.SenjuPlatform
import gasho.core.protocol.SenjuPolicy
import gasho.core.testing.FakeHub.Companion.machine
import gasho.core.testing.FakeHub.Companion.session
import gasho.core.testing.FakeHub.Companion.snapshot
import kotlin.test.Test
import kotlin.test.assertEquals

/** Hub から届いた Senju を状態に持つことと、Senju を言う言葉（Web の `lib/senju.ts`）。 */
class SenjuStateTest {
    private val now = 1_765_000_000_000

    private fun senju(id: String, connected: Boolean = true, policy: SenjuPolicy = SenjuPolicy.Ask) =
        SenjuInfo(id = id, name = id, connected = connected, screens = emptyList(), policy = policy)

    @Test
    fun snapshot_の_senju_と_senju_の知らせで一覧を入れ替える() {
        var s = reduce(AppState(), snapshot(machine("mac")).copy(senju = listOf(senju("d1"), senju("d2"))), now)
        assertEquals(listOf("d1", "d2"), s.senju.map { it.id })

        s = reduce(s, HubToClient.Senju(listOf(senju("d2", policy = SenjuPolicy.Off))), now)
        assertEquals(listOf(senju("d2", policy = SenjuPolicy.Off)), s.senju)

        // senju の無い snapshot（Off のあいだ、古い Gasho サーバー）は、空にする。
        s = reduce(s, snapshot(machine("mac")), now)
        assertEquals(emptyList(), s.senju)
    }

    @Test
    fun 様子は_オフライン_止まっている_人の操作が要る_接続中の順に見る() {
        assertEquals(SenjuState.Offline, senju("d", connected = false).copy(stopped = true).state())
        assertEquals(SenjuState.Stopped, senju("d").copy(stopped = true, needsHuman = "UAC").state())
        assertEquals(SenjuState.NeedsHuman, senju("d").copy(needsHuman = "UAC").state())
        assertEquals(SenjuState.Ready, senju("d").state())
        assertEquals("人の操作が要ります", SenjuState.NeedsHuman.text)
    }

    @Test
    fun 知らない設定は既定の毎回聞くとして出す() {
        assertEquals(SenjuPolicy.Ask, senju("d", policy = SenjuPolicy("later")).shownPolicy())
        assertEquals(SenjuPolicy.View, senju("d", policy = SenjuPolicy.View).shownPolicy())
        assertEquals(listOf("使わせない", "毎回聞く", "見るのは聞かない", "聞かずに操作させる"), SENJU_POLICIES.map { it.label })
    }

    @Test
    fun 言葉は_Web_とそろえる() {
        assertEquals("DELL-PC・操作する", grantText(ScreenGrant("d1", "DELL-PC", ScreenLevel.Operate)))
        assertEquals("Mac mini・見る", grantText(ScreenGrant("d2", "Mac mini", ScreenLevel.View)))
        assertEquals("Linux（Wayland）", platformText(SenjuPlatform.Wayland))
        assertEquals(null, platformText(SenjuPlatform("haiku")))
    }

    @Test
    fun 操作しているセッションの名前は_名前_知るセッションの名前_id_の頭の順で引く() {
        val machines = listOf(machine("mac", name = "mac-studio", sessions = listOf(session("s1").copy(name = "画面の確かめ"))))

        assertEquals("直し（mac-studio）", screenSessionName(ScreenSession("mac", "s1", "直し"), machines))
        assertEquals("画面の確かめ（mac-studio）", screenSessionName(ScreenSession("mac", "s1"), machines))
        assertEquals("abcdefgh", screenSessionName(ScreenSession("gone", "abcdefgh-1234"), machines))
        assertEquals(true, ScreenSession("mac", "s1").isSession("mac", "s1"))
        assertEquals(false, (null as ScreenSession?).isSession("mac", "s1"))
    }
}
