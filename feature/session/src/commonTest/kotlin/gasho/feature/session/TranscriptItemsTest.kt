// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.session

import gasho.core.protocol.Compaction
import gasho.core.protocol.SentFile
import gasho.core.protocol.SentFileKind
import gasho.core.protocol.SentFiles
import gasho.core.protocol.TranscriptBlock
import gasho.core.protocol.TranscriptEntry
import gasho.core.protocol.TranscriptRole
import gasho.core.state.ShellOutput
import gasho.core.state.emptyShellInput
import gasho.core.state.isShellInput
import gasho.core.state.shellCommand
import gasho.core.state.shellOutput
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Web の `test/transcript-items.test.ts`・`test/shell.test.ts`・`test/sent-files.test.ts` の写し。 */
class TranscriptItemsTest {
    // Claude Code は、ツールの呼び出しと結果を 1 つずつ別の発言として記録する。
    private fun call(id: String, name: String = "Bash", isSidechain: Boolean? = null, uuid: String = "u-$id") = TranscriptEntry(
        uuid = uuid,
        role = TranscriptRole.Assistant,
        blocks = listOf(TranscriptBlock.ToolUse(id = id, name = name, input = "{}", summary = "$name $id")),
        isSidechain = isSidechain,
    )

    private fun result(id: String, isSidechain: Boolean? = null) = TranscriptEntry(
        uuid = "r-$id",
        role = TranscriptRole.User,
        blocks = listOf(TranscriptBlock.ToolResult(toolUseId = id, content = "", isError = false)),
        isSidechain = isSidechain,
    )

    private fun text(uuid: String, role: TranscriptRole = TranscriptRole.Assistant) = TranscriptEntry(uuid = uuid, role = role, blocks = listOf(TranscriptBlock.Text(uuid)))

    private fun items(entries: List<TranscriptEntry>, start: Int = 0): List<TranscriptItem> {
        val calls = entries.flatMap { e -> e.blocks.mapNotNull { (it as? TranscriptBlock.ToolUse)?.id } }.toSet()
        return transcriptItems(entries, start) { it != null && it in calls }
    }

    /** 「tools:<呼び出しの id>」か「<種類>:<key>」。形をひと目で比べる。 */
    private fun shape(list: List<TranscriptItem>): List<String> = list.map {
        when (it) {
            is TranscriptItem.Tools -> "tools:" + it.calls.joinToString(",") { c -> c.id.orEmpty() }
            is TranscriptItem.Entry -> "entry:${it.key}"
            is TranscriptItem.Shell -> "shell:${it.key}"
            is TranscriptItem.Compaction -> "compaction:${it.key}"
        }
    }

    @Test
    fun 続けて呼んだツールは_間の結果ごと_1_つにまとめ_1_つだけの呼び出しはそのまま() {
        val list = items(listOf(text("t1", TranscriptRole.User), call("a"), result("a"), call("b"), result("b"), call("c"), result("c"), text("t2"), call("d"), result("d")))
        assertEquals(listOf("entry:t1", "tools:a,b,c", "entry:t2", "entry:u-d"), shape(list))
        // まとまりは最初の呼び出しから key を取るので、呼び出しが足されても key（と開いた状態）が変わらない。
        assertEquals("tools:u-a", list[1].key)
        val later = items(listOf(text("t1", TranscriptRole.User), call("a"), result("a"), call("b"), result("b"), call("c"), result("c"), call("e")))
        assertEquals(listOf("entry:t1", "tools:a,b,c,e"), shape(later))
        assertEquals("tools:u-a", later[1].key)
    }

    @Test
    fun 結果の前にまとめて呼んだツールも_1_つにまとめる() {
        assertEquals(listOf("tools:a,b,c"), shape(items(listOf(call("a"), call("b"), call("c"), result("a"), result("b"), result("c")))))
    }

