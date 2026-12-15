// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

// Senju（gasho-senju）：デスクトップのある機械の画面を、セッションの画面の道具に使わせるもの（Beta 機能 senju）。
// 元は index.ts の「Senju」の節。gasho-daemon と gasho-senju の間を流れる命令と答え（ScreenCommand・ScreenResult）は、
// /ws/client を流れないので写さない。
//
// Gasho サーバーは、daemon の言う許可（SessionInfo.screenGrants）を、命令を通す根拠にしない。人が答えた問いと、
// screen.grant・screen.revoke を自分で記録して確かめる。アプリは、screenGrants をセッションのカードに出すだけに使う。

/** 画面の道具の呼び出しが要る段（`ScreenLevel`）。見る（screenshot・zoom）か、操作する（入力も。見るを含む）。 */
@Serializable
@JvmInline
value class ScreenLevel(val value: String) {
    override fun toString(): String = value

    companion object {
        val View = ScreenLevel("view")
        val Operate = ScreenLevel("operate")

        val known: List<ScreenLevel> = listOf(View, Operate)
    }
}

/**
 * Senju の端末の設定（`SenjuPolicy`）：聞かずに何をさせるか。Gasho サーバーが端末の記録に持つ。
 * off：使わせない（聞きもしない）。ask：毎回聞く（既定）。view：見るのは聞かない。operate：聞かずに操作させる。
 */
@Serializable
@JvmInline
value class SenjuPolicy(val value: String) {
    override fun toString(): String = value

    companion object {
        val Off = SenjuPolicy("off")
        val Ask = SenjuPolicy("ask")
        val View = SenjuPolicy("view")
        val Operate = SenjuPolicy("operate")

        val known: List<SenjuPolicy> = listOf(Off, Ask, View, Operate)
    }
}

/** Senju が動くデスクトップ（`SenjuPlatform`）。 */
@Serializable
@JvmInline
value class SenjuPlatform(val value: String) {
    override fun toString(): String = value

    companion object {
        val Windows = SenjuPlatform("windows")
        val Macos = SenjuPlatform("macos")
        val X11 = SenjuPlatform("x11")
        val Wayland = SenjuPlatform("wayland")

        val known: List<SenjuPlatform> = listOf(Windows, Macos, X11, Wayland)
    }
}

/** 画面の道具の命令（`ScreenAction`）。 */
@Serializable
@JvmInline
value class ScreenAction(val value: String) {
    override fun toString(): String = value

    companion object {
        val Screenshot = ScreenAction("screenshot")
        val Zoom = ScreenAction("zoom")
        val Click = ScreenAction("click")
        val TypeText = ScreenAction("type_text")
        val Key = ScreenAction("key")
        val Scroll = ScreenAction("scroll")
        val Move = ScreenAction("move")
        val Drag = ScreenAction("drag")

        val known: List<ScreenAction> = listOf(Screenshot, Zoom, Click, TypeText, Key, Scroll, Move, Drag)
    }
}

/** Senju の機械の画面（ディスプレイ）の 1 つ（`SenjuScreen`）。`width`・`height` は撮った画像の画素。 */
@Serializable
data class SenjuScreen(
    val id: String,
    val name: String? = null,
    val primary: Boolean? = null,
    val width: RoundedInt,
    val height: RoundedInt,
    val scale: Double? = null,
)

/** Senju を使うセッション（`ScreenSession`）。`machine` は working server の id。 */
@Serializable
data class ScreenSession(
    val machine: String,
    val sessionId: String,
    val name: String? = null,
)

/** Senju（`SenjuInfo`）。`snapshot` の `senju` と、`senju` で届く。 */
@Serializable
data class SenjuInfo(
    /** 登録した端末の id。 */
    val id: String,
    val name: String,
    val connected: Boolean,
    val lastSeen: RoundedLong? = null,
    val version: String? = null,
    val platform: SenjuPlatform? = null,
    /** 止めるスイッチが入っている：呼び出しはすべて断られ、その端末の許可はすべて消える。 */
    val stopped: Boolean? = null,
    /** 人の操作を待っている（UAC、ロック画面、OS の許可など）。人に向けた、何をすればよいかの文。 */
    val needsHuman: String? = null,
    /** 画面。つながっていないあいだは空。 */
    val screens: List<SenjuScreen>,
    /** できる命令。無いときは、すべてできる。 */
    val commands: List<ScreenAction>? = null,
    val policy: SenjuPolicy,
    /** 今この端末を操作してよいセッション（1 つだけ）。 */
    val operator: ScreenSession? = null,
)

/** セッションが使ってよい Senju の画面の段（`ScreenGrant`。`SessionInfo.screenGrants`）。 */
@Serializable
data class ScreenGrant(
    val device: String,
    val deviceName: String,
    val level: ScreenLevel,
)

/**
 * `screen` のある問いが聞くこと（`ScreenAsk`。`PermissionRequestInfo.screen`）。
 * [holder] があるときは、ほかのセッションが今その端末を操作してよい：問いは「このセッションに移すか」になり、
 * allow は出さず、always が許可を移す。deny はそのままにする。
 */
@Serializable
data class ScreenAsk(
    val device: String,
    val deviceName: String,
    val level: ScreenLevel,
    val holder: ScreenSession? = null,
)
