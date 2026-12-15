// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

// Beta 機能（4rtofl/Gasho.Epic#262）を、Gasho サーバーが画面に知らせる形（`BetaInfo`）。アプリは、知っている Beta 機能の
// id を `features` の `beta` で申告すると、`beta` で知らされる。On・Off を決めるのは Gasho サーバー。

/** Beta 機能が要る Gasho の部分（`BetaPart`）。 */
@Serializable
@JvmInline
value class BetaPart(val value: String) {
    override fun toString(): String = value

    companion object {
        val Web = BetaPart("web")
        val Daemon = BetaPart("daemon")

        val known: List<BetaPart> = listOf(Web, Daemon)
    }
}

/** リリースのチャネル（`ReleaseChannel`、4rtofl/Gasho.Epic#261）。stable では、どの Beta 機能も有効にならない。 */
@Serializable
@JvmInline
value class ReleaseChannel(val value: String) {
    override fun toString(): String = value

    companion object {
        val Beta = ReleaseChannel("beta")
        val Stable = ReleaseChannel("stable")

        val known: List<ReleaseChannel> = listOf(Beta, Stable)
    }
}

/** Beta 機能の段階（`BetaFeature.status`）。trial は試用中、iterate は改善中。 */
@Serializable
@JvmInline
value class BetaStatus(val value: String) {
    override fun toString(): String = value

    companion object {
        val Trial = BetaStatus("trial")
        val Iterate = BetaStatus("iterate")

        val known: List<BetaStatus> = listOf(Trial, Iterate)
    }
}

/** 部分が足りない理由（`BetaMissing.reason`）。 */
@Serializable
@JvmInline
value class BetaMissingReason(val value: String) {
    override fun toString(): String = value

    companion object {
        /** 部分が古い（か、版を言わない）。 */
        val Version = BetaMissingReason("version")

        /** 版は足りるが、その機能を知っていると言わない。 */
        val Undeclared = BetaMissingReason("undeclared")

        /** gasho-daemon がつながっていない。 */
        val Offline = BetaMissingReason("offline")

        val known: List<BetaMissingReason> = listOf(Version, Undeclared, Offline)
    }
}

/** 試用を終えた Beta 機能の行き先（`BetaConcluded.result`）。ga は正規版、plugin はプラグイン、drop は廃止。 */
@Serializable
@JvmInline
value class BetaResult(val value: String) {
    override fun toString(): String = value

    companion object {
        val Ga = BetaResult("ga")
        val Plugin = BetaResult("plugin")
        val Drop = BetaResult("drop")

        val known: List<BetaResult> = listOf(Ga, Plugin, Drop)
    }
}

/** 試用中の Beta 機能（`BetaFeature`）。 */
@Serializable
data class BetaFeature(
    val id: String,
    val name: String,
    val description: String,
    val epic: String,
    val judge: String? = null,
    val status: BetaStatus,
    val default: Boolean,
    /** 部分ごとの、要る最も古い版。 */
    val requires: Map<String, String>,
    /** 選んだもの。選んでいなければ [default]。 */
    val on: Boolean,
    val chosen: Boolean,
    /** Beta のチャネルで、[on] で、[missing] が無い（gasho-web が配った画面にとって）。 */
    val enabled: Boolean,
    val missing: List<BetaMissing>,
)

/** Beta 機能が要るのに無い部分（`BetaMissing`）。 */
@Serializable
data class BetaMissing(
    val part: BetaPart,
    val need: String,
    val reason: BetaMissingReason,
    val have: String? = null,
    val machine: String? = null,
    val name: String? = null,
)

/** 試用を終えた Beta 機能（`BetaConcluded`）。 */
@Serializable
data class BetaConcluded(
    val id: String,
    val name: String,
    val description: String,
    val epic: String,
    val judge: String? = null,
    val result: BetaResult,
    val reason: String,
    val plugin: String? = null,
)

/** Gasho サーバーが知らせる Beta 機能（`BetaInfo`）。 */
@Serializable
data class BetaInfo(
    val channel: ReleaseChannel,
    val features: List<BetaFeature>,
    val concluded: List<BetaConcluded>,
)

/** 画面が `features` で言う、どの画面もが受けるもののほかに受けるもの。`machine.sessions` は、変わったセッションだけを受けること。 */
@Serializable
@JvmInline
value class ClientFeature(val value: String) {
    override fun toString(): String = value

    companion object {
        val MachineSessions = ClientFeature("machine.sessions")
    }
}