    @Test
    fun ちがうツールも続けば_1_つにまとめ_文字と割り込みで切る() {
        val stop = TranscriptEntry(uuid = "stop", role = TranscriptRole.User, interrupted = true, blocks = listOf(TranscriptBlock.Text("[Request interrupted by user]")))
        val list = items(
            listOf(
                call("a"), result("a"), call("r", "Read"), result("r"), call("b"), result("b"), text("t"), call("c", "Grep"), result("c"),
                stop, call("e", "Edit"), result("e"), call("f", "Edit"), result("f"),
            ),
        )
        assertEquals(listOf("tools:a,r,b", "entry:t", "entry:u-c", "entry:stop", "tools:e,f"), shape(list))
    }

    @Test
    fun 呼び出しが前のページにある結果は_それだけで出す() {
        val list = items(listOf(result("old1"), result("old2"), call("a"), result("a"), call("b"), result("b")))
        assertEquals(listOf("entry:r-old1", "entry:r-old2", "tools:a,b"), shape(list))
    }

    @Test
    fun サブエージェントの呼び出しは_セッションの呼び出しとまとめない() {
        val list = items(listOf(call("a"), result("a"), call("b", isSidechain = true), result("b", true), call("c", isSidechain = true), result("c", true)))
        assertEquals(listOf("entry:u-a", "tools:b,c"), shape(list))
        assertTrue((list[1] as TranscriptItem.Tools).isSidechain)
    }

    @Test
    fun uuid_の無い発言は_会話の全体での位置を_key_にする() {
        val list = items(listOf(text("x").copy(uuid = ""), call("a", uuid = ""), result("a"), call("b", uuid = "")), 40)
        assertEquals(listOf("i40", "tools:i41"), list.map { it.key })
    }

    // 要約は、要約した所と、そのすぐあとの、会話が続ける要約として記録される。
    private fun mark(uuid: String) = TranscriptEntry(
        uuid = uuid,
        ts = "2026-11-13T16:47:18.040Z",
        role = TranscriptRole.System,
        compaction = Compaction.Mark,
        blocks = listOf(TranscriptBlock.Text("Conversation compacted")),
    )

    private fun summary(uuid: String) = TranscriptEntry(uuid = uuid, role = TranscriptRole.System, compaction = Compaction.Summary, blocks = listOf(TranscriptBlock.Text("## 依頼")))

    @Test
    fun 要約した所と要約は_1_つにまとめ_ツールのまとまりを切る() {
        val list = items(listOf(call("a"), result("a"), call("b"), result("b"), mark("m"), summary("s"), call("c"), result("c"), call("d")))
        assertEquals(listOf("tools:a,b", "compaction:compaction:s", "tools:c,d"), shape(list))
        val item = list[1] as TranscriptItem.Compaction
        assertEquals("## 依頼", item.summary)
        assertEquals("2026-11-13T16:47:18.040Z", item.ts)
    }

    @Test
    fun ページで切れた要約や_まだ要約の無い要約も_1_つで_要約から_key_を取る() {
        // 要約した所のページがまだ無い: 来ても key は変わらない。
        assertEquals(listOf("compaction:compaction:s", "entry:t"), shape(items(listOf(summary("s"), text("t", TranscriptRole.User)))))
        // 要約がまだ記録されていないか、読み込まれていない: 要約した所だけ。
        val alone = items(listOf(text("t"), mark("m"), text("u", TranscriptRole.User)))
        assertEquals(listOf("entry:t", "compaction:compaction:m", "entry:u"), shape(alone))
        assertNull((alone[1] as TranscriptItem.Compaction).summary)
        // uuid が無ければ、会話の全体での位置で。
        assertEquals(listOf("compaction:compaction:i11"), shape(items(listOf(mark(""), summary("")), 10)))
    }

    // Claude Code 2.1.323 が記録したとおり: コマンド、出力（失敗したコマンドは stderr に出す）。
    private val input = "<bash-input>echo hello-gasho && pwd</bash-input>"
    private val output = "<bash-stdout>hello-gasho\n/tmp/bash-probe</bash-stdout><bash-stderr></bash-stderr>"
    private val failed = "<bash-stdout></bash-stdout><bash-stderr>start\nout-line\nerr-line\n</bash-stderr>"

    private fun user(uuid: String, text: String) =
        TranscriptEntry(uuid = uuid, role = TranscriptRole.User, ts = "2026-11-13T16:52:19Z", blocks = listOf(TranscriptBlock.Text(text)))

