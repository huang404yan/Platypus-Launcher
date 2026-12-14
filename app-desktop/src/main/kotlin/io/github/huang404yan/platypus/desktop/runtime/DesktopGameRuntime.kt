package io.github.huang404yan.platypus.desktop.runtime

import io.github.huang404yan.platypus.core.Brand
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.process.ProcessHost
import io.github.huang404yan.platypus.core.contract.process.ProcessRequest
import io.github.huang404yan.platypus.core.contract.process.RunningProcess
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.launch.GameEnvironment
import io.github.huang404yan.platypus.core.engine.launch.GameHandle
import io.github.huang404yan.platypus.core.engine.launch.GameLanguage
import io.github.huang404yan.platypus.core.engine.launch.GameOptions
import io.github.huang404yan.platypus.core.engine.launch.GameRuntime
import io.github.huang404yan.platypus.core.engine.launch.LaunchDiagnosis
import io.github.huang404yan.platypus.core.engine.launch.LaunchEvent
import io.github.huang404yan.platypus.core.engine.launch.LaunchPlanner
import io.github.huang404yan.platypus.core.engine.launch.LaunchRequest
import io.github.huang404yan.platypus.core.engine.launch.NativesExtractor
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.platform.process.JvmProcess
import java.io.File
import java.util.Collections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 桌面侧的游戏启动：把版本 json 拼成命令行，起一个 java 进程，把日志逐行喂给调用方。
 *
 * 分工：**「怎么把一次启动翻译成命令行」在 core 的 [LaunchPlanner] 里**——读 json、
 * 合继承链、挑当前平台的库、拼参数、算要解压哪些 natives，全是纯计算，安卓以后能原样复用。
 * 这里只做 core 不许做的那件事：起进程（D5）。
 *
 * 线程模型：launch() 返回时进程已经起来了，读日志在单独的 IO 协程里跑，
 * 退出事件通过 [onEvent] 回调送回 —— 调用方不需要自己轮询。
 */
class DesktopGameRuntime(
    private val launcherName: String = Brand.NAME_EN,
    private val launcherVersion: String = Brand.version,
    /** 起 JVM 用。默认本机实现；换掉只是为了让测试不必真起一个 java。 */
    private val host: ProcessHost = JvmProcess(),
) : GameRuntime {

    /**
     * 日志泵用的作用域。
     *
     * 不需要在 stop() 里取消：进程一结束 stdout 就 EOF，泵自然收敛；
     * 用独立作用域是为了让回调里的异常不牵连调用方的协程。
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override suspend fun launch(
        request: LaunchRequest,
        strings: UiStrings,
        onEvent: (LaunchEvent) -> Unit,
    ): GameHandle = withContext(Dispatchers.IO) {
        onEvent(LaunchEvent.Stage(strings.launchStagePrepare, 0.05f))
        // 版本 json 在哪、继承链怎么合、classpath 里放什么，全由 planner 决定 ——
        // 这一段以前只住在这个类里，安卓要用还得再抄一遍。
        val plan = LaunchPlanner.plan(
            request,
            launcherName = launcherName,
            launcherVersion = launcherVersion,
            strings = strings,
        )
        plan.notes.forEach { onEvent(LaunchEvent.LogLine(it)) }

        onEvent(LaunchEvent.Stage(strings.launchStageClasspath, 0.1f))
        val context = plan.context

        onEvent(LaunchEvent.Stage(strings.launchStageNatives, 0.15f))
        if (plan.nativeArchives.isNotEmpty()) {
            NativesExtractor.extract(plan.nativeArchives, context.nativesDir, strings).warnings
                .forEach { message -> onEvent(LaunchEvent.LogLine(message)) }
        }

        // 语言写在进游戏之前：options.txt 是游戏自己读的，等它起来再改这一局不算数。
        // 设置里「跟随系统」存的是空串，resolve 会把它映射成本机系统语言 —— 所以这里
        // 不能再拿 isNotBlank 挡一道：那样「跟随系统」就成了什么都不做，用户以为没生效。
        val languageDir = plan.layout.gameDir
        when (val written = GameOptions.ensureLang(languageDir, request.gameLanguage)) {
            is GameOptions.LangWrite.Already ->
                onEvent(LaunchEvent.LogLine(strings.launchLangAlready(written.lang)))
            is GameOptions.LangWrite.Written ->
                onEvent(LaunchEvent.LogLine(strings.launchLangWritten(written.lang)))
            // 写失败不拦启动：语言没切成顶多是界面还是旧语言，比不让人进游戏强。
            is GameOptions.LangWrite.Failed ->
                onEvent(
                    LaunchEvent.LogLine(
                        strings.launchLangWriteFailed(written.lang, GameOptions.fileOf(languageDir).text),
                    ),
                )
        }

        val command = plan.command
        onEvent(LaunchEvent.Stage(strings.launchStageStartGame, 0.2f))

        val java = File(request.java.path)
        if (!java.isFile) {
            throw IllegalStateException(strings.launchJavaMissing(request.java.path))
        }

        val arguments = mutableListOf(java.path)
        arguments += command.toArgumentList()

        // 把完整命令行落盘：加载器（Forge 之类）启动失败时，缺的参数就在这一行里，
        // 用户把日志发过来就能复现，不必再让他手工拼。accessToken 必须脱敏。
        LaunchPlanner.dumpCommandLine(plan.layout.gameDir, plan.layout.versionDir.name, arguments, request.session)
            ?.let { file -> onEvent(LaunchEvent.LogLine(strings.launchCommandDumped(file.text))) }

        // 这台机器上到底设了哪几个会干扰 JVM 的变量：只有确实存在才值得在日志里念一遍，
        // 一个都没有的时候打出来只是噪音。念的目的是「用户知道自己设的东西被清了」，
        // 否则同一台机器上「别的启动器带了参数、这里没带」会被当成 bug 查半天。
        val cleared = GameEnvironment.presentIn(System.getenv())
        if (cleared.isNotEmpty()) {
            onEvent(LaunchEvent.LogLine(GameEnvironment.noteFor(cleared, strings)))
        }

        // Minecraft 的日志一半在 stdout 一半在 stderr，合流后逐行回调即可；
        // 关掉 stdin 是因为它不读标准输入，留着只会让子进程在某些环境下卡住。
        // 清环境变量同理：子进程默认继承父进程的全部环境，用户机器上旧的 JAVA_TOOL_OPTIONS
        // 会被 java.exe 读走并加在命令行后面，表现成一句看不懂的 Unrecognized option。
        val started = host.start(
            ProcessRequest(
                command = arguments,
                workingDir = context.gameDir.text,
                mergeErrorStream = true,
                closeStdin = true,
                clearedEnvironment = GameEnvironment.STRIPPED,
            ),
        )
        val process = when (started) {
            is Outcome.Ok -> started.value
            is Outcome.Failed -> throw IllegalStateException(strings.launchProcessStartFailed(started.reason.message))
            Outcome.Cancelled -> throw IllegalStateException(strings.launchProcessCancelled)
        }

        val handle = DesktopGameHandle(process)
        onEvent(LaunchEvent.Started(handle.pid ?: -1L))

        scope.launch {
            pump(process, handle) { line -> onEvent(LaunchEvent.LogLine(line)) }
            val code = runCatching { process.awaitExit() }.getOrDefault(-1)
            handle.finished()
            // 归因句要按界面语言出，这一层拿不到界面语言（不 import i18n），
            // 交给调用方在拿到日志后自己算。
            onEvent(LaunchEvent.Exited(code))
        }
        handle
    }

    /**
     * 逐行读日志，同时留在环形缓冲里供退出归因使用。
     *
     * 走 [LogLineReader] 而不是 `BufferedReader(reader(Charsets.UTF_8))`：游戏在中文 Windows 上
     * 是按 GBK 写 stdout 的，按 UTF-8 解会把每行中文变成 U+FFFD，字节一丢就再也拿不回来。
     * 这里先看字节、再挑编码解（UTF-8 优先，不像 UTF-8 才退回 GBK）。
     */
    private suspend fun pump(
        process: RunningProcess,
        handle: DesktopGameHandle,
        onLine: (String) -> Unit,
    ) {
        // 编码兜底（中文 Windows 上游戏按 GBK 写 stdout）在进程接口那一层做。
        while (true) {
            val line = process.nextLine() ?: break
            handle.append(line)
            onLine(line)
        }
    }

}

