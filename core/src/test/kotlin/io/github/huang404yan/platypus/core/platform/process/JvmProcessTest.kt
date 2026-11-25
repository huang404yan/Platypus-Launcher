package io.github.huang404yan.platypus.core.platform.process

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.process.ProcessOutput
import io.github.huang404yan.platypus.core.contract.process.ProcessRequest
import io.github.huang404yan.platypus.core.contract.process.RunningProcess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * 进程这一层。盯的是六件真实发生过的事（前四件照 InstallerProcessTest，后两件是新收进来的用法）：
 * 1. 退出码原样返回，输出按行交付 —— 不能把一堆字节糊成一坨给界面；
 * 2. 不出声的进程超时照样要生效（安装器几十秒不打印一行是常态）；
 * 3. 取消要真杀进程，而且以取消的形式抛出，不能变成一句「失败」；
 * 4. 起不来要说是哪个目录/哪个命令，别只报一句 IOException；
 * 5. [ProcessHost.capture] 要能截断，不能把几 MB 输出全塞进内存；
 * 6. [ProcessRequest.discardOutput] 那条路不能接管道 —— 陶瓦的 Rust 守护进程收到 EPIPE 会 panic。
 */
class JvmProcessTest {

    private val process = JvmProcess()

    private fun tempDir(name: String): File =
        Files.createTempDirectory("platypus-process-" + name).toFile().also { it.deleteOnExit() }

