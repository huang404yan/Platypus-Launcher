package io.github.huang404yan.platypus.core.platform.process

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.process.DEFAULT_CAPTURE_BYTES
import io.github.huang404yan.platypus.core.contract.process.DEFAULT_KILL_GRACE_MILLIS
import io.github.huang404yan.platypus.core.contract.process.ProcessHost
import io.github.huang404yan.platypus.core.contract.process.ProcessOutput
import io.github.huang404yan.platypus.core.contract.process.ProcessRequest
import io.github.huang404yan.platypus.core.contract.process.RunningProcess
import io.github.huang404yan.platypus.core.contract.process.STAGE_RUN_PROCESS
import io.github.huang404yan.platypus.core.contract.process.STAGE_START_PROCESS
import io.github.huang404yan.platypus.core.engine.launch.LogLineReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 用 [ProcessBuilder] 实现的 [ProcessHost]。
 *
 * 这是 [ProcessHost] 的第一个、也是到目前为止唯一的实现。语义全部照抄
 * `core/install/InstallerProcess.kt`（那份已经用了一个版本、踩过坑），只是从六处收成一处，
 * 并且把「起了就不等」的那种用法也纳进来。
 *
 * 四件刻意保留的行为，每一条都对应一个踩过的坑：
 * - **杀进程要连派生进程一起杀**。`cmd /c start.bat` 里的 java 是 cmd 的子进程，
 *   只杀 cmd 的话 java 继续占着端口，用户看到「实例删不掉」。
 * - **取消要先挂到 Job 上**。协程被取消时主循环可能正卡在 `waitFor` 里，
 *   靠循环里的 `ensureActive()` 检查太晚 —— 进程会一直跑到自己退出。
 * - **读输出的协程要在主循环之后 join**。反过来会死等一个还没 EOF 的管道：
 *   进程已退出、管道缓冲区却还没排空。
 * - **超时按墙钟判断**，不看「有没有读到新行」。安装器几十分钟不打印一行是常态。
 */
class JvmProcess(private val killGraceMillis: Long = DEFAULT_KILL_GRACE_MILLIS) : ProcessHost {

    override suspend fun run(request: ProcessRequest, onLine: (String) -> Unit): Outcome<Int> {
        if (request.command.isEmpty()) return noCommand()
        return withContext(Dispatchers.IO) {
            coroutineScope {
                val process = when (val started = open(request)) {
                    is Outcome.Ok -> started.value
                    is Outcome.Failed -> return@coroutineScope started
                    Outcome.Cancelled -> return@coroutineScope Outcome.Cancelled
                }
                watchToEnd(process, request, onLine)
            }
        }
    }

    override suspend fun capture(request: ProcessRequest, maxBytes: Long): Outcome<ProcessOutput> {
        if (request.command.isEmpty()) return noCommand()
        return withContext(Dispatchers.IO) {
            coroutineScope {
                val process = when (val started = open(request)) {
                    is Outcome.Ok -> started.value
                    is Outcome.Failed -> return@coroutineScope started
                    Outcome.Cancelled -> return@coroutineScope Outcome.Cancelled
                }
                val text = StringBuilder()
                var kept = 0L
                var truncated = false
                val exit = when (val finished = watchToEnd(process, request) { line ->
                    if (truncated) return@watchToEnd
                    val room = maxBytes - kept
                    if (room <= 0L) {
                        truncated = true
                        return@watchToEnd
                    }
                    val piece = if (line.length > room) line.substring(0, room.toInt()) else line
                    if (piece.length < line.length) truncated = true
                    if (text.isNotEmpty()) {
                        text.append('\n')
                        kept += 1L
                    }
                    text.append(piece)
                    kept += piece.length.toLong()
                }) {
                    is Outcome.Ok -> finished.value
                    is Outcome.Failed -> return@coroutineScope finished
                    Outcome.Cancelled -> return@coroutineScope Outcome.Cancelled
                }
                Outcome.Ok(ProcessOutput(exitCode = exit, text = text.toString(), truncated = truncated))
            }
        }
    }

    override suspend fun start(request: ProcessRequest): Outcome<RunningProcess> {
        if (request.command.isEmpty()) return noCommand()
        return withContext(Dispatchers.IO) {
            when (val started = open(request)) {
                is Outcome.Ok -> Outcome.Ok(JvmRunningProcess(started.value, killGraceMillis))
                is Outcome.Failed -> started
                Outcome.Cancelled -> Outcome.Cancelled
            }
        }
    }

    private fun noCommand(): Outcome<Nothing> = Outcome.Failed(
        FailureReason(stage = STAGE_START_PROCESS, message = "没有可执行的命令"),
    )

