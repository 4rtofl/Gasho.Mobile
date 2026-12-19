// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

// 文字列の値の型。知らない値も、そのまま持って落とさない（4rtofl/Gasho.Mobile#2 の受ける側の決まり 1）。
// 知っている値は定数で持ち、`known` に並べる（core/protocol の jvmTest が、元の index.ts の値と比べる）。

/** セッションの状態（`SessionStatus`）。 */
@Serializable
@JvmInline
value class SessionStatus(val value: String) {
    override fun toString(): String = value

    companion object {
        val Busy = SessionStatus("busy")
        val Waiting = SessionStatus("waiting")
        val Idle = SessionStatus("idle")
        val Unknown = SessionStatus("unknown")

        val known: List<SessionStatus> = listOf(Busy, Waiting, Idle, Unknown)
    }
}

/** 裏で動く作業の種類（`BackgroundTaskKind`）。 */
@Serializable
@JvmInline
value class BackgroundTaskKind(val value: String) {
    override fun toString(): String = value

    companion object {
        val Shell = BackgroundTaskKind("shell")
        val Monitor = BackgroundTaskKind("monitor")
        val Agent = BackgroundTaskKind("agent")
        val Workflow = BackgroundTaskKind("workflow")

        val known: List<BackgroundTaskKind> = listOf(Shell, Monitor, Agent, Workflow)
    }
}

/** 公式のアプリからつなげるか（`RcMode`）。 */
@Serializable
@JvmInline
value class RcMode(val value: String) {
    override fun toString(): String = value

    companion object {
        val Server = RcMode("server")
        val Interactive = RcMode("interactive")
        val None = RcMode("none")

        val known: List<RcMode> = listOf(Server, Interactive, None)
    }
}

/** 休止の状態（`SessionInfo.hibernation`）。 */
@Serializable
@JvmInline
value class Hibernation(val value: String) {
    override fun toString(): String = value

    companion object {
        val Hibernated = Hibernation("hibernated")
        val Resuming = Hibernation("resuming")

        val known: List<Hibernation> = listOf(Hibernated, Resuming)
    }
}

/** 計画を承認したあとの権限のモード（`PlanMode`）。 */
@Serializable
@JvmInline
value class PlanMode(val value: String) {
    override fun toString(): String = value

    companion object {
        val Auto = PlanMode("auto")
        val Default = PlanMode("default")

        val known: List<PlanMode> = listOf(Auto, Default)
    }
}

/** 権限の確認への答え（`PermissionDecision`）。 */
@Serializable
@JvmInline
value class PermissionDecision(val value: String) {
    override fun toString(): String = value

    companion object {
        val Allow = PermissionDecision("allow")
        val Always = PermissionDecision("always")
        val Deny = PermissionDecision("deny")

        val known: List<PermissionDecision> = listOf(Allow, Always, Deny)
    }
}

/** Claude が送ったファイルの見せ方（`SentFileKind`）。 */
@Serializable
@JvmInline
value class SentFileKind(val value: String) {
    override fun toString(): String = value

    companion object {
        val Image = SentFileKind("image")
        val Video = SentFileKind("video")
        val File = SentFileKind("file")

        val known: List<SentFileKind> = listOf(Image, Video, File)
    }
}

/** 会話の発言の主（`TranscriptEntry.role`）。 */
@Serializable
@JvmInline
value class TranscriptRole(val value: String) {
    override fun toString(): String = value

    companion object {
        val User = TranscriptRole("user")
        val Assistant = TranscriptRole("assistant")
        val System = TranscriptRole("system")

        val known: List<TranscriptRole> = listOf(User, Assistant, System)
    }
}

/** 会話を要約した所の印（`TranscriptEntry.compaction`）。 */
@Serializable
@JvmInline
value class Compaction(val value: String) {
    override fun toString(): String = value

    companion object {
        val Mark = Compaction("mark")
        val Summary = Compaction("summary")

        val known: List<Compaction> = listOf(Mark, Summary)
    }
}

/** 通知の種類（`NotificationKind`）。 */
@Serializable
@JvmInline
value class NotificationKind(val value: String) {
    override fun toString(): String = value

    companion object {
        val Done = NotificationKind("done")
        val Permission = NotificationKind("permission")
        val Idle = NotificationKind("idle")
        val Error = NotificationKind("error")

        val known: List<NotificationKind> = listOf(Done, Permission, Idle, Error)
    }
}

/** コーディングのエージェント（`AgentKind`）。antigravity は Antigravity CLI（`agy acp`）。 */
@Serializable
@JvmInline
value class AgentKind(val value: String) {
    override fun toString(): String = value

    companion object {
        val Claude = AgentKind("claude")
        val Codex = AgentKind("codex")
        val Antigravity = AgentKind("antigravity")

        val known: List<AgentKind> = listOf(Claude, Codex, Antigravity)
    }
}

