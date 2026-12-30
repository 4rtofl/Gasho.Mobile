// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol.reference

import gasho.core.protocol.AccountLogin
import gasho.core.protocol.AgentAccount
import gasho.core.protocol.AgentAccounts
import gasho.core.protocol.AgentInfo
import gasho.core.protocol.MachineAccounts
import gasho.core.protocol.AskedOption
import gasho.core.protocol.AskedQuestion
import gasho.core.protocol.BackgroundTask
import gasho.core.protocol.AntigravityUsage
import gasho.core.protocol.AntigravityUsageGroup
import gasho.core.protocol.BetaConcluded
import gasho.core.protocol.BetaFeature
import gasho.core.protocol.BetaInfo
import gasho.core.protocol.BetaMissing
import gasho.core.protocol.CatalogPlugin
import gasho.core.protocol.CodexLimitWindow
import gasho.core.protocol.CodexLimits
import gasho.core.protocol.CommandResult
import gasho.core.protocol.ContextWindow
import gasho.core.protocol.DaemonUpdateInfo
import gasho.core.protocol.DirEntry
import gasho.core.protocol.DirListing
import gasho.core.protocol.FileContent
import gasho.core.protocol.FileStamp
import gasho.core.protocol.FolderRepo
import gasho.core.protocol.GashoNotification
import gasho.core.protocol.GitBranch
import gasho.core.protocol.GitCommit
import gasho.core.protocol.GitGraph
import gasho.core.protocol.GitHubRepo
import gasho.core.protocol.GitRef
import gasho.core.protocol.HubUpdateInfo
import gasho.core.protocol.InputFile
import gasho.core.protocol.LatestVersions
import gasho.core.protocol.MachineHookEvent
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.MachineMemory
import gasho.core.protocol.MachineUsage
import gasho.core.protocol.ModelOption
import gasho.core.protocol.PastConversation
import gasho.core.protocol.PermissionRequestInfo
import gasho.core.protocol.PlanLimits
import gasho.core.protocol.PlanUsage
import gasho.core.protocol.PlanUsageWindow
import gasho.core.protocol.PluginCatalog
import gasho.core.protocol.PluginDaemonInfo
import gasho.core.protocol.PluginEvent
import gasho.core.protocol.PluginGenre
import gasho.core.protocol.PluginInfo
import gasho.core.protocol.PluginManifest
import gasho.core.protocol.PluginMethodSpec
import gasho.core.protocol.PluginSettingSpec
import gasho.core.protocol.PluginStopNotification
import gasho.core.protocol.PluginWebFiles
import gasho.core.protocol.PrLink
import gasho.core.protocol.PushInfo
import gasho.core.protocol.PushSubscriptionInfo
import gasho.core.protocol.QuestionAnswer
import gasho.core.protocol.RegisteredRepo
import gasho.core.protocol.RepoWorktree
import gasho.core.protocol.ScreenAsk
import gasho.core.protocol.ScreenGrant
import gasho.core.protocol.ScreenSession
import gasho.core.protocol.SenjuInfo
import gasho.core.protocol.SenjuScreen
import gasho.core.protocol.ReplyCard
import gasho.core.protocol.SentFile
import gasho.core.protocol.SentFiles
import gasho.core.protocol.ServerInfo
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionParent
import gasho.core.protocol.SessionRepo
import gasho.core.protocol.SessionWorktree
import gasho.core.protocol.SkillInfo
import gasho.core.protocol.TokenUsage
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptPage
import gasho.core.protocol.UpdateFailure
import gasho.core.protocol.UpdateRollback
import gasho.core.protocol.UsageWindow
import gasho.core.protocol.WatchedSession
import gasho.core.protocol.WorktreeChanges
import kotlinx.serialization.descriptors.SerialDescriptor