    @Test
    fun シェルモードのコマンドと出力を_切られたものも読む() {
        assertEquals("echo hello-gasho && pwd", shellCommand(input))
        assertEquals("ls -la\n| head", shellCommand("<bash-input>ls -la\n| head</bash-input>\n"))
        assertEquals(ShellOutput("hello-gasho\n/tmp/bash-probe", ""), shellOutput(output))
        assertEquals(ShellOutput("", "start\nout-line\nerr-line\n"), shellOutput(failed))
        // gasho-daemon は長い文字を切る: 「<bash-stdout>…… (+120 chars)」。
        assertEquals(ShellOutput("aaaa… (+120 chars)", ""), shellOutput("<bash-stdout>aaaa… (+120 chars)"))
        assertEquals(ShellOutput("out", "err… (+9 chars)"), shellOutput("<bash-stdout>out</bash-stdout><bash-stderr>err… (+9 chars)"))
        // 出力に閉じるタグが入っている（それを書いたファイルを cat した）: 出力はその先まで続く。
        val printed = "const CLOSE = \"</bash-stdout>\";\nline after"
        assertEquals(ShellOutput(printed, "warn"), shellOutput("<bash-stdout>$printed</bash-stdout><bash-stderr>warn</bash-stderr>"))
        assertEquals(ShellOutput(printed, ""), shellOutput("<bash-stdout>$printed</bash-stdout>"))
        assertEquals(ShellOutput("out", ""), shellOutput("<bash-stdout>out</bash-stdout><bash-std… (+20 chars)"))
        for (other in listOf("echo hi", "I typed <bash-input>x</bash-input> here", "<local-command-stdout>x</local-command-stdout>")) {
            assertNull(shellCommand(other), other)
            assertNull(shellOutput(other), other)
        }
        // JavaScript の `$` と同じく、閉じるタグの無いコマンドは、最後の改行まで入れる。
        assertEquals("ls\n", shellCommand("<bash-input>ls\n"))
        assertTrue(isShellInput("!ls"))
        assertFalse(isShellInput("ls !"))
        assertTrue(emptyShellInput("!  "))
        assertFalse(emptyShellInput("!ls"))
    }

    @Test
    fun コマンドとそのあとの出力は_1_つで_ページの境目で切れたら別々() {
        val entries = listOf(user("q", "質問"), user("in", input), user("out", output), user("in2", "<bash-input>false</bash-input>"), user("out2", failed))
        val list = transcriptItems(entries, 0) { false }
        assertEquals(
            listOf("entry:q", "shell:in:echo hello-gasho && pwd:out", "shell:in2:false:out"),
            list.map { if (it is TranscriptItem.Shell) "shell:${it.key}:${it.command ?: "-"}:${if (it.output != null) "out" else "-"}" else "entry:${it.key}" },
        )
        val shell = list[1] as TranscriptItem.Shell
        assertEquals("2026-11-13T16:52:19Z", shell.ts)
        assertEquals("hello-gasho\n/tmp/bash-probe", shell.output?.stdout)
        // 前のページがコマンドで終わり、次のページが出力で始まる。
        assertEquals(listOf("echo hello-gasho && pwd" to null), transcriptItems(listOf(user("in", input)), 0) { false }.map { (it as TranscriptItem.Shell).command to it.output })
        val split = transcriptItems(listOf(user("out", output), user("q", "次")), 10) { false }
        assertEquals(null to "hello-gasho\n/tmp/bash-probe", (split[0] as TranscriptItem.Shell).let { it.command to it.output?.stdout })
        assertTrue(split[1] is TranscriptItem.Entry)
        // シェルのコマンドの前後のツールの呼び出しは、それと 1 つにしない。
        fun c(id: String) = TranscriptEntry(uuid = id, role = TranscriptRole.Assistant, blocks = listOf(TranscriptBlock.ToolUse(id = id, name = "Bash", input = "{}")))
        assertEquals(
            listOf("tools", "shell", "tools"),
            transcriptItems(listOf(c("c1"), c("c2"), user("in", input), user("out", output), c("c3"), c("c4")), 0) { true }.map {
                when (it) {
                    is TranscriptItem.Tools -> "tools"
                    is TranscriptItem.Shell -> "shell"
                    else -> "other"
                }
            },
        )
    }