    private val windows: Boolean
        get() = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)

    private fun echo(text: String): List<String> = if (windows) {
        listOf("cmd", "/c", "echo", text)
    } else {
        listOf("/bin/sh", "-c", "echo " + text)
    }

    private fun exitWith(code: Int): List<String> = if (windows) {
        listOf("cmd", "/c", "exit", code.toString())
    } else {
        listOf("/bin/sh", "-c", "exit " + code)
    }

    /** 至少跑半分钟、一个字节都不输出。 */
    private fun silentSlow(): List<String> = if (windows) {
        listOf("powershell", "-NoProfile", "-NonInteractive", "-Command", "Start-Sleep -Seconds 30")
    } else {
        listOf("/bin/sh", "-c", "sleep 30")
    }

    /** 输出远比管道缓冲大的命令：丢输出那条路如果接了管道，这里会卡死或让子进程报 EPIPE。 */
    private fun loud(): List<String> = if (windows) {
        listOf(
            "cmd", "/c",
            "for /l %i in (1,1,20000) do @echo 0123456789012345678901234567890123456789",
        )
    } else {
        // $ 要转义：Kotlin 字符串模板会把 $i 当成插值。
        listOf("/bin/sh", "-c", "i=0; while [ \$i -lt 20000 ]; do echo 0123456789012345678901234567890123456789; i=\$((i+1)); done")
    }

    private fun <T> ok(outcome: Outcome<T>): T = when (outcome) {
        is Outcome.Ok -> outcome.value
        is Outcome.Failed -> fail("本来该成功，却失败了：" + outcome.reason.stage + "：" + outcome.reason.message)
        Outcome.Cancelled -> fail("被取消了，不是预期的结果")
    }

    private fun <T> failed(outcome: Outcome<T>): String = when (outcome) {
        is Outcome.Ok -> fail("本来该失败，却成功了：" + outcome.value)
        is Outcome.Failed -> outcome.reason.message
        Outcome.Cancelled -> fail("被取消了，不是「失败」")
    }

    @Test
    fun `跑完把退出码返回，输出按行交付`() = runBlocking<Unit> {
        val lines = mutableListOf<String>()
        val exit = ok(process.run(ProcessRequest(echo("hello"), timeoutMillis = 60_000L)) { lines += it })
        assertEquals(0, exit)
        assertTrue(lines.any { it.contains("hello") }, "输出要往界面上推，实际：" + lines)
    }

    @Test
    fun `退出码非零也原样返回，不当失败`() = runBlocking<Unit> {
        // 退出码怎么解释是调用方的事：Forge 的 0 与非 0 对应「装好了」与「看日志」。
        assertEquals(3, ok(process.run(ProcessRequest(exitWith(3), timeoutMillis = 60_000L))))
    }

    @Test
    fun `工作目录不存在时说是哪个目录`() = runBlocking<Unit> {
        val missing = File(tempDir("missing"), "not-there")
        val message = failed(process.run(ProcessRequest(echo("hi"), workingDir = missing.absolutePath)))
        assertTrue(message.contains("工作目录不存在"), "报错要说清是哪一类问题，实际：" + message)
        assertTrue(message.contains(missing.absolutePath), "报错要带路径，实际：" + message)
    }

    @Test
    fun `命令是空的时候不去起进程`() = runBlocking<Unit> {
        assertTrue(failed(process.run(ProcessRequest(emptyList()))).contains("没有可执行的命令"))
        assertTrue(failed(process.capture(ProcessRequest(emptyList()))).contains("没有可执行的命令"))
        assertTrue(failed(process.start(ProcessRequest(emptyList()))).contains("没有可执行的命令"))
    }

    @Test
    fun `可执行文件不存在时说声起不来`() = runBlocking<Unit> {
        val command = listOf(File(tempDir("nofile"), "definitely-not-here.exe").absolutePath)
        val message = failed(process.capture(ProcessRequest(command)))
        assertTrue(message.contains("起不来"), "实际：" + message)
    }

    @Test
    fun `不出声的进程也会在超时后被杀掉`() = runBlocking<Unit> {
        val started = System.currentTimeMillis()
        val message = failed(process.run(ProcessRequest(silentSlow(), timeoutMillis = 1_200L)))
        val elapsed = System.currentTimeMillis() - started
        assertTrue(message.contains("没跑完"), "报错要说明是超时，实际：" + message)
        assertTrue(elapsed < 20_000L, "超时判定要及时生效，实际等了 " + elapsed + " 毫秒")
    }

    @Test
    fun `取消时抛出取消而不是失败`() = runBlocking<Unit> {
        var thrown: Throwable? = null
        val job = launch(Dispatchers.Default) {
            try {
                process.run(ProcessRequest(silentSlow(), timeoutMillis = 600_000L))
            } catch (e: Throwable) {
                thrown = e
            }
        }
        delay(1_000)
        job.cancel()
        job.join()
        assertTrue(job.isCancelled, "取消之后 job 应当处于取消态")
        assertTrue(
            thrown is CancellationException,
            "取消不能被包成 FailureReason，实际：" + thrown,
        )
    }

    @Test
    fun `capture 把输出收成一段文本`() = runBlocking<Unit> {
        val output: ProcessOutput = ok(process.capture(ProcessRequest(echo("captured"))))
        assertEquals(0, output.exitCode)
        assertTrue(output.text.contains("captured"), "实际：" + output.text)
        assertTrue(!output.truncated, "这点输出不该被截断")
    }

    @Test
    fun `capture 到了上限就截断并标记`() = runBlocking<Unit> {
        val output: ProcessOutput = ok(
            process.capture(ProcessRequest(echo("0123456789012345678901234567890123456789")), maxBytes = 10L),
        )
        assertTrue(output.truncated, "超过上限要标记出来，否则调用方以为是完整输出")
        assertTrue(output.text.length <= 10, "实际长度：" + output.text.length)
    }

    @Test
    fun `start 给出能逐行读、能等退出的句柄`() = runBlocking<Unit> {
        val handle: RunningProcess = ok(process.start(ProcessRequest(echo("streamed"))))
        try {
            var line: String? = null
            var guard = 0
            while (guard < 50) {
                val next = handle.nextLine() ?: break
                if (next.contains("streamed")) {
                    line = next
                    break
                }
                guard++
            }
            assertTrue(line != null, "逐行读要能读到进程的输出")
            assertEquals(0, handle.awaitExit())
            assertTrue(!handle.isAlive(), "等到了退出，进程不该还活着")
        } finally {
            handle.kill()
        }
    }

    @Test
    fun `丢输出的那条路不接管道，进程照常结束`() = runBlocking<Unit> {
        // 陶瓦守护进程收到 EPIPE 会 panic 并以 0 退出 —— 那条路上「统一都接管道」是错的。
        val exit = ok(
            process.run(ProcessRequest(loud(), timeoutMillis = 120_000L, discardOutput = true)),
        )
        assertEquals(0, exit)
    }

    @Test
    fun `environment 里的变量子进程能读到`() = runBlocking<Unit> {
        // 这是「启动前要给子进程设点什么」的唯一通路：以前 ProcessRequest 没有这个字段，
        // 想给 java 传一个环境变量只能去改全局的，那会连启动器自己一起改。
        val output = ok(
            process.capture(
                ProcessRequest(
                    echoNamed("PLATYPUS_TEST_MARK"),
                    environment = mapOf("PLATYPUS_TEST_MARK" to "mark-42"),
                ),
            ),
        )
        assertTrue(output.text.contains("mark-42"), "子进程该读到我们设的值，实际：" + output.text)
    }

    @Test
    fun `clearedEnvironment 里的变量子进程读不到`() = runBlocking<Unit> {
        // 用 PATH 是因为它在任何机器上都必然存在，不需要先假设用户设过 JAVA_TOOL_OPTIONS。
        assertTrue(System.getenv("PATH").orEmpty().isNotBlank(), "这条测试要求父进程有 PATH")
        val output = ok(
            process.capture(
                ProcessRequest(echoNamed("PATH"), clearedEnvironment = listOf("PATH")),
            ),
        )
        // 删掉之后 cmd / sh 里的 %PATH% / $PATH 展开不出东西，原样或空串都算「读不到」，
        // 但绝不能出现父进程那个真实值。
        assertTrue(
            !output.text.contains(System.getenv("PATH").orEmpty()),
            "清掉的变量不该还能读到父进程的值，实际：" + output.text.take(200),
        )
    }

    @Test
    fun `同一个名字既要清又要设的时候以设的为准`() = runBlocking<Unit> {
        // 顺序是契约的一部分：先删后放。反过来的话「我明确要它等于这个值」会被悄悄删掉。
        val output = ok(
            process.capture(
                ProcessRequest(
                    echoNamed("PLATYPUS_TEST_BOTH"),
                    environment = mapOf("PLATYPUS_TEST_BOTH" to "kept"),
                    clearedEnvironment = listOf("PLATYPUS_TEST_BOTH"),
                ),
            ),
        )
        assertTrue(output.text.contains("kept"), "实际：" + output.text)
    }

    @Test
    fun `改环境变量不影响启动器自己的进程`() = runBlocking<Unit> {
        // builder.environment() 改的是子进程那一张表。父进程的 System.getenv() 是只读视图，
        // 万一哪个实现去改了它，启动器后面所有别的子进程都会跟着变 —— 那是很难查的那种 bug。
        val before = System.getenv("PLATYPUS_TEST_ISOLATED")
        ok(process.capture(ProcessRequest(echoNamed("PLATYPUS_TEST_ISOLATED"), environment = mapOf("PLATYPUS_TEST_ISOLATED" to "child-only"))))
        assertEquals(before, System.getenv("PLATYPUS_TEST_ISOLATED"))
    }

    /** 让 shell 把某个环境变量的值念出来（不经过 Kotlin 的字符串模板）。 */
    private fun echoNamed(name: String): List<String> = if (windows) {
        listOf("cmd", "/c", "echo", "%" + name + "%")
    } else {
        listOf("/bin/sh", "-c", "printf '%s' \"\$" + name + "\"")
    }

    @Test
    fun `关掉标准输入之后进程能自己退出`() = runBlocking<Unit> {
        val command = if (windows) {
            listOf("cmd", "/c", "more")
        } else {
            listOf("/bin/sh", "-c", "cat")
        }
        val exit = ok(
            process.run(ProcessRequest(command, timeoutMillis = 60_000L, closeStdin = true)),
        )
        assertEquals(0, exit)
    }
}