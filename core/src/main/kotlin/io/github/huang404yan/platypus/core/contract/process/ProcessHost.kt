package io.github.huang404yan.platypus.core.contract.process

import io.github.huang404yan.platypus.core.contract.Outcome

/**
 * 起一个外部程序。
 *
 * 为什么要有它：全仓现在有七处直接 `ProcessBuilder(...)`（一键安装、服务端安装、查端口、
 * 开服、打开本地文件、启动游戏、探测 Java 版本），每一处都得自己记得四件事：
 *
 * 1. **取消要真的把进程杀掉，而且连派生进程一起杀。** `cmd /c start.bat` 里的 java 是 cmd
 *    的子进程，只杀 cmd 会把 java 留在后台继续占着端口 —— 用户看到的是「实例删不掉，说端口被占用」。
 * 2. **取消不能被当成失败。** 取消是用户的选择，界面该回到空闲态，不该弹一句「安装失败」。
 * 3. **stdout 是字节流，不是字符串。** 中文 Windows 上的安装器与游戏按 GBK 写，按 UTF-8 解会把
 *    中文变成 U+FFFD，字节一丢就再也拿不回来。谁起进程谁就得负责解码，所以「按行交付」写在签名里。
 * 4. **超时只能在「等进程」的地方判断**，不能挂在「读到一行输出」上 —— 安装器几十分钟不打印一行，
 *    靠输出驱动的超时永远不触发。
 *
 * 这四件事漏一件就是一个「有时候行有时候不行」的怪毛病，所以收进一个接口。
 *
 * 三条约定与 [io.github.huang404yan.platypus.core.contract.http.Http] 一致：
 * - **不抛异常**：起不来、超时都是 [Outcome.Failed]，带一句给人读的原因。
 * - **不重试**：起不来就是起不来，换不换命令由调用方决定。
 * - **取消必须原样冒出去**：`CancellationException` 不许被包成 `Failed`。
 *
 * 这个接口只管「起」和「怎么把输出交出来」，不管业务语义：安装器退出码 3 算成功还算失败，
 * 由调用方按自己的规矩判；[run] 只把退出码原样交回去。
 */
interface ProcessHost {

    /**
     * 跑完再返回，拿到退出码。
     *
     * [onLine] 每读到一行调一次，**不带行尾换行符**，空行不回调。它在读输出的那条线程上被调，
     * 里面做慢事会把管道堵住（管道满了子进程就卡住），所以只该往文件或内存里塞。
     * 它抛异常等同于这次运行失败，异常会带着原始堆栈往上走 —— 那是写盘失败、
     * 不该被伪装成「装失败了」。
     *
     * 退出码**不是**成败判据：非 0 也返回 [Outcome.Ok]，由调用方决定要不要当失败。
     * 起不来、超时被强杀才是 [Outcome.Failed]。
     */
    suspend fun run(request: ProcessRequest, onLine: (String) -> Unit = {}): Outcome<Int>

    /**
     * 跑完再返回，把整段输出当文本交出来。
     *
     * 给「问一句答一句」的短命令用（探测 java 版本、查端口占用者）。超过 [maxBytes] 的部分
     * 直接丢掉 —— 这种命令本来就不该往外吐几兆，吐了说明命令用错了。
     */
    suspend fun capture(
        request: ProcessRequest,
        maxBytes: Long = DEFAULT_CAPTURE_BYTES,
    ): Outcome<ProcessOutput>

    /**
     * 起了就返回句柄，不等它结束。
     *
     * 长活进程用它（服务端、游戏、陶瓦守护进程）。句柄的寿命由调用方管：不要了就
     * [RunningProcess.kill]，或者等 [RunningProcess.awaitExit] 自己退出。
     */
    suspend fun start(request: ProcessRequest): Outcome<RunningProcess>
}

/** [ProcessHost.capture] 默认最多收多少字节。 */
const val DEFAULT_CAPTURE_BYTES: Long = 1024L * 1024L

/** [RunningProcess.kill] 默认给主进程留多少收尾时间。 */
const val DEFAULT_KILL_GRACE_MILLIS: Long = 5_000L

/** 起不来时用的步骤名。界面直接显示它，所以写成给人看的词。 */
const val STAGE_START_PROCESS: String = "启动外部程序"

/** 命令跑完但超时、或中途被强杀时用的步骤名。 */
const val STAGE_RUN_PROCESS: String = "运行外部程序"

