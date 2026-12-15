// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable

// フックの出来事・通知・Web Push。

/**
 * working server の Claude Code のフックの出来事（`MachineHookEvent`、`HookEvent` に `machine` を足したもの）。
 * `event` が `Gasho:` で始まるものは、Gasho サーバーが頼まれてしたことの記録。
 */
@Serializable
data class MachineHookEvent(
    val sessionId: String,
    val event: String,
    val at: RoundedLong,
    val cwd: String? = null,
    val toolName: String? = null,
    val notificationType: String? = null,
    val summary: String? = null,
    val automatic: Boolean? = null,
    val notification: PluginStopNotification? = null,
    val machine: String,
)

/** セッションが止まったときにプラグインの daemon の部分が言うこと（`PluginStopNotification`）。 */
@Serializable
data class PluginStopNotification(
    val plugin: String,
    val title: String,
    val body: String? = null,
)

@Serializable
data class GashoNotification(
    val id: String,
    val machine: String,
    val sessionId: String,
    val at: RoundedLong,
    val kind: NotificationKind,
    val title: String,
    val body: String? = null,
    val read: Boolean,
    val plugin: String? = null,
)

/** ブラウザーの Web Push の購読（`PushSubscriptionInfo`）。 */
@Serializable
data class PushSubscriptionInfo(
    val endpoint: String,
    val keys: Keys,
) {
    @Serializable
    data class Keys(val p256dh: String, val auth: String)
}

/** Gasho サーバーの Web Push を、1 つのブラウザーから見たもの（`PushInfo`）。 */
@Serializable
data class PushInfo(
    val publicKey: String,
    val subscriptions: List<Subscription>,
) {
    @Serializable
    data class Subscription(val endpoint: String, val kinds: List<NotificationKind>)
}
