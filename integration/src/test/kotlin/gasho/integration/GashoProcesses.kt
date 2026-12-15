// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.integration

import gasho.core.client.GashoServer
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * 公開済みの gasho-hub と gasho-daemon を、このテストだけのフォルダー（`integration/build/g/` の下）と、空いたポートで起動する
 * （Gasho.Web の `e2e/harness/hub.ts` と同じ手順）。HOME と XDG のフォルダーもこのテストのものにし、シェルの `GASHO_*`・`CLAUDE*` は
 * 渡さないので、手元の常用の Gasho（7740・7741）と Claude Code には触らない。gh・npm・claude は、決まった答えだけを返す偽物にする。
 */
class GashoProcesses private constructor(private val root: File) : AutoCloseable {
    private val home = root.resolve("home")
    private val bin = root.resolve("bin")
    private val processes = mutableListOf<Running>()
    private var daemons = 0
    private lateinit var hubEnv: Map<String, String>

    lateinit var server: GashoServer
        private set

    /** 起動したものと、その出力を書いたファイル。 */
    private class Running(val name: String, val process: Process, val log: File)

    private fun start() {
        home.mkdirs()
        writeFakes()
        val web = root.resolve("web").apply { mkdirs() }
        web.resolve("index.html").writeText("<!doctype html><title>Gasho</title>\n")
        val hub = root.resolve("hub").apply { mkdirs() }
        val port = freePort()
        hubEnv = isolatedEnv(
            "GASHO_HUB_ENV" to "off",
            "GASHO_HUB_HOST" to "127.0.0.1",
            "GASHO_HUB_PORT" to port.toString(),
            "GASHO_DB" to hub.resolve("hub.db").path,
            "GASHO_PLUGINS_DIR" to hub.resolve("plugins").path,
            "GASHO_PLUGIN_CACHE" to hub.resolve("plugin-cache").path,
            "GASHO_WEB_DIST" to web.path,
            "GASHO_GH_BIN" to bin.resolve("gh").path,
            "GASHO_NPM_BIN" to bin.resolve("npm").path,
        )
        val running = launch("gasho-hub", cli("hub"), listOf("start"), hubEnv)
        waitForLog(running, "listening on ", START)
        server = GashoServer.parse("http://127.0.0.1:$port")!!
    }

    /** `gasho-hub pair` で、登録のコードを作る。 */
    fun pairingCode(): String {
        val out = runToEnd("gasho-hub pair", cli("hub"), listOf("pair"), hubEnv)
        return Regex("""registration code: (\S+)""").find(out)?.groupValues?.get(1) ?: error("gasho-hub pair がコードを出しませんでした:\n$out")
    }

    /** working server を登録し、gasho-daemon を、Gasho サーバーにつながるまで動かす。 */
    fun startDaemon(name: String) {
        // Claude Code が作るフォルダー。gasho-daemon が見張る。
        home.resolve(".claude/sessions").mkdirs()
        val state = root.resolve("d${++daemons}")
        val env = isolatedEnv(
            "GASHO_DAEMON_CONFIG" to state.resolve("daemon.json").path,
            "GASHO_HOOK_PORT" to freePort().toString(),
            "GASHO_CLAUDE_BIN" to bin.resolve("claude").path,
            "GASHO_GH_BIN" to bin.resolve("gh").path,
            "GASHO_CLAUDE_DIR" to home.resolve(".claude").path,
            "GASHO_POLL_MS" to "1000",
            // gasho-daemon は、持っていないセッションの添付を消すので、このテストのものにする。
            "XDG_DATA_HOME" to state.resolve("data").path,
            "XDG_CACHE_HOME" to state.resolve("cache").path,
        )
        runToEnd("gasho-daemon register", cli("daemon"), listOf("register", "--server", server.toString(), "--code", pairingCode(), "--name", name), env)
        val running = launch("gasho-daemon $name", cli("daemon"), listOf("run"), env)
        waitForLog(running, "hub: connected to", START)
    }

    /** 起動したものが出したもの（テストが落ちたときに出す）。 */
    fun logs(): String = processes.joinToString("\n\n") { "===== ${it.name}\n${it.log.readText()}" }

