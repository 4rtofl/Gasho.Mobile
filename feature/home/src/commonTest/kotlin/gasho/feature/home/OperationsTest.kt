// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.feature.home

import gasho.core.protocol.MachineHookEvent
import gasho.core.state.route.Route
import gasho.core.testing.SampleWorld
import gasho.core.testing.SampleWorld.Ids
import gasho.core.testing.SampleWorld.MAC_STUDIO
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** 「最近の操作」の行（[operationLines]）と文（[operationText]）を、Web の `operationText` のコメントにある summary の形で確かめる。 */
class OperationsTest {
    private val now = 1_796_353_200_000L
    private val tokyo = TimeZone.of("Asia/Tokyo")
    private val minute = 60_000L

    private fun op(event: String, summary: String? = null, sessionId: String = "", machine: String = MAC_STUDIO, at: Long = now) =
        MachineHookEvent(sessionId = sessionId, event = "Gasho:$event", at = at, summary = summary, machine = machine)

    private fun text(event: String, summary: String? = null) = operationText(op(event, summary))

    private fun lines(vararg operations: MachineHookEvent) = operationLines(operations.toList(), listOf(SampleWorld.macStudio(now)), now, tokyo)

    private fun screenLines(vararg operations: MachineHookEvent) =
        operationLines(operations.toList(), listOf(SampleWorld.macStudio(now)), now, tokyo, screen = true)

    /** 画面の操作の記録（gasho-daemon の `screen.rs` の `record`）。[minutesAgo] 分前に、#42 が呼んだもの。 */
    private fun screen(command: String, summary: String, minutesAgo: Long, sessionId: String = Ids.BUSY) =
        op("screen.$command", summary, sessionId = sessionId, at = now - minutesAgo * minute)

    @Test
    fun プラグインの操作() {
        assertEquals("プラグインを有効にした：Notes", text("plugin.enable", "Notes [on]"))
        assertEquals("プラグインを無効にした：Notes", text("plugin.enable", "Notes [off]"))
        assertEquals("プラグインを動かす working server を変更：Notes：mac-studio", text("plugin.machines", "Notes：mac-studio"))
        assertEquals("プラグインの設定を変更：Notes：保存先", text("plugin.setting", "Notes：保存先 = /Users/me/notes"))
        assertEquals("プラグインを追加：Notes 1.2.0", text("plugin.install", "Notes 1.2.0"))
        assertEquals("プラグインを追加：Notes [link]", text("plugin.install", "Notes [link]"))
        assertEquals("プラグインを更新：Notes 1.2.0 → 1.3.0", text("plugin.update", "Notes 1.2.0 → 1.3.0"))
        assertEquals("プラグインを外した：Notes", text("plugin.remove", "Notes [link]"))
        assertEquals("Notes：メモを保存した", text("plugin.call", "Notes：メモを保存した"))
        assertEquals("gasho-daemon を更新：0.15.0 → 0.16.0", text("daemon.update", "0.15.0 → 0.16.0"))
    }

    @Test
    fun プラグインのターミナルは_プラグインの名前で() {
        assertEquals("ターミナルを開いた：Terminal", text("terminal.open", "Terminal：/Users/me/work/gasho-app"))
        assertEquals("ターミナルを閉じた：Terminal", text("terminal.close", "Terminal：/Users/me/work/gasho-app (by iPhone)"))
        assertEquals("ターミナルを終了：Terminal", text("terminal.end", "Terminal：/Users/me/work/gasho-app"))
        assertEquals("ターミナルを開いた", text("terminal.open"))
    }

    @Test
    fun ターミナルの記録も_最近の操作に出す() {
        // Gasho サーバーは操作の記録を最新の 20 件だけ送る。Web でターミナルを使うと、その大半が terminal.* になる。
        val inputs = (1..2).map { op("session.input", "指示 $it", at = now - (30 - it) * minute) }
        val terminals = (1..18).map { i ->
            op(if (i % 2 == 1) "terminal.open" else "terminal.close", "Terminal：/Users/me/work/gasho-app", at = now - (20 - i) * minute)
        }
        val got = lines(*(inputs + terminals).toTypedArray())
        assertEquals(OPERATIONS_SHOWN, got.size)
        assertEquals("ターミナルを閉じた：Terminal", got.first().text)
        assertEquals(setOf("Gasho:terminal.open", "Gasho:terminal.close"), got.map { it.event }.toSet())
    }

