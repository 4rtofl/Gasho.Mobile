// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.testing

import gasho.core.protocol.Compaction
import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptRole
import kotlinx.serialization.json.JsonPrimitive

// 見本の会話（tools/web-shots/world.ts の `entry`・`text`・`tool`・`richTranscript`・`transcriptsOfMac`）。

internal const val MINUTE: Long = 60_000
internal const val HOUR: Long = 3_600_000
internal const val DAY: Long = 24 * HOUR

/**
 * world.ts と同じ順に会話の発言を作る。発言の uuid（`shot-<n>`）と時刻（[now] の 30 分前から 20 秒ずつ）、ツールの
 * 呼び出しの id（`toolu_shot_<n>`）は、world.ts と同じく、作るたびに 1 つ進む番号 n で決める。
 *
 * world.ts の n は、Playwright の worker が読み込んだときに 0 から始まり、同じ worker で流したテストのあいだ進み続ける。
 * ここでは [from] から始める（0 なら、その worker で最初に流したテストと同じ値になる）。
 */
internal class SampleTranscripts(private val now: Long, from: Int = 0) {
    private var n = from

    private fun entry(role: TranscriptRole, blocks: List<TranscriptBlock>, interrupted: Boolean? = null, compaction: Compaction? = null): TranscriptEntry {
        n++
        return TranscriptEntry(
            uuid = "shot-$n",
            ts = isoString(now - 30 * MINUTE + n * 20_000L),
            role = role,
            blocks = blocks,
            interrupted = interrupted,
            compaction = compaction,
        )
    }

    private fun text(role: TranscriptRole, text: String): TranscriptEntry = entry(role, listOf(TranscriptBlock.Text(text)))

    /** ツールの呼び出しと、その結果。[input] は `JSON.stringify(input, null, 2)` と同じ文字にする。 */
    private fun tool(name: String, input: List<Pair<String, String>>, result: String, summary: String, isError: Boolean = false): List<TranscriptEntry> {
        val id = "toolu_shot_${++n}"
        return listOf(
            entry(TranscriptRole.Assistant, listOf(TranscriptBlock.ToolUse(id = id, name = name, input = prettyJson(input), summary = summary))),
            entry(TranscriptRole.User, listOf(TranscriptBlock.ToolResult(toolUseId = id, content = result, isError = isError))),
        )
    }

    /** 作業中のセッションの会話: Markdown、ツールの呼び出し、エラー、要約、中断（world.ts の `richTranscript`）。 */
    private fun richTranscript(): List<TranscriptEntry> = buildList {
        add(text(TranscriptRole.User, "ログイン画面のエラー表示を直してください。パスワードが違うときに、何も出ずに止まります。"))
        add(text(TranscriptRole.Assistant, "ログイン画面のコードを読んで、エラーの扱いを確かめます。"))
        addAll(
            tool(
                "Read",
                listOf("file_path" to "/Users/me/work/gasho-app/src/login.tsx"),
                "     1\timport { useState } from \"react\";\n     2\texport function Login() {\n     3\t  const [error, setError] = useState<string>();",
                summary = "src/login.tsx",
            ),
        )
        addAll(
            tool(
                "Bash",
                listOf("command" to "npm test -- login", "description" to "ログインのテストを流す"),
                "FAIL src/login.test.tsx\n  ✕ shows the error when the password is wrong (34 ms)\n\nTests: 1 failed, 12 passed",
                summary = "npm test -- login",
                isError = true,
            ),
        )
        add(
            text(
                TranscriptRole.Assistant,
                listOf(
                    "原因が分かりました。`signIn()` が失敗したときに、`setError` を呼んでいません。",
                    "",
                    "## 直すところ",
                    "",
                    "1. `catch` で `setError(e.message)` を呼ぶ",
                    "2. エラーの文を、入力欄の下に**赤い字**で出す",
                    "3. テストを足す",
                    "",
                    "```tsx",
                    "try {",
                    "  await signIn(email, password);",
                    "} catch (e) {",
                    "  setError(e instanceof Error ? e.message : String(e));",
                    "}",
                    "```",
                    "",
                    "| 場合 | 今 | 直したあと |",
                    "|---|---|---|",
                    "| パスワードが違う | 何も出ない | 「パスワードが違います」 |",
                    "| 通信が切れた | 止まる | 「つながりません」 |",
                    "",
                    "> 補足: ほかの画面（設定の画面）にも同じ書き方があります。",
                ).joinToString("\n"),
            ),
        )
        addAll(
            tool(
                "Edit",
                listOf(
                    "file_path" to "/Users/me/work/gasho-app/src/login.tsx",
                    "old_string" to "} catch {}",
                    "new_string" to "} catch (e) { setError(String(e)); }",
                ),
                "The file /Users/me/work/gasho-app/src/login.tsx has been updated.",
                summary = "src/login.tsx",
            ),
        )
        add(entry(TranscriptRole.System, listOf(TranscriptBlock.Text("Conversation compacted")), compaction = Compaction.Mark))
        add(
            entry(
                TranscriptRole.User,
                listOf(TranscriptBlock.Text("This session is being continued from a previous conversation. Summary: ログイン画面のエラー表示を直している。")),
                compaction = Compaction.Summary,
            ),
        )
        add(text(TranscriptRole.User, "テストも流してください"))
        add(entry(TranscriptRole.User, listOf(TranscriptBlock.Text("[Request interrupted by user]")), interrupted = true))
        add(text(TranscriptRole.User, "やっぱり、先に設定の画面も同じように直してから流してください。"))
        addAll(
            tool(
                "Grep",
                listOf("pattern" to "catch \\{\\}", "path" to "src"),
                "src/settings.tsx:88:    } catch {}\nsrc/profile.tsx:41:    } catch {}",
                summary = "catch {}",
            ),
        )
        add(text(TranscriptRole.Assistant, "設定の画面とプロフィールの画面にも同じ書き方がありました。2 か所を直してから、テストを流します。"))
    }

