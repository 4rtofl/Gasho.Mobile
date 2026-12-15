// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.state.composer

import gasho.core.protocol.AgentKind
import gasho.core.protocol.AgentOperation
import gasho.core.protocol.EffortLevel
import gasho.core.protocol.InputFeature
import gasho.core.protocol.MachineInfo
import gasho.core.protocol.SessionInfo
import gasho.core.protocol.SessionModel
import gasho.core.state.format.relativeTime
import gasho.core.state.worktree.canDo
import gasho.core.state.worktree.sessionAgent
import kotlinx.datetime.TimeZone

// Web の `components/session-controls.tsx` の `MODELS`・`EFFORTS` と、`views/session.tsx` の `modelOptions`・`currentModel`・
// `legacyFeatures` の写し（Gasho.Web de26cba）。

/** Claude Code の /model の選択肢。選ぶと、送る前にこのセッションだけ切り替える。既定のものは設定で選ぶ。 */
data class ModelChoice(val id: SessionModel, val name: String, val description: String)

val MODELS: List<ModelChoice> = listOf(
    ModelChoice(SessionModel.Default, "既定", "Claude Code の既定（おすすめ）のモデル"),
    ModelChoice(SessionModel.Opus, "Opus", "複雑な作業にも、普段の作業にも"),
    ModelChoice(SessionModel.Fable, "Fable", "いちばん難しい課題に"),
    ModelChoice(SessionModel.Sonnet, "Sonnet", "簡単な作業を効率よく"),
    ModelChoice(SessionModel.Haiku, "Haiku", "短い質問に、いちばん速く答える"),
)

/** Claude Code の effort の段階（低い順）。名前は Claude Code のもの。 */
data class EffortChoice(val id: EffortLevel, val name: String, val description: String)

val EFFORTS: List<EffortChoice> = listOf(
    EffortChoice(EffortLevel.Low, "Low", "速さを優先する"),
    EffortChoice(EffortLevel.Medium, "Medium", "標準"),
    EffortChoice(EffortLevel.High, "High", "じっくり考える"),
    EffortChoice(EffortLevel.Xhigh, "xHigh", "さらにじっくり考える"),
    EffortChoice(EffortLevel.Max, "Max", "いちばんじっくり考える"),
)

/** 選択肢に無いモデルを使っているセッションの、今のモデル（入力欄のモデルの id）。 */
const val KEEP_MODEL = "keep"

/** 入力欄のモデルの選択肢（Web の `PromptModel`）。[id] は [SessionModel] の値か [KEEP_MODEL]。[badge] は名前の横の小さい札。 */
data class PromptModel(val id: String, val name: String, val description: String? = null, val badge: String? = null)

/**
 * working server が選択肢を読んでから、既定が指すモデルの名前（「既定（Sonnet 5.5）」）を出す長さ。既定は別のモデルに
 * 変わることがあるが、ほかの名前はほとんど変わらない。1 時間を過ぎたら、いつ読んだかを説明に添える。
 */
private const val DEFAULT_NAME_MAX_AGE_MS = 24 * 3_600_000L
private const val DEFAULT_NAME_AGE_NOTE_MS = 3_600_000L

/** できることを書かない gasho-daemon（0.6.0 より前）の入力: 0.5 はモデルを切り替えてファイルを運び、それより前は文字だけ。 */
fun legacyFeatures(daemonVersion: String?): List<InputFeature> {
    val parts = daemonVersion.orEmpty().split(".").map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
    val major = parts.getOrElse(0) { 0 }
    val minor = parts.getOrElse(1) { 0 }
    return if (major > 0 || minor >= 5) listOf(InputFeature.Model, InputFeature.Files) else emptyList()
}

/**
 * セッションが使っている選択肢のモデル。Claude Code の名前から決める: 「Sonnet 5.5 (default)」（既定を選んだあとの名前）は
 * 既定、ほかの名前は選択肢の名前（「Opus 5.5」）と同じもの。選択肢に無いモデル（「Opus 4.6」）は [KEEP_MODEL]。選択肢の名前が
 * 無ければ、系統（「opus」）で決める。分からないあいだ（gasho-daemon が起動の画面から読むまでの短いあいだ）は null。
 */
fun currentModel(machine: MachineInfo, label: String?): String? {
    if (label.isNullOrEmpty()) return null
    if (Regex("\\(default\\)", RegexOption.IGNORE_CASE).containsMatchIn(label)) return SessionModel.Default.value
    val name = label.replace(Regex("\\s*\\(.*\\)\\s*$"), "").trim().lowercase()
    machine.models?.let { models ->
        return models.firstOrNull { it.id != SessionModel.Default && it.name.lowercase() == name }?.id?.value ?: KEEP_MODEL
    }
    return Regex("^(opus|fable|sonnet|haiku)\\b").find(name)?.groupValues?.get(1) ?: KEEP_MODEL
}