    /**
     * 起进程。[request.discardOutput] 决定接不接管道 —— 接了不读会让子进程收到 EPIPE。
     *
     * 这里的异常分成两类：【配置错了】与【环境不允许】。前者（工作目录不存在、命令是空的）
     * 报得具体一点，后者（没权限、可执行文件不对）把系统原话带上。
     */
    private fun open(request: ProcessRequest): Outcome<Process> {
        val builder = ProcessBuilder(request.command)
        // 环境必须在 start() 之前改好：builder.environment() 交出去的是子进程那一张表，
        // 改了父进程的 System.getenv() 是改不动的（它是只读视图）。
        // 顺序固定：先删要清的，再放要设的 —— 同一个名字两处都出现时以「明确要设」为准。
        val env = builder.environment()
        for (name in request.clearedEnvironment) env.remove(name)
        if (request.environment.isNotEmpty()) env.putAll(request.environment)
        if (request.workingDir.isNotBlank()) {
            val dir = File(request.workingDir)
            if (!dir.isDirectory) {
                return Outcome.Failed(
                    FailureReason(
                        stage = STAGE_START_PROCESS,
                        message = "工作目录不存在：" + dir.absolutePath,
                        hint = "这个目录可能被删了，或者换了位置。",
                    ),
                )
            }
            builder.directory(dir)
        }
        if (request.mergeErrorStream) builder.redirectErrorStream(true)
        if (request.discardOutput) builder.redirectOutput(ProcessBuilder.Redirect.DISCARD)
        val process = try {
            builder.start()
        } catch (e: IOException) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_START_PROCESS,
                    message = "起不来：" + (e.message ?: e.javaClass.simpleName),
                    cause = e,
                    hint = "确认这个文件还在、有执行权限；被杀毒软件拦下也会是这样。",
                ),
            )
        }
        if (request.closeStdin) runCatching { process.outputStream.close() }
        return Outcome.Ok(process)
    }

    /**
     * 等进程跑到结束，把每一行交给 [onLine]（[ProcessRequest.discardOutput] 时不读）。
     *
     * 取消由挂在 Job 上的 [killTree] 负责：`waitFor` 期间协程被取消，主循环要等轮询过去才发现，
     * 那段时间进程一直在跑。
     */
    private suspend fun watchToEnd(
        process: Process,
        request: ProcessRequest,
        onLine: (String) -> Unit,
    ): Outcome<Int> = coroutineScope {
        val guard = currentCoroutineContext().job.invokeOnCompletion { cause ->
            if (cause != null) killTree(process)
        }
        val pump: Job = if (request.discardOutput) {
            Job().also { it.complete() }
        } else {
            launch(Dispatchers.IO) {
                LogLineReader(process.inputStream).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isNotEmpty()) onLine(line)
                    }
                }
            }
        }
        try {
            val deadline = if (request.timeoutMillis > 0L) {
                System.currentTimeMillis() + request.timeoutMillis
            } else {
                Long.MAX_VALUE
            }
            while (true) {
                if (process.waitFor(POLL_MILLIS, TimeUnit.MILLISECONDS)) break
                currentCoroutineContext().ensureActive()
                if (System.currentTimeMillis() > deadline) {
                    killTree(process)
                    return@coroutineScope Outcome.Failed(
                        FailureReason(
                            stage = STAGE_RUN_PROCESS,
                            message = "超过 " + describeTimeout(request.timeoutMillis) + "没跑完，已强制结束。",
                            hint = "先确认它是不是在等一个界面上的确认，或者干脆换个网络再试。",
                        ),
                    )
                }
            }
            val exit = process.exitValue()
            pump.join()
            currentCoroutineContext().ensureActive()
            Outcome.Ok(exit)
        } finally {
            guard.dispose()
            if (process.isAlive) killTree(process)
            pump.cancel()
        }
    }

    private companion object {
        const val POLL_MILLIS = 100L

        fun describeTimeout(millis: Long): String {
            val seconds = millis / 1000L
            return if (seconds >= 60L) {
                (seconds / 60L).toString() + " 分钟"
            } else {
                seconds.coerceAtLeast(1L).toString() + " 秒"
            }
        }
    }
}

/**
 * [JvmProcess.start] 给出的句柄。
 *
 * 与 [watchToEnd] 的两处关键差别：①不等它结束 ②读输出是拉模式（[nextLine]），
 * 由调用方决定什么时候读、读到哪一行停 —— 服务端控制台就是一边读一边等用户敲命令。
 */
private class JvmRunningProcess(
    private val process: Process,
    private val killGraceMillis: Long,
) : RunningProcess {

    override val pid: Long = process.pid()

    private val reader: LogLineReader? = if (process.isAlive) {
        runCatching { LogLineReader(process.inputStream) }.getOrNull()
    } else {
        null
    }

    override suspend fun nextLine(): String? = withContext(Dispatchers.IO) {
        val source = reader ?: return@withContext null
        source.readLine()
    }

    override fun write(text: String): Boolean = runCatching {
        process.outputStream.write(text.toByteArray(Charsets.UTF_8))
        process.outputStream.flush()
        true
    }.getOrDefault(false)

    override fun closeInput() {
        runCatching { process.outputStream.close() }
    }

    override fun isAlive(): Boolean = process.isAlive

    override suspend fun awaitExit(): Int = withContext(Dispatchers.IO) {
        process.waitFor()
    }

    override fun requestStop() {
        if (!process.isAlive) return
        runCatching { process.destroy() }
    }

    override fun kill(graceMillis: Long) {
        if (!process.isAlive) return
        killTree(process, graceMillis)
    }
}

private fun killTree(process: Process, graceMillis: Long = DEFAULT_KILL_GRACE_MILLIS) {
    runCatching { process.descendants().forEach { it.destroyForcibly() } }
    runCatching { process.destroyForcibly() }
    runCatching { process.waitFor(graceMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS) }
}

