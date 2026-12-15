// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.settings

import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptRole

// Web の `apps/web/src/views/settings.tsx` の `SAMPLE` の写し（Gasho.Web de26cba）。

/** 会話の文字の大きさの見本: 頼み、Claude が使ったツール（セッションの画面と同じく 1 つの畳みに）、その答え。 */
val SAMPLE: List<TranscriptEntry> = listOf(
    TranscriptEntry(
        uuid = "sample-request",
        ts = "2026-11-14T00:41:00.000Z",
        role = TranscriptRole.User,
        blocks = listOf(TranscriptBlock.Text("ログインのボタンが押せないことがある。原因を調べて直して")),
    ),
    TranscriptEntry(
        uuid = "sample-tools",
        role = TranscriptRole.Assistant,
        blocks = listOf(
            TranscriptBlock.ToolUse(id = "sample-read", name = "Read", input = """{"file_path":"src/LoginForm.tsx"}"""),
            TranscriptBlock.ToolUse(
                id = "sample-edit",
                name = "Edit",
                input = """{"file_path":"src/LoginForm.tsx","old_string":"EMAIL.test(email)","new_string":"EMAIL.test(email.trim())"}""",
            ),
        ),
    ),
    TranscriptEntry(
        uuid = "sample-results",
        role = TranscriptRole.User,
        blocks = listOf(
            TranscriptBlock.ToolResult(toolUseId = "sample-read", content = "export function LoginForm() { … }", isError = false),
            TranscriptBlock.ToolResult(toolUseId = "sample-edit", content = "The file src/LoginForm.tsx has been updated successfully.", isError = false),
        ),
    ),
    TranscriptEntry(
        uuid = "sample-answer",
        role = TranscriptRole.Assistant,
        blocks = listOf(
            TranscriptBlock.Text(
                listOf(
                    "原因は、ボタンを押せなくする条件でした。メールアドレスの前後に**空白**が入っていると、形式が正しくないと判定されていました。",
                    "",
                    "```ts",
                    "const valid = EMAIL.test(email.trim());",
                    "```",
                    "",
                    "- 前後の空白を除いてから判定するように直しました",
                    "- `LoginForm` のテストを1件足しました",
                ).joinToString("\n"),
            ),
        ),
    ),
)