/** index.ts の interface の名前（フィールドの中の object の型は `Owner.field`）と、写した Kotlin の型。 */
val KOTLIN_OBJECTS: Map<String, SerialDescriptor> = mapOf(
    "BackgroundTask" to BackgroundTask.serializer().descriptor,
    "BetaInfo" to BetaInfo.serializer().descriptor,
    "BetaFeature" to BetaFeature.serializer().descriptor,
    "BetaMissing" to BetaMissing.serializer().descriptor,
    "BetaConcluded" to BetaConcluded.serializer().descriptor,
    "GitHubRepo" to GitHubRepo.serializer().descriptor,
    "PrLink" to PrLink.serializer().descriptor,
    "SessionRepo" to SessionRepo.serializer().descriptor,
    "SessionWorktree" to SessionWorktree.serializer().descriptor,
    "RegisteredRepo" to RegisteredRepo.serializer().descriptor,
    "RepoWorktree" to RepoWorktree.serializer().descriptor,
    "FolderRepo" to FolderRepo.serializer().descriptor,
    "SessionInfo" to SessionInfo.serializer().descriptor,
    "SessionParent" to SessionParent.serializer().descriptor,
    "PermissionRequestInfo" to PermissionRequestInfo.serializer().descriptor,
    "AskedQuestion" to AskedQuestion.serializer().descriptor,
    "AskedOption" to AskedOption.serializer().descriptor,
    "QuestionAnswer" to QuestionAnswer.serializer().descriptor,
    "ContextWindow" to ContextWindow.serializer().descriptor,
    "UsageWindow" to UsageWindow.serializer().descriptor,
    "PlanLimits" to PlanLimits.serializer().descriptor,
    "PlanUsageWindow" to PlanUsageWindow.serializer().descriptor,
    "PlanUsage" to PlanUsage.serializer().descriptor,
    "PlanUsage.models" to PlanUsage.ModelUsageWindow.serializer().descriptor,
    "MachineUsage" to MachineUsage.serializer().descriptor,
    "CodexLimitWindow" to CodexLimitWindow.serializer().descriptor,
    "CodexLimits" to CodexLimits.serializer().descriptor,
    "AntigravityUsage" to AntigravityUsage.serializer().descriptor,
    "AntigravityUsageGroup" to AntigravityUsageGroup.serializer().descriptor,
    "TokenUsage" to TokenUsage.serializer().descriptor,
    "ReplyCard" to ReplyCard.serializer().descriptor,
    "SentFile" to SentFile.serializer().descriptor,
    "SentFiles" to SentFiles.serializer().descriptor,
    "TranscriptEntry" to TranscriptEntry.serializer().descriptor,
    "TranscriptPage" to TranscriptPage.serializer().descriptor,
    "MachineHookEvent" to MachineHookEvent.serializer().descriptor,
    "PluginStopNotification" to PluginStopNotification.serializer().descriptor,
    "GashoNotification" to GashoNotification.serializer().descriptor,
    "PushSubscriptionInfo" to PushSubscriptionInfo.serializer().descriptor,
    "PushSubscriptionInfo.keys" to PushSubscriptionInfo.Keys.serializer().descriptor,
    "PushInfo" to PushInfo.serializer().descriptor,
    "PushInfo.subscriptions" to PushInfo.Subscription.serializer().descriptor,
    "MachineMemory" to MachineMemory.serializer().descriptor,
    "AgentInfo" to AgentInfo.serializer().descriptor,
    "AgentAccount" to AgentAccount.serializer().descriptor,
    "AgentAccount.api" to AgentAccount.Api.serializer().descriptor,
    "AccountLogin" to AccountLogin.serializer().descriptor,
    "AgentAccounts" to AgentAccounts.serializer().descriptor,
    "MachineAccounts" to MachineAccounts.serializer().descriptor,
    "MachineInfo" to MachineInfo.serializer().descriptor,
    "DaemonUpdateInfo" to DaemonUpdateInfo.serializer().descriptor,
    "DaemonUpdateInfo.progress" to DaemonUpdateInfo.Progress.serializer().descriptor,
    "DaemonUpdateInfo.failed" to UpdateFailure.serializer().descriptor,
    "DaemonUpdateInfo.rolledBack" to UpdateRollback.serializer().descriptor,
    "HubUpdateInfo" to HubUpdateInfo.serializer().descriptor,
    "HubUpdateInfo.progress" to HubUpdateInfo.Progress.serializer().descriptor,
    "HubUpdateInfo.failed" to UpdateFailure.serializer().descriptor,
    "HubUpdateInfo.rolledBack" to UpdateRollback.serializer().descriptor,
    "ServerInfo" to ServerInfo.serializer().descriptor,
    "LatestVersions" to LatestVersions.serializer().descriptor,
    "GitRef" to GitRef.serializer().descriptor,
    "GitCommit" to GitCommit.serializer().descriptor,
    "GitBranch" to GitBranch.serializer().descriptor,
    "GitGraph" to GitGraph.serializer().descriptor,
    "GitGraph.changes" to GitGraph.Changes.serializer().descriptor,
    "DirEntry" to DirEntry.serializer().descriptor,
    "DirListing" to DirListing.serializer().descriptor,
    "FileStamp" to FileStamp.serializer().descriptor,
    "FileContent" to FileContent.serializer().descriptor,
    "FileContent.image" to FileContent.Image.serializer().descriptor,
    "PluginMethodSpec" to PluginMethodSpec.serializer().descriptor,
    "PluginSettingSpec.options" to PluginSettingSpec.SelectSpec.Option.serializer().descriptor,
    "PluginManifest" to PluginManifest.serializer().descriptor,
    "PluginManifest.web" to PluginWebFiles.serializer().descriptor,
    "PluginManifest.daemon" to PluginManifest.DaemonFiles.serializer().descriptor,
    "PluginInfo" to PluginInfo.serializer().descriptor,
    "PluginInfo.web" to PluginWebFiles.serializer().descriptor,
    "PluginInfo.daemon" to PluginDaemonInfo.serializer().descriptor,
    "CatalogPlugin" to CatalogPlugin.serializer().descriptor,
    "PluginGenre" to PluginGenre.serializer().descriptor,
    "PluginCatalog" to PluginCatalog.serializer().descriptor,
    "PluginEvent" to PluginEvent.serializer().descriptor,
    "ModelOption" to ModelOption.serializer().descriptor,
    "InputFile" to InputFile.serializer().descriptor,
    "WorktreeChanges" to WorktreeChanges.serializer().descriptor,
    "CommandResult" to CommandResult.serializer().descriptor,
    "SkillInfo" to SkillInfo.serializer().descriptor,
    "PastConversation" to PastConversation.serializer().descriptor,
    "ClientToHub.sessions" to WatchedSession.serializer().descriptor,
    "SenjuScreen" to SenjuScreen.serializer().descriptor,
    "ScreenSession" to ScreenSession.serializer().descriptor,
    "SenjuInfo" to SenjuInfo.serializer().descriptor,
    "ScreenGrant" to ScreenGrant.serializer().descriptor,
    "ScreenAsk" to ScreenAsk.serializer().descriptor,
)