    @Test
    fun フォルダーとリポジトリとファイルは_最後の名前で() {
        assertEquals("起動：gasho-app", text("session.launch", "/Users/me/work/gasho-app"))
        assertEquals("信頼して起動：gasho-app", text("session.launch", "/Users/me/work/gasho-app/ [trust]"))
        assertEquals("フォルダーを作成：new-app", text("folder.create", "/Users/me/work/new-app"))
        assertEquals("clone：4rtofl/gasho-app", text("repo.clone", "4rtofl/gasho-app → /Users/me/work/gasho-app"))
        assertEquals("リポジトリを登録：gasho-app", text("repo.register", "/Users/me/work/gasho-app"))
        assertEquals("リポジトリを解除：gasho-app", text("repo.unregister", "/Users/me/work/gasho-app/"))
        assertEquals("ファイルを作成：a.md", text("file.write", "notes/a.md [new] [1KB]"))
        assertEquals("ファイルを保存：a.md", text("file.write", "notes/a.md [12KB]"))
        assertEquals("worktree を削除（変更を捨てて）：path", text("worktree.remove", "/path [branch: b] [force] [sessions: a, b] [via: plugin]"))
        assertEquals("worktree を削除：gasho-app-issue-42", text("worktree.remove", "/Users/me/work/gasho-app-issue-42 [branch: feat/42-login-error]"))
    }

    @Test
    fun セッションの操作() {
        assertEquals("作業を止めた", text("session.interrupt"))
        assertEquals("バックグラウンドのタスクを止めた：開発サーバー", text("session.stopTask", "開発サーバー [shell]"))
        assertEquals("バックグラウンドのタスクをすべて止めた", text("session.stopTask", "[all]"))
        assertEquals("名前を変更：#42 ログイン画面", text("session.rename", "#42 ログイン画面"))
        assertEquals("名前を変えた", text("session.rename"))
        assertEquals("フォーク：#42 の続き", text("session.fork", "#42 の続き"))
        assertEquals("フォークした", text("session.fork", ""))
        assertEquals("削除：古い作業", text("session.remove", "古い作業"))
        assertEquals("セッションを削除した", text("session.remove"))
        assertEquals("Gasho の外の会話を終了：notes-gasho", text("session.end", "notes-gasho"))
    }

    @Test
    fun 権限の確認への答え() {
        assertEquals("許可：Bash npm test", text("permission.answer", "[allow] Bash npm test"))
        assertEquals("今後も許可：Edit", text("permission.answer", "[always] Edit"))
        assertEquals("拒否：Bash rm -rf build", text("permission.answer", "[deny] Bash rm -rf build"))
        assertEquals("質問に回答：Color → Blue", text("permission.answer", "[answer] Color → Blue"))
        assertEquals("計画を承認：設定の画面を分ける", text("permission.answer", "[approve] 設定の画面を分ける"))
        assertEquals("計画の修正を依頼：テストを先に書いて", text("permission.answer", "[revise] テストを先に書いて"))
        assertEquals("許可", text("permission.answer", "[allow]"))
        assertEquals("権限の確認に回答", text("permission.answer", "Bash npm test"))
    }

    @Test
    fun 答えずに断った質問と計画は_止めたと書く() {
        assertEquals("質問に答えずに止めた", text("permission.answer", "[deny] AskUserQuestion"))
        assertEquals("計画を承認せずに止めた：設定の画面を分ける", text("permission.answer", "[deny] ExitPlanMode 設定の画面を分ける"))
        assertEquals("拒否：AskUserQuestion2", text("permission.answer", "[deny] AskUserQuestion2"), "英数字が続くものは別の名前")
        // JavaScript の \b は ASCII の英数字と _ の境目なので、かなの前でも境目になる。
        assertEquals("計画を承認せずに止めた：の計画", text("permission.answer", "[deny] ExitPlanModeの計画"))
    }

    @Test
    fun 指示は_札を外した文_文が無ければ送ったファイルの数() {
        assertEquals("テストを足して", text("session.input", "テストを足して [model: opus] [effort: high] [ultracode: on]"))
        assertEquals("急いで直して", text("session.input", "急いで直して [fast: on]"))
        assertEquals("この画面を見て", text("session.input", "この画面を見て [file: a.png] [via: Notes]"))
        assertEquals("ファイルを 2 件送った", text("session.input", "[file: a.png] [file: b.txt]"))
        assertEquals("指示を送った", text("session.input", "[model: opus]"))
        assertEquals("指示を送った", text("session.input"))
    }

    @Test
    fun 頼んだ端末は外す() {
        assertEquals("テストを足して", text("session.input", "テストを足して (by iPhone)"))
        assertEquals("許可：Bash npm test", text("permission.answer", "[allow] Bash npm test (by e2e-browser) "))
        assertEquals("プラグインを有効にした：Notes", text("plugin.enable", "Notes [on] (by iPhone)"))
        assertEquals("名前を変えた", text("session.rename", "(by iPhone)"))
    }

