// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state

import gasho.core.protocol.MachineInfo
import gasho.core.protocol.ScreenGrant
import gasho.core.protocol.ScreenLevel
import gasho.core.protocol.ScreenSession
import gasho.core.protocol.SenjuInfo
import gasho.core.protocol.SenjuPlatform
import gasho.core.protocol.SenjuPolicy
import gasho.core.state.worktree.sessionLabel

// Senju（gasho-senju、Beta 機能 senju、4rtofl/Gasho.Epic#782）を言う言葉（Web の `lib/senju.ts`）。画面の道具の段、端末の設定、
// 動くデスクトップ、今の様子。Gasho.Web・Gasho.GPUI と同じ言葉にする。

/** 段の言葉（問い・セッションのカード・「画面を許す」で使う）。知らない段は、そのまま出す。 */
fun levelText(level: ScreenLevel): String = when (level) {
    ScreenLevel.View -> "見る"
    ScreenLevel.Operate -> "操作する"
    else -> level.value
}

/** 段で何ができるか（「画面を許す」のダイアログ）。 */
fun levelNote(level: ScreenLevel): String = when (level) {
    ScreenLevel.View -> "画面を撮り、拡大して見ます"
    ScreenLevel.Operate -> "押す・打つ・スクロールなど、画面を操作します（見るのも含む）"
    else -> ""
}

/** 端末の設定の 1 つ（端末の画面に並べる順と、その意味）。 */
data class SenjuPolicyOption(val policy: SenjuPolicy, val label: String, val note: String)

/** 端末の設定。端末の画面に、この順で並べる。 */
val SENJU_POLICIES: List<SenjuPolicyOption> = listOf(
    SenjuPolicyOption(SenjuPolicy.Off, "使わせない", "どのセッションにも使わせません。聞きもしません"),
    SenjuPolicyOption(SenjuPolicy.Ask, "毎回聞く", "見るのも操作するのも、セッションごとに聞きます"),
    SenjuPolicyOption(SenjuPolicy.View, "見るのは聞かない", "見るのは聞かずに許し、操作するときは聞きます"),
    SenjuPolicyOption(SenjuPolicy.Operate, "聞かずに操作させる", "見るのも操作するのも、聞かずに許します"),
)

/** 端末の設定。Gasho サーバーが、アプリのまだ知らない設定を言ったときは、既定の「毎回聞く」として出す。 */
fun SenjuInfo.shownPolicy(): SenjuPolicy = policy.takeIf { p -> SENJU_POLICIES.any { it.policy == p } } ?: SenjuPolicy.Ask

/** 動くデスクトップの言葉。知らないものは null（出さない）。 */
fun platformText(platform: SenjuPlatform?): String? = when (platform) {
    SenjuPlatform.Windows -> "Windows"
    SenjuPlatform.Macos -> "macOS"
    SenjuPlatform.X11 -> "Linux（X11）"
    SenjuPlatform.Wayland -> "Linux（Wayland）"
    else -> null
}

/** Senju の今の様子。使えない理由のうち、先に来るもの。 */
enum class SenjuState(val text: String) {
    Offline("オフライン"),
    Stopped("止まっています"),
    NeedsHuman("人の操作が要ります"),
    Ready("接続中"),
}

fun SenjuInfo.state(): SenjuState = when {
    !connected -> SenjuState.Offline
    stopped == true -> SenjuState.Stopped
    needsHuman != null -> SenjuState.NeedsHuman
    else -> SenjuState.Ready
}

/**
 * Senju を使うセッションの名前（Web の `screenSessionName`）。[ScreenSession.name]、無ければ Gasho が知るそのセッションの名前、
 * それも無ければ id の頭 8 文字。working server が分かれば、その名前を「（）」で添える。
 */
fun screenSessionName(s: ScreenSession, machines: List<MachineInfo>): String {
    val m = machines.firstOrNull { it.id == s.machine }
    val known = m?.sessions?.firstOrNull { it.sessionId == s.sessionId }
    val name = s.name?.takeIf { it.isNotEmpty() } ?: known?.let(::sessionLabel) ?: s.sessionId.take(8)
    return if (m != null) "$name（${m.name}）" else name
}

/** [s] が、[machine] の [sessionId] のセッションか。 */
fun ScreenSession?.isSession(machine: String, sessionId: String): Boolean = this != null && this.machine == machine && this.sessionId == sessionId

/** セッションのカードの許可の言葉（「DELL-PC・操作する」）。 */
fun grantText(g: ScreenGrant): String = "${g.deviceName}・${levelText(g.level)}"