    /** mac-studio のセッションの会話を、セッションの id ごとに（world.ts の `transcriptsOfMac`）。terminal で起動した会話のものは無い。 */
    fun transcriptsOfMac(): Map<String, List<TranscriptEntry>> {
        val ids = SampleWorld.Ids
        // world.ts の object literal と同じ順に作る（n が進む順が同じになる）。
        val out = LinkedHashMap<String, List<TranscriptEntry>>()
        out[ids.BUSY] = richTranscript()
        out[ids.WAITING] = buildList {
            add(text(TranscriptRole.User, "README を英語でも書いて、main に push してください。"))
            addAll(
                tool(
                    "Write",
                    listOf("file_path" to "/Users/me/work/gasho-app/README.en.md", "content" to "# Gasho App\n..."),
                    "File created successfully at: /Users/me/work/gasho-app/README.en.md",
                    summary = "README.en.md",
                ),
            )
            add(text(TranscriptRole.Assistant, "英語の README を書きました。main に push します。"))
        }
        out[ids.QUESTION] = listOf(
            text(TranscriptRole.User, "通知を出せるようにしてください。"),
            text(TranscriptRole.Assistant, "通知を出すときを決めるため、質問します。"),
        )
        out[ids.PLAN] = listOf(
            text(TranscriptRole.User, "設定の画面が長いので分けたいです。計画を立ててください。"),
            text(TranscriptRole.Assistant, "計画を立てました。承認をお願いします。"),
        )
        out[ids.IDLE] = listOf(
            text(TranscriptRole.User, "一覧を新しい順に並べてください。"),
            text(TranscriptRole.Assistant, "新しい順に並べるように直しました。テストも通っています。"),
        )
        out[ids.HIBERNATED] = listOf(
            text(TranscriptRole.User, "API の形を相談したいです。"),
            text(TranscriptRole.Assistant, "REST と WebSocket のどちらにするか、使い方から決めましょう。"),
        )
        out[ids.LONG] = List(6) { i ->
            text(
                if (i % 2 == 0) TranscriptRole.User else TranscriptRole.Assistant,
                "${i + 1} 番目の発言です。${"長い文が続くときの折り返しを確かめます。".repeat(6)}",
            )
        }
        out[ids.EMPTY] = emptyList()
        return out
    }
}

/** 文字の値だけを持つ JSON の object を、`JSON.stringify(value, null, 2)` と同じ形で書く。 */
internal fun prettyJson(fields: List<Pair<String, String>>): String =
    fields.joinToString(",\n", prefix = "{\n", postfix = "\n}") { (key, value) -> "  ${JsonPrimitive(key)}: ${JsonPrimitive(value)}" }

/** ミリ秒の時刻を、JavaScript の `Date.prototype.toISOString()` と同じ形（UTC、ミリ秒の 3 桁まで、`Z` で終わる）で書く。 */
internal fun isoString(ms: Long): String {
    val days = ms.floorDiv(DAY)
    val inDay = ms.mod(DAY)
    // 日の数から年・月・日を出す（Howard Hinnant の civil_from_days）。
    val z = days + 719_468
    val era = (if (z >= 0) z else z - 146_096) / 146_097
    val doe = z - era * 146_097
    val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val day = doy - (153 * mp + 2) / 5 + 1
    val month = if (mp < 10) mp + 3 else mp - 9
    val year = yoe + era * 400 + if (month <= 2) 1 else 0
    fun two(v: Long) = v.toString().padStart(2, '0')
    return "${year.toString().padStart(4, '0')}-${two(month)}-${two(day)}" +
        "T${two(inDay / HOUR)}:${two(inDay / MINUTE % 60)}:${two(inDay / 1_000 % 60)}.${(inDay % 1_000).toString().padStart(3, '0')}Z"
}

/** 日本時間の日付（YYYY-MM-DD）。world.ts の `new Date(t + 9 * H).toISOString().slice(0, 10)`。 */
internal fun jstDay(ms: Long): String = isoString(ms + 9 * HOUR).substring(0, 10)