/**
 * 一次启动请求。
 *
 * @param command 命令行，第一个元素是可执行文件。**不经过 shell**：要跑批处理就自己写
 *   `cmd.exe /c start.bat`（Windows）或 `/bin/sh run.sh`，别指望这里替你猜 —— 猜错了是
 *   一条能执行任意路径的命令注入。
 * @param workingDir 工作目录，绝对路径，用 `/` 分隔。留空表示继承当前进程的工作目录；
 *   这条要慎用：从安装目录启动的桌面包，继承来的通常是用户主目录。
 * @param timeoutMillis 最长跑多久，0 表示不设上限。超时会被强制结束并返回 [Outcome.Failed]。
 * @param mergeErrorStream 把 stderr 并进 stdout。安装器与 `java -version` 都往 stderr 写，
 *   不合并就什么都收不到。
 * @param closeStdin 起完就关掉子进程的标准输入。批处理与安装器不读 stdin，不关掉的话
 *   它们可能一直等（`cmd` 的 `pause` 就是这样）。
 * @param discardOutput 不接管道，直接把输出丢掉。**这一条不是懒省事**：接了管道又不读，
 *   子进程写满缓冲区就会阻塞或收到 EPIPE，陶瓦守护进程（Rust）收到 EPIPE 会 panic 并以 0
 *   退出，表现成「装了陶瓦怎么都起不来，端口文件永远是空的」。
 * @param environment 在父进程环境之上**追加或覆盖**的变量。子进程默认继承父进程的全部环境 ——
 *   这在启动游戏与开服时是个陷阱：用户很久以前为别的程序设的 `JAVA_TOOL_OPTIONS` 会被
 *   java.exe 原样读走，参数加在命令行后面，表现成一句莫名其妙的 `Unrecognized option`。
 *   要清掉某个变量用 [clearedEnvironment]，**不要**把它设成空串 —— 空串是一个值，JVM 会当成
 *   「给了个空参数」，与「没有这个变量」是两回事。
 * @param clearedEnvironment 在起进程前从**继承来的环境**里删掉的变量名。
 *   与 [environment] 的先后关系固定：先删 [clearedEnvironment]，再放 [environment]，
 *   所以同一个名字两处都出现时以 [environment] 为准（「我明确要它等于这个值」比
 *   「我不想要它」更具体）。实现方只许在 `builder.environment()` 上动，不许去改父进程自己的
 *   `System.getenv()`（那张表本来也是只读的）。
 */
data class ProcessRequest(
    val command: List<String>,
    val workingDir: String = "",
    val timeoutMillis: Long = 0L,
    val mergeErrorStream: Boolean = true,
    val closeStdin: Boolean = false,
    val discardOutput: Boolean = false,
    val environment: Map<String, String> = emptyMap(),
    val clearedEnvironment: List<String> = emptyList(),
)

/**
 * 一次「跑完再返回」的输出。
 *
 * [truncated] 为真说明超过上限被截了 —— 界面该说「只看了前一部分」，而不是把半截当全部。
 * 与退出码分开：退出码说明程序怎么结束的，这里说明我们收到了多少。
 */
data class ProcessOutput(
    val exitCode: Int,
    val text: String,
    val truncated: Boolean = false,
)

/**
 * 一个已经起来、可能还在跑的进程。
 *
 * 只有 [ProcessHost.start] 会给它。**不是线程安全的**：[nextLine] 只该有一个读者，
 * 与真进程的 stdout 只能有一个读者是同一件事。
 */
interface RunningProcess {

    /** 系统给的进程号；拿不到真实 pid 时是 -1。 */
    val pid: Long

    /**
     * 下一行输出；输出流结束时返回 null。
     *
     * 启动时带了 [ProcessRequest.discardOutput] 的句柄永远返回 null —— 那种进程的输出根本没接。
     */
    suspend fun nextLine(): String?

    /**
     * 往标准输入写一段文本，不自动补换行。
     *
     * 返回有没有真写出去：进程已经退出、标准输入被关掉、管道断了都返回 false 而不是抛异常。
     * 调用方要能说出「这条命令没送到」—— 服务器控制台靠这一位决定按钮上显示什么话。
     */
    fun write(text: String): Boolean

    /** 关掉标准输入。之后 [write] 不再有效果。 */
    fun closeInput()

    /** 还在不在跑。刚退出、系统还没回收的那一小段时间里可能返回 false。 */
    fun isAlive(): Boolean

    /**
     * 等它自己退出，返回退出码。
     *
     * 中途取消抛 `CancellationException`，**不会把进程说成失败**。取消语义里这个进程仍活着，
     * 要不要杀由调用方决定。
     */
    suspend fun awaitExit(): Int

    /**
     * 客气地请它自己结束（JVM 上是 `destroy()`），不保证真会停。
     *
     * 与 [kill] 分开是因为「先礼后兵」是真实需要：游戏与安装器收到正常终止信号才会
     * 把存档、日志、锁文件收尾干净；上来就 [kill] 会留下半截状态。请完要自己等，再决定杀不杀。
     */
    fun requestStop()

    /**
     * 杀掉它，**连派生进程一起**。
     *
     * [graceMillis] 是给主进程的收尾时间。已经退出就什么都不做，重复调用无害。
     */
    fun kill(graceMillis: Long = DEFAULT_KILL_GRACE_MILLIS)
}