    @Test
    fun 画像と動画は_Gasho_サーバーを通して_セッションとファイルのパスで読む() {
        assertEquals(
            "/media/m-1/s%201?path=%2Ftmp%2Fclaude-1000%2Fx%2F%E3%82%B7%E3%83%A7%E3%83%83%E3%83%88%20%231.png",
            mediaUrl("m-1", "s 1", "/tmp/claude-1000/x/ショット #1.png"),
        )
        assertEquals("shot.png", fileName("/tmp/x/shot.png"))
        assertEquals("shot.png", fileName("shot.png"))
        assertEquals("/", fileName("/"))
    }

    @Test
    fun 画像と動画はそのまま出し_ファイルとして送ったものとほかは名前で出す() {
        val png = SentFile("/w/a.png", SentFileKind.Image)
        val mp4 = SentFile("/w/b.mp4", SentFileKind.Video)
        val md = SentFile("/w/c.md", SentFileKind.File)
        assertEquals(SentFilesLayout(shown = listOf(png, mp4), listed = listOf(md), viewable = listOf(png, mp4)), sentFilesLayout(listOf(png, md, mp4), false))
        // ファイルとして送った: 名前で出すが、大きく出すときは順に見る。
        assertEquals(SentFilesLayout(shown = emptyList(), listed = listOf(png, md, mp4), viewable = listOf(png, mp4)), sentFilesLayout(listOf(png, md, mp4), true))
    }

    @Test
    fun Claude_が送ったファイルはツールのまとまりを切り_その結果はそれだけで出さない() {
        val sent = TranscriptEntry(
            uuid = "f",
            role = TranscriptRole.Assistant,
            blocks = listOf(TranscriptBlock.ToolUse(id = "f1", name = "SendUserFile", input = "{}", sent = SentFiles(listOf(SentFile("/w/a.png", SentFileKind.Image))))),
        )
        val calls = setOf("a", "b", "c", "f1")
        val list = transcriptItems(listOf(call("a"), result("a"), call("b"), result("b"), sent, result("f1"), call("c"), result("c")), 0) { it != null && it in calls }
        assertEquals(listOf("tools:a,b", "entry:f", "entry:u-c"), shape(list))
    }

    @Test
    fun ツールの入力は_JavaScript_と同じ形の_JSON_にする() {
        assertEquals("{\n  \"command\": \"npm test\",\n  \"timeout\": 1000,\n  \"n\": [\n    1,\n    true,\n    null\n  ],\n  \"o\": {}\n}", prettyJson("{\"command\":\"npm test\",\"timeout\":1000,\"n\":[1,true,null],\"o\":{}}"))
        assertEquals("{\n  \"1\": 2,\n  \"b\": 1.5,\n  \"c\": 100\n}", prettyJson("{\"b\":1.50,\"1\":2,\"c\":1e2}"))
        assertEquals("{\n  \"s\": \"a\\\"b\\\\\\n\\u0001\"\n}", prettyJson("{\"s\":\"a\\\"b\\\\\\n\\u0001\"}"))
        assertEquals("{\"cut", prettyJson("{\"cut"))
        assertEquals("npm test", toolSummary("{\"description\":\"d\",\"command\":\"npm test\"}"))
        assertEquals("{\"command\":1}", toolSummary("{\"command\":1}"))
        assertEquals("d", toolSummary("{\"command\":null,\"description\":\"d\"}"))
    }

    @Test
    fun Gasho_から送ったファイルの行は_日時を除いた名前で出す() {
        assertEquals(
            listOf(UserPart.Text("見てください"), UserPart.File("shot.png", "/tmp/gasho/attachments/abc/20261204T101500-3-shot.png"), UserPart.Text("続き")),
            userParts("見てください\n @/tmp/gasho/attachments/abc/20261204T101500-3-shot.png \n続き"),
        )
    }
}