/**
 * 一个已经在跑的游戏进程。
 *
 * [stop] 先礼后兵：给 [graceMillis] 让游戏自己保存退出，超时再强杀；
 * 返回值表示「调用后进程确实不在了」，不是「杀成功了吗」——已经自己退出的进程也算 true。
 */
internal class DesktopGameHandle(private val process: RunningProcess) : GameHandle {

    /** 只留最近若干行日志用于退出归因，长时间游戏不会把内存吃掉。 */
    private val lines = Collections.synchronizedList(ArrayDeque<String>(LOG_CAPACITY))

    @Volatile
    private var exited = false

    override val pid: Long? = process.pid.takeIf { it > 0L }

    override fun isAlive(): Boolean = !exited && process.isAlive()

    override suspend fun stop(graceMillis: Long): Boolean = withContext(Dispatchers.IO) {
        if (!process.isAlive()) {
            exited = true
            return@withContext true
        }
        // 先礼后兵：requestStop 只是请它自己退（游戏收到正常终止信号才会存盘收尾），
        // 等满 graceMillis 还不走才连子孙一起强杀。
        process.requestStop()
        val deadline = System.currentTimeMillis() + graceMillis.coerceAtLeast(0L)
        while (process.isAlive() && System.currentTimeMillis() < deadline) {
            delay(50L)
        }
        if (process.isAlive()) process.kill(KILL_GRACE_MILLIS)
        val gone = !process.isAlive()
        exited = true
        gone
    }

    fun append(line: String) {
        synchronized(lines) {
            if (lines.size >= LOG_CAPACITY) lines.removeFirst()
            lines.addLast(line)
        }
    }

    fun logTail(): List<String> = synchronized(lines) { lines.toList() }

    fun finished() {
        exited = true
    }

    private companion object {
        const val LOG_CAPACITY = 500

        /** 强杀之后等它消失的宽限，与进程接口默认值一致。 */
        const val KILL_GRACE_MILLIS = 5_000L
    }
}