    @Test
    fun 正規表現は_JavaScriptと同じ意味() {
        // \s は全角の空白と U+FEFF にも当たる。
        assertEquals("プラグインを有効にした：Notes", text("plugin.enable", "Notes　[on]"))
        assertEquals("テストを足して", text("session.input", "﻿テストを足して　[model: opus]"))
        // $ は文字列の終わりだけで、終わりの改行の前には当たらない。
        assertEquals("プラグインを外した：Notes [link]\n", text("plugin.remove", "Notes [link]\n"))
        assertEquals("権限の確認に回答", text("permission.answer", "[allow] Bash npm test\n"))
        // . は U+0085 にも当たる。
        assertEquals("プラグインの設定を変更：Notes：保存先", text("plugin.setting", "Notes：保存先 = a\u0085b"))
    }

    @Test
    fun 操作の種類だけを_最後の6件_新しい順に() {
        val inputs = (1..8).map { op("session.input", "指示 $it", at = now - (9 - it) * minute) }
        val others = listOf(
            MachineHookEvent(sessionId = Ids.IDLE, event = "Stop", at = now - 30_000, machine = MAC_STUDIO),
            op("unknown", "知らない操作", at = now - 20_000),
        )
        val got = lines(*(inputs + others).sortedBy { it.at }.toTypedArray())
        assertEquals(listOf("指示 8", "指示 7", "指示 6", "指示 5", "指示 4", "指示 3"), got.map { it.text })
        assertEquals(listOf("1 分前", "2 分前", "3 分前", "4 分前", "5 分前", "6 分前"), got.map { it.time })
        assertEquals("${now - minute}-0", got.first().key)
        assertEquals("${now - 6 * minute}-5", got.last().key)
        assertEquals("Gasho:session.input", got.first().event)
        assertEquals(emptyList<OperationLine>(), lines())
    }

    @Test
    fun 場所は_セッション_working_server_終了したセッション_プラグインのどれか() {
        val live = lines(op("session.input", "テストを足して", sessionId = Ids.BUSY)).single()
        assertEquals("#42 ログイン画面のエラー表示", live.where)
        assertEquals(Route.Session(MAC_STUDIO, Ids.BUSY), live.open)

        val launch = lines(op("session.launch", "/Users/me/work/gasho-app")).single()
        assertEquals("mac-studio", launch.where, "起動したセッションはまだ分からない")
        assertNull(launch.open)

        val removed = lines(op("session.remove", "古い作業", sessionId = "dead0000-0000-4000-8000-000000000000")).single()
        assertEquals("mac-studio", removed.where, "削除したセッションはもう無い")
        assertNull(removed.open)

        val ended = lines(op("session.input", "テストを足して", sessionId = "dead0000-0000-4000-8000-000000000000")).single()
        assertEquals("終了したセッション", ended.where)
        assertNull(ended.open)

        val plugin = lines(op("plugin.enable", "Notes [on]", machine = "hub")).single()
        assertEquals("プラグイン", plugin.where, "working server の無いプラグインの操作")
        assertEquals("", lines(op("folder.create", "/Users/me/work/new-app", machine = "gone")).single().where)
    }

    @Test
    fun 画面の操作は_Beta_機能_senju_が_Off_なら出さない() {
        val ops = arrayOf(op("session.input", "画面を見て", sessionId = Ids.BUSY, at = now - 3 * minute), screen("screenshot", "モックの Senju: 撮る → 済み", 2))
        assertEquals(listOf("画面を見て"), lines(*ops).map { it.text })
        assertEquals(listOf("モックの Senju: 撮る → 済み", "画面を見て"), screenLines(*ops).map { it.text })
    }

    @Test
    fun 画面の操作が_1_回だけなら_まとめずに要約をそのまま() {
        val got = screenLines(screen("click", "モックの Senju: 押す (120, 340) → 済み", 2)).single()
        assertEquals("Gasho:screen.click", got.event)
        assertEquals("モックの Senju: 押す (120, 340) → 済み", got.text)
        assertEquals("#42 ログイン画面のエラー表示", got.where)
        assertEquals("2 分前", got.time)
        assertEquals(Route.Session(MAC_STUDIO, Ids.BUSY), got.open)
        assertEquals(emptyList<OperationLine>(), got.steps)
        assertEquals("モックの Senju: 撮る → 断られた（止まっている） (by iPhone)", text("screen.screenshot", "モックの Senju: 撮る → 断られた（止まっている） (by iPhone)"), "summary は手を加えない")
    }