    override fun close() {
        for (running in processes.reversed()) {
            val process = running.process
            process.descendants().forEach { it.destroy() }
            process.destroy()
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.descendants().forEach { it.destroyForcibly() }
                process.destroyForcibly().waitFor()
            }
        }
        root.deleteRecursively()
    }

    private fun cli(app: String): String {
        val cli = System.getProperty("gasho.integration.$app") ?: error("gasho.integration.$app がありません。./gradlew :integration:test -Pgasho.integration=true で流してください。")
        check(File(cli).exists()) { "$cli がありません。./gradlew :integration:installGasho で入れてください。" }
        return cli
    }

    private fun command(cli: String, args: List<String>): List<String> = listOf("node", "--disable-warning=ExperimentalWarning", cli) + args

    private fun launch(name: String, cli: String, args: List<String>, env: Map<String, String>): Running {
        val log = root.resolve("${name.replace(' ', '-')}.log")
        val builder = ProcessBuilder(command(cli, args)).directory(root).redirectErrorStream(true).redirectOutput(log)
        builder.environment().apply {
            clear()
            putAll(env)
        }
        return Running(name, builder.start(), log).also { processes += it }
    }

    private fun runToEnd(name: String, cli: String, args: List<String>, env: Map<String, String>): String {
        val running = launch(name, cli, args, env)
        check(running.process.waitFor(START.inWholeSeconds, TimeUnit.SECONDS)) { "$name が終わりませんでした:\n${running.log.readText()}" }
        processes -= running
        val out = running.log.readText()
        check(running.process.exitValue() == 0) { "$name が失敗しました（${running.process.exitValue()}）:\n$out" }
        return out
    }

    private fun waitForLog(running: Running, text: String, timeout: Duration) {
        val end = System.nanoTime() + timeout.inWholeNanoseconds
        while (System.nanoTime() < end) {
            if (running.log.readText().contains(text)) return
            check(running.process.isAlive) { "${running.name} が「$text」を出す前に終わりました:\n${running.log.readText()}" }
            Thread.sleep(100)
        }
        error("${running.name} が ${timeout} のうちに「$text」を出しませんでした:\n${running.log.readText()}")
    }

    /** シェルの環境から `GASHO_*`・`CLAUDE*`・XDG を除き、HOME と XDG をこのテストのフォルダーにする（E2E の `isolatedEnv`）。 */
    private fun isolatedEnv(vararg more: Pair<String, String>): Map<String, String> {
        val xdg = setOf("XDG_CONFIG_HOME", "XDG_DATA_HOME", "XDG_CACHE_HOME", "XDG_STATE_HOME")
        val env = System.getenv().filterKeys { !it.startsWith("GASHO_") && !it.startsWith("CLAUDE") && it !in xdg }
        return env + mapOf(
            "HOME" to home.path,
            "XDG_CONFIG_HOME" to home.resolve(".config").path,
            "XDG_DATA_HOME" to home.resolve(".local/share").path,
            "XDG_CACHE_HOME" to home.resolve(".cache").path,
            "XDG_STATE_HOME" to home.resolve(".local/state").path,
        ) + more
    }

    /** gh・npm・claude の偽物。このテストが要る呼び出しだけに答え、ほかは失敗する（E2E の `e2e/harness/bin`）。 */
    private fun writeFakes() {
        bin.mkdirs()
        val hubVersion = System.getProperty("gasho.integration.hub.version")
        val daemonVersion = System.getProperty("gasho.integration.daemon.version")
        fake(
            "claude",
            """
            if [ "$1" = "agents" ] && [ "$2" = "--json" ]; then echo '[]'; exit 0; fi
            """,
        )
        // プラグインのカタログ（gasho-hub の catalog.ts）。空にする。
        fake(
            "gh",
            """
            if [ "$1 $2 $3" = "release download catalog" ]; then
              while [ $# -gt 0 ]; do
                if [ "$1" = "--output" ]; then printf '%s' '{"plugins":[]}' > "$2"; exit 0; fi
                shift
              done
            fi
            """,
        )
        // 公開された最新の版（gasho-hub の latest.ts）。起動した版を最新にする。
        fake(
            "npm",
            """
            if [ "$1" = "view" ] && [ "$3" = "version" ]; then
              case "$2" in
                @4rtofl/gasho-hub) echo '"$hubVersion"'; exit 0 ;;
                @4rtofl/gasho-daemon) echo '"$daemonVersion"'; exit 0 ;;
              esac
            fi
            """,
        )
    }

    private fun fake(name: String, answers: String) {
        val file = bin.resolve(name)
        file.writeText("#!/bin/sh\n" + answers.trimIndent() + "\necho \"fake $name: no answer for: $*\" >&2\nexit 1\n")
        file.setExecutable(true)
    }

    companion object {
        /** 長めにする。テストを流すマシンが忙しいかもしれない。 */
        val START: Duration = 60.seconds

        /** 常用の Gasho のポート。空いたポートを探すときに選ばない。 */
        private val KEPT = setOf(7740, 7741)

        fun start(): GashoProcesses {
            val base = File(System.getProperty("gasho.integration.tmp") ?: error("gasho.integration.tmp がありません")).apply { mkdirs() }
            // 短くする。gasho-daemon のソケットの道は 104 バイトまで。
            val root = Files.createTempDirectory(base.toPath(), "").toFile()
            val gasho = GashoProcesses(root)
            try {
                gasho.start()
            } catch (e: Throwable) {
                System.err.println(gasho.logs())
                gasho.close()
                throw e
            }
            return gasho
        }

        private fun freePort(): Int {
            while (true) {
                val port = ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { it.localPort }
                if (port !in KEPT) return port
            }
        }
    }
}