/** 使用量を読むエージェント（`usage.get`・`machine.usage` の `agent`）。 */
@Serializable
@JvmInline
value class UsageAgent(val value: String) {
    override fun toString(): String = value

    companion object {
        val Claude = UsageAgent("claude")
        val Codex = UsageAgent("codex")
        val Antigravity = UsageAgent("antigravity")

        val known: List<UsageAgent> = listOf(Claude, Codex, Antigravity)
    }
}

/** エージェントを使えるか（`AgentStatus`）。 */
@Serializable
@JvmInline
value class AgentStatus(val value: String) {
    override fun toString(): String = value

    companion object {
        val Available = AgentStatus("available")
        val LoginRequired = AgentStatus("loginRequired")
        val Unknown = AgentStatus("unknown")

        val known: List<AgentStatus> = listOf(Available, LoginRequired, Unknown)
    }
}

/** エージェントのセッションでできること（`AgentOperation`）。 */
@Serializable
@JvmInline
value class AgentOperation(val value: String) {
    override fun toString(): String = value

    companion object {
        val Model = AgentOperation("model")
        val Effort = AgentOperation("effort")
        val Ultracode = AgentOperation("ultracode")
        val Fast = AgentOperation("fast")
        val Files = AgentOperation("files")
        val Fork = AgentOperation("fork")
        val Background = AgentOperation("background")
        val Skills = AgentOperation("skills")
        val Shell = AgentOperation("shell")

        val known: List<AgentOperation> = listOf(Model, Effort, Ultracode, Fast, Files, Fork, Background, Skills, Shell)
    }
}

/** gasho-daemon の更新の段（`DaemonUpdateStep`）。 */
@Serializable
@JvmInline
value class DaemonUpdateStep(val value: String) {
    override fun toString(): String = value

    companion object {
        val Install = DaemonUpdateStep("install")
        val Check = DaemonUpdateStep("check")
        val Wait = DaemonUpdateStep("wait")
        val Restart = DaemonUpdateStep("restart")
        val Trial = DaemonUpdateStep("trial")

        val known: List<DaemonUpdateStep> = listOf(Install, Check, Wait, Restart, Trial)
    }
}

/** Gasho サーバーの更新の段（`HubUpdateStep`）。 */
@Serializable
@JvmInline
value class HubUpdateStep(val value: String) {
    override fun toString(): String = value

    companion object {
        val Install = HubUpdateStep("install")
        val Check = HubUpdateStep("check")
        val Drain = HubUpdateStep("drain")
        val Restart = HubUpdateStep("restart")
        val Trial = HubUpdateStep("trial")

        val known: List<HubUpdateStep> = listOf(Install, Check, Drain, Restart, Trial)
    }
}

/** 登録したものの種類（`DeviceKind`）。ブラウザー、working server、Senju（Beta 機能 senju）。 */
@Serializable
@JvmInline
value class DeviceKind(val value: String) {
    override fun toString(): String = value

    companion object {
        val Browser = DeviceKind("browser")
        val Machine = DeviceKind("machine")
        val Senju = DeviceKind("senju")

        val known: List<DeviceKind> = listOf(Browser, Machine, Senju)
    }
}

/** commit を指すブランチやタグの種類（`GitRef.kind`）。 */
@Serializable
@JvmInline
value class GitRefKind(val value: String) {
    override fun toString(): String = value

    companion object {
        val Local = GitRefKind("local")
        val Remote = GitRefKind("remote")
        val Tag = GitRefKind("tag")

        val known: List<GitRefKind> = listOf(Local, Remote, Tag)
    }
}

/** フォルダーの中のものの種類（`DirEntry.kind`）。 */
@Serializable
@JvmInline
value class DirEntryKind(val value: String) {
    override fun toString(): String = value

    companion object {
        val Dir = DirEntryKind("dir")
        val File = DirEntryKind("file")
        val Other = DirEntryKind("other")

        val known: List<DirEntryKind> = listOf(Dir, File, Other)
    }
}

/** プラグインの Web の部品に許すこと（`PluginPermission`）。 */
@Serializable
@JvmInline
value class PluginPermission(val value: String) {
    override fun toString(): String = value

    companion object {
        val SessionInput = PluginPermission("session.input")
        val SessionLaunch = PluginPermission("session.launch")
        val SessionRemove = PluginPermission("session.remove")
        val WorktreeRemove = PluginPermission("worktree.remove")
        val SessionNotification = PluginPermission("session.notification")

        val known: List<PluginPermission> = listOf(SessionInput, SessionLaunch, SessionRemove, WorktreeRemove, SessionNotification)
    }
}