    @Test
    fun 続けて呼んだ画面の操作は_1_行にまとめる() {
        val got = screenLines(
            screen("screenshot", "モックの Senju: 撮る → 済み", 5),
            screen("click", "モックの Senju: 押す (120, 340) → 済み", 4),
            screen("type_text", "モックの Senju: 打つ「こんにちは」 → 済み", 3),
        ).single()
        assertEquals(SCREEN_GROUP, got.event)
        assertEquals("画面の操作 3 回・モックの Senju", got.text)
        assertEquals("#42 ログイン画面のエラー表示", got.where)
        assertEquals("3 分前", got.time, "時刻は、いちばん新しい 1 回のもの")
        assertEquals(Route.Session(MAC_STUDIO, Ids.BUSY), got.open)
        assertEquals("screen-$MAC_STUDIO-${Ids.BUSY}-${now - 5 * minute}", got.key, "新しい呼び出しが来ても変わらないように、いちばん古い 1 回で")
        assertEquals(
            listOf("モックの Senju: 打つ「こんにちは」 → 済み", "モックの Senju: 押す (120, 340) → 済み", "モックの Senju: 撮る → 済み"),
            got.steps.map { it.text },
            "中は新しい順",
        )
        assertEquals(listOf("Gasho:screen.type_text", "Gasho:screen.click", "Gasho:screen.screenshot"), got.steps.map { it.event })
        assertEquals(listOf("3 分前", "4 分前", "5 分前"), got.steps.map { it.time })
        assertEquals(List(3) { Route.Session(MAC_STUDIO, Ids.BUSY) }, got.steps.map { it.open }, "1 回ずつも押すとセッションを開く")
        assertEquals(3, got.steps.map { it.key }.toSet().size)
    }

    @Test
    fun ほかのセッションの記録や_画面の操作でない記録がはさまったら切る() {
        val got = screenLines(
            screen("screenshot", "DELL-PC: 撮る → 済み", 9),
            screen("click", "DELL-PC: 押す (10, 20) → 済み", 8),
            op("session.input", "続けて", sessionId = Ids.BUSY, at = now - 7 * minute),
            screen("screenshot", "DELL-PC: 撮る → 済み", 6),
            screen("screenshot", "Mac mini: 撮る → 済み", 5, sessionId = Ids.WAITING),
            screen("zoom", "DELL-PC: 寄る → 済み", 4),
            // 「最近の操作」に出ない記録では切らない。
            MachineHookEvent(sessionId = Ids.BUSY, event = "Stop", at = now - 3 * minute + 1, machine = MAC_STUDIO),
            op("unknown", "知らない操作", sessionId = Ids.BUSY, at = now - 3 * minute + 2),
            screen("scroll", "DELL-PC: 回す ↓ 3 → 済み", 2),
        )
        assertEquals(
            listOf("画面の操作 2 回・DELL-PC", "Mac mini: 撮る → 済み", "DELL-PC: 撮る → 済み", "続けて", "画面の操作 2 回・DELL-PC"),
            got.map { it.text },
        )
        assertEquals(listOf(2, 0, 0, 0, 2), got.map { it.steps.size })
        assertEquals("README を英語でも書く", got[1].where)
    }

    @Test
    fun まとめた行の端末の名前() {
        assertEquals(
            "画面の操作 3 回・Mac mini ほか",
            screenLines(
                screen("screenshot", "DELL-PC: 撮る → 済み", 4),
                screen("devices", "端末の一覧", 3),
                screen("screenshot", "Mac mini: 撮る → 済み", 2),
            ).single().text,
            "いちばん新しい 1 回の名前と「ほか」",
        )
        assertEquals(
            "画面の操作 3 回・DELL-PC",
            screenLines(
                screen("screenshot", "DELL-PC: 撮る → 済み", 4),
                screen("click", "DELL-PC: 押す (1, 2) → 済み", 3),
                screen("wait", "待つ 5 秒", 2),
            ).single().text,
            "名前の無い回（待つ）が新しくても、名前のある回から取る",
        )
        assertEquals(
            "画面の操作 2 回",
            screenLines(screen("devices", "端末の一覧", 3), screen("wait", "待つ 5 秒", 2)).single().text,
            "名前のある回が無ければ、回数だけ",
        )
        assertEquals("モックの Senju", screenDevice(screen("type_text", "モックの Senju: 打つ「a: b」 → 済み", 1)), "最初の「: 」の前")
        assertNull(screenDevice(screen("wait", "待つ 5 秒", 1)))
    }

    @Test
    fun まとめた行も_6_行のうちの_1_行と数える() {
        val inputs = (1..6).map { op("session.input", "指示 $it", sessionId = Ids.BUSY, at = now - (40 - it) * minute) }
        val screens = (1..30).map { screen(if (it % 2 == 0) "click" else "screenshot", "DELL-PC: 操作 $it → 済み", 30L - it) }
        val got = screenLines(*(inputs + screens).toTypedArray())
        assertEquals(OPERATIONS_SHOWN, got.size)
        assertEquals("画面の操作 30 回・DELL-PC", got.first().text)
        assertEquals(30, got.first().steps.size, "数で切り捨てない")
        assertEquals(listOf("指示 6", "指示 5", "指示 4", "指示 3", "指示 2"), got.drop(1).map { it.text })
    }
}