/**
 * [model]（入力欄で選んでいるモデル。[SessionModel] の値か [KEEP_MODEL]）で、Claude Code の Fast を使えるか。Fast は
 * Fable 5.2・Opus 5.5・Opus 5 のもので、Sonnet と Haiku で `/fast on` にすると Opus に切り替わってしまうので、名前に sonnet か
 * haiku が入るモデルでは使えないとする（Gasho.Web と同じ）。既定は、それが指す
 * モデル（セッション自身の名前「Sonnet 5.5 (default)」、無ければ working server が読んだ名前）で決める。[label] はセッションの
 * モデルの名前。分からなければ使えるとする（gasho-daemon が切り替えられなければ `unapplied` で返す）。
 */
fun fastModel(machine: MachineInfo, model: String, label: String?): Boolean {
    val ownDefault = label?.takeIf { Regex("\\(default\\)", RegexOption.IGNORE_CASE).containsMatchIn(it) }
    val name = when (model) {
        SessionModel.Default.value -> ownDefault ?: machine.models?.firstOrNull { it.id == SessionModel.Default }?.name
        KEEP_MODEL -> label
        else -> model
    } ?: return true
    return !Regex("sonnet|haiku", RegexOption.IGNORE_CASE).containsMatchIn(name)
}

/**
 * 入力欄のモデルの選択肢。名前は working server が読んだもの（「既定（Sonnet 5.5）」「Opus 5.5」）。セッションのモデルと選んだ
 * モデルは、いつも選択肢に入れる。選択肢に無いモデルを使っているセッションは、それを先頭に置く。
 */
fun modelOptions(
    machine: MachineInfo,
    current: String?,
    label: String?,
    canPickFable: Boolean,
    picked: SessionModel?,
    now: Long,
    zone: TimeZone,
): List<PromptModel> {
    val named = machine.models?.associate { it.id to it.name }
    // セッション自身の既定の名前（「Sonnet 5.5 (default)」）がいちばん確か。選択肢の名前は、読んだときのもの。
    val ownDefault = if (current == SessionModel.Default.value) label?.replace(Regex("\\s*\\(default\\)\\s*$", RegexOption.IGNORE_CASE), "")?.trim() else null
    val readAt = machine.modelsAt
    val fresh = readAt != null && now - readAt < DEFAULT_NAME_MAX_AGE_MS
    val options = MODELS
        .filter { m -> (canPickFable || m.id != SessionModel.Fable) && (named == null || m.id in named || m.id.value == current || m.id == picked) }
        .map { m ->
            val name = named?.get(m.id)
            var shown = name ?: m.name
            var description = m.description
            if (m.id == SessionModel.Default) {
                shown = when {
                    !ownDefault.isNullOrEmpty() -> "既定（$ownDefault）"
                    name != null && fresh -> "既定（$name）"
                    else -> m.name
                }
                if (ownDefault.isNullOrEmpty() && name != null && fresh && readAt != null && now - readAt > DEFAULT_NAME_AGE_NOTE_MS) {
                    description = "${m.description}（${relativeTime(readAt, now, zone)}に確認）"
                }
            }
            PromptModel(m.id.value, shown, description, badge = if (m.id.value == current) "いま" else null)
        }
    return if (current == KEEP_MODEL && !label.isNullOrEmpty()) {
        listOf(PromptModel(KEEP_MODEL, label, "このセッションがいま使っているモデル", "いま")) + options
    } else {
        options
    }
}

/**
 * 入力欄で選べるもの（working server が知らせたもの、古い gasho-daemon は版から決めたもの）のうち、セッションのエージェントができるもの。
 * モデルは、Claude Code のセッションだけで選ぶ。ここで選べるのは Claude Code のモデル（[SessionModel]）だけで、Codex・Antigravity は
 * エージェントごとのモデルの一覧（`AgentInfo.models`）で切り替えるが、その仕組みはまだアプリに無いため（4rtofl/Gasho.Mobile#18）。
 * Effort は、Claude Code の値（`effort`）で送り、gasho-daemon がそのエージェントの近い値に寄せる。
 */
fun inputFeatures(machine: MachineInfo, session: SessionInfo): List<InputFeature> =
    (machine.features ?: legacyFeatures(machine.daemonVersion)).filter {
        canDo(machine, session, AgentOperation(it.value)) && (it != InputFeature.Model || sessionAgent(session) == AgentKind.Claude)
    }
