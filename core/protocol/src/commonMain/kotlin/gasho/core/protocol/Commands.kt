// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

// ブラウザーが Gasho サーバーを通して working server に送る操作と、その答え。

/** 入力と一緒に送るファイル（`InputFile`）。`data` は base64。 */
@Serializable
data class InputFile(
    val name: String,
    val data: String,
)

/** working server への操作（`SessionCommand`）。`ClientToHub.Command` で `requestId` と `machine` を付けて送る。 */
@Serializable(with = SessionCommand.Serializer::class)
sealed interface SessionCommand {
    @Serializable
    data class SessionLaunch(
        val cwd: String,
        val name: String? = null,
        val trust: Boolean? = null,
        val agent: AgentKind? = null,
        val effort: EffortLevel? = null,
        val model: SessionModel? = null,
        val account: String? = null,
    ) : SessionCommand

    @Serializable
    data class FolderCreate(val parent: String, val name: String) : SessionCommand

    @Serializable
    data class RepoClone(val parent: String, val repo: String, val name: String? = null) : SessionCommand

    @Serializable
    data class RepoRegister(val path: String) : SessionCommand

    @Serializable
    data class RepoUnregister(val path: String) : SessionCommand

    @Serializable
    data class SessionInput(
        val sessionId: String,
        val text: String,
        val model: SessionModel? = null,
        val effort: EffortLevel? = null,
        val ultracode: Boolean? = null,
        /** `features` に `fast` がある gasho-daemon にだけ送る（古いものは知らない項目を拒む）。 */
        val fast: Boolean? = null,
        val files: List<InputFile>? = null,
        val via: String? = null,
    ) : SessionCommand

    @Serializable
    data class SessionInterrupt(val sessionId: String) : SessionCommand

    @Serializable
    data class SessionStopTask(val sessionId: String, val taskId: String? = null) : SessionCommand

    @Serializable
    data class SessionRename(val sessionId: String, val name: String) : SessionCommand

    @Serializable
    data class SessionPin(val sessionId: String, val pinned: Boolean) : SessionCommand

    @Serializable
    data class SessionFork(val sessionId: String, val name: String? = null, val account: String? = null) : SessionCommand

    @Serializable
    data class SessionRemove(val sessionId: String, val via: String? = null) : SessionCommand

    @Serializable
    data class SessionHistory(val cwd: String, val subfolders: Boolean? = null) : SessionCommand

    @Serializable
    data class SessionSkills(val sessionId: String) : SessionCommand

    @Serializable
    data class SessionResume(val sessionId: String, val account: String? = null) : SessionCommand

    @Serializable
    data class SessionWake(val sessionId: String) : SessionCommand

    @Serializable
    data class SessionEnd(val sessionIds: List<String>) : SessionCommand

    @Serializable
    data class PermissionAnswer(
        val sessionId: String,
        val permissionId: String,
        val decision: PermissionDecision,
        val answers: List<QuestionAnswer>? = null,
        val mode: PlanMode? = null,
        val message: String? = null,
    ) : SessionCommand

    @Serializable
    data class FileWrite(
        val sessionId: String,
        val path: String,
        val content: String,
        val baseHash: String? = null,
        val create: Boolean? = null,
    ) : SessionCommand

    @Serializable
    data class DaemonUpdate(val version: String) : SessionCommand

    @Serializable
    data class WorktreeRemove(
        val path: String,
        val branch: String? = null,
        val force: Boolean? = null,
        val pushed: List<String>? = null,
        val via: String? = null,
    ) : SessionCommand

    // アカウントの操作（4rtofl/Gasho.Epic#161）。アプリはまだ送らないが、写しの決まりどおり型は写す。

    @Serializable
    data class AccountLoginStart(val agent: AgentKind) : SessionCommand

    @Serializable
    data class AccountLoginCode(val loginId: String, val code: String) : SessionCommand

    @Serializable
    data class AccountLoginCancel(val loginId: String) : SessionCommand

    @Serializable
    data class AccountLogout(val agent: AgentKind, val account: String, val force: Boolean? = null) : SessionCommand

    @Serializable
    data class AccountDefaultSet(val agent: AgentKind, val account: String) : SessionCommand

    /**
     * Claude Code の API 接続を足す（`canAddApiAccount`、4rtofl/Gasho.Epic#777）。答えの `account` が足した接続の id。
     * [key] は API キーなので、[toString] に出さない。
     */
    @Serializable
    data class AccountApiAdd(
        val name: String,
        val url: String,
        val model: String,
        val contextTokens: RoundedInt? = null,
        val key: String,
    ) : SessionCommand {
        override fun toString(): String =
            "AccountApiAdd(name=$name, url=$url, model=$model, contextTokens=$contextTokens, key=***)"
    }