/** プラグインの daemon の部品の関数が読むだけか（`PluginMethodSpec.kind`）。 */
@Serializable
@JvmInline
value class PluginMethodKind(val value: String) {
    override fun toString(): String = value

    companion object {
        val Read = PluginMethodKind("read")
        val Write = PluginMethodKind("write")

        val known: List<PluginMethodKind> = listOf(Read, Write)
    }
}

/** プラグインの設定を置く所（`PluginSettingSpec.scope`）。 */
@Serializable
@JvmInline
value class PluginSettingScope(val value: String) {
    override fun toString(): String = value

    companion object {
        val Browser = PluginSettingScope("browser")
        val Server = PluginSettingScope("server")

        val known: List<PluginSettingScope> = listOf(Browser, Server)
    }
}

/** プラグインの daemon の部品の状態（`PluginDaemonState`）。 */
@Serializable
@JvmInline
value class PluginDaemonState(val value: String) {
    override fun toString(): String = value

    companion object {
        val Running = PluginDaemonState("running")
        val Stopped = PluginDaemonState("stopped")
        val Off = PluginDaemonState("off")
        val Old = PluginDaemonState("old")
        val Failed = PluginDaemonState("failed")
        val Offline = PluginDaemonState("offline")

        val known: List<PluginDaemonState> = listOf(Running, Stopped, Off, Old, Failed, Offline)
    }
}

/** セッションのモデル（`SessionModel`）。 */
@Serializable
@JvmInline
value class SessionModel(val value: String) {
    override fun toString(): String = value

    companion object {
        val Default = SessionModel("default")
        val Opus = SessionModel("opus")
        val Fable = SessionModel("fable")
        val Sonnet = SessionModel("sonnet")
        val Haiku = SessionModel("haiku")

        val known: List<SessionModel> = listOf(Default, Opus, Fable, Sonnet, Haiku)
    }
}

/** Claude Code の effort の段。低い順（`EffortLevel`）。 */
@Serializable
@JvmInline
value class EffortLevel(val value: String) {
    override fun toString(): String = value

    companion object {
        val Low = EffortLevel("low")
        val Medium = EffortLevel("medium")
        val High = EffortLevel("high")
        val Xhigh = EffortLevel("xhigh")
        val Max = EffortLevel("max")

        val known: List<EffortLevel> = listOf(Low, Medium, High, Xhigh, Max)
    }
}

/** 入力と一緒に切り替えられるもの（`SwitchField`）。 */
@Serializable
@JvmInline
value class SwitchField(val value: String) {
    override fun toString(): String = value

    companion object {
        val Model = SwitchField("model")
        val Effort = SwitchField("effort")
        val Ultracode = SwitchField("ultracode")
        val Fast = SwitchField("fast")

        val known: List<SwitchField> = listOf(Model, Effort, Ultracode, Fast)
    }
}

/** 入力と一緒にできること（`InputFeature`）。 */
@Serializable
@JvmInline
value class InputFeature(val value: String) {
    override fun toString(): String = value

    companion object {
        val Model = InputFeature("model")
        val Effort = InputFeature("effort")
        val Ultracode = InputFeature("ultracode")
        val Fast = InputFeature("fast")
        val Files = InputFeature("files")

        val known: List<InputFeature> = listOf(Model, Effort, Ultracode, Fast, Files)
    }
}

/** プラグインのテーマが変えられる値の名前（`PluginThemeName`）。`PluginManifest.theme` のキー。 */
@Serializable
@JvmInline
value class PluginThemeName(val value: String) {
    override fun toString(): String = value

    companion object {
        val known: List<PluginThemeName> = listOf(
            "background", "foreground", "card", "card-foreground", "popover", "popover-foreground", "surface", "surface-raised", "surface-hover", "primary", "primary-foreground", "secondary", "secondary-foreground", "muted", "muted-foreground", "accent", "accent-foreground", "destructive", "border", "border-hover", "input", "ring", "sidebar", "sidebar-foreground", "sidebar-primary", "sidebar-primary-foreground", "sidebar-accent", "sidebar-accent-foreground", "sidebar-border", "sidebar-ring", "chart-1", "chart-2", "chart-3", "chart-4", "chart-5", "neutral-50", "neutral-100", "neutral-200", "neutral-300", "neutral-400", "neutral-500", "neutral-600", "neutral-700", "neutral-800", "neutral-900", "neutral-950", "radius",
        ).map(::PluginThemeName)
    }
}