    /**
     * このセッションのあいだ、Senju の画面を [level] で使わせる（`SessionInfo.screenGrants`。always の答えと同じ）。
     * operate は、ほかのセッションが持っていた許可を移す。Beta 機能 senju が有効な gasho-daemon にだけ送る。
     */
    @Serializable
    data class ScreenGrant(val sessionId: String, val device: String, val level: ScreenLevel) : SessionCommand

    /** セッションの Senju の画面の許可をやめさせる。次の呼び出しから聞き直される。 */
    @Serializable
    data class ScreenRevoke(val sessionId: String, val device: String) : SessionCommand

    object Serializer : TaggedUnionSerializer<SessionCommand>(
        serialName = "gasho.SessionCommand",
        cases = listOf(
            tagged("session.launch", SessionLaunch.serializer()),
            tagged("folder.create", FolderCreate.serializer()),
            tagged("repo.clone", RepoClone.serializer()),
            tagged("repo.register", RepoRegister.serializer()),
            tagged("repo.unregister", RepoUnregister.serializer()),
            tagged("session.input", SessionInput.serializer()),
            tagged("session.interrupt", SessionInterrupt.serializer()),
            tagged("session.stopTask", SessionStopTask.serializer()),
            tagged("session.rename", SessionRename.serializer()),
            tagged("session.pin", SessionPin.serializer()),
            tagged("session.fork", SessionFork.serializer()),
            tagged("session.remove", SessionRemove.serializer()),
            tagged("session.history", SessionHistory.serializer()),
            tagged("session.skills", SessionSkills.serializer()),
            tagged("session.resume", SessionResume.serializer()),
            tagged("session.wake", SessionWake.serializer()),
            tagged("session.end", SessionEnd.serializer()),
            tagged("permission.answer", PermissionAnswer.serializer()),
            tagged("file.write", FileWrite.serializer()),
            tagged("daemon.update", DaemonUpdate.serializer()),
            tagged("worktree.remove", WorktreeRemove.serializer()),
            tagged("account.login.start", AccountLoginStart.serializer()),
            tagged("account.login.code", AccountLoginCode.serializer()),
            tagged("account.login.cancel", AccountLoginCancel.serializer()),
            tagged("account.logout", AccountLogout.serializer()),
            tagged("account.default.set", AccountDefaultSet.serializer()),
            tagged("account.api.add", AccountApiAdd.serializer()),
            tagged("screen.grant", ScreenGrant.serializer()),
            tagged("screen.revoke", ScreenRevoke.serializer()),
        ),
        unknown = { type, _ -> throw SerializationException("知らない working server への操作です: $type") },
        unknownJson = { null },
    )
}

/** `force` を付けずに worktree を消せなかった理由（`WorktreeChanges`）。 */
@Serializable
data class WorktreeChanges(
    val uncommitted: RoundedInt,
    val unpushed: RoundedInt,
)

/** 操作の答え（`CommandResult`）。 */
@Serializable
data class CommandResult(
    val ok: Boolean,
    val error: String? = null,
    val sessionId: String? = null,
    val queued: Boolean? = null,
    val warning: String? = null,
    val unapplied: List<SwitchField>? = null,
    val path: String? = null,
    val needsTrust: Boolean? = null,
    val trustWarnings: List<String>? = null,
    val written: FileStamp? = null,
    val conflict: Boolean? = null,
    val history: List<PastConversation>? = null,
    val ended: List<String>? = null,
    val changes: WorktreeChanges? = null,
    val skills: List<SkillInfo>? = null,
    val login: AccountLogin? = null,
    /** account.default.set（Codex）：app-server を起動し直して止まったターンの数。 */
    val stoppedTurns: RoundedInt? = null,
    val inUse: List<String>? = null,
    /** account.api.add：足した API 接続の id（`AgentAccount.id`）。 */
    val account: String? = null,
)

/** セッションの Claude Code が `/` のあとに受け付けるスキルとコマンド（`SkillInfo`）。 */
@Serializable
data class SkillInfo(
    val name: String,
    val description: String? = null,
)

/** working server に残っていて、どの Claude Code も開いていない会話（`PastConversation`）。 */
@Serializable
data class PastConversation(
    val sessionId: String,
    val title: String? = null,
    val cwd: String,
    val lastActivityAt: RoundedLong,
)
