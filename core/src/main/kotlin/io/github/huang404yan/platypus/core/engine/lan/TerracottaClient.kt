package io.github.huang404yan.platypus.core.engine.lan

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpMethod
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.contract.process.ProcessHost
import io.github.huang404yan.platypus.core.contract.process.ProcessRequest
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import io.github.huang404yan.platypus.core.platform.process.JvmProcess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.IOException
import java.io.RandomAccessFile
import java.net.URLEncoder
import java.nio.file.Files
import kotlin.io.path.createTempFile
import io.github.huang404yan.platypus.core.engine.a4AttemptOrNull
import kotlin.io.path.deleteIfExists

/**
 * 跟陶瓦守护进程说话的那一层：起进程、找端口、发 HTTP。
 *
 * 三条与 PCL 自编版对齐的硬约束（都是实测踩出来的）：
 *  1. 端口不是固定的：terracotta.exe --hmcl <文件> 启动后，把 {"port":N} 写进那个文件，
 *     必须轮询等它出现（实测 0.1 秒，但冷启动可能要几秒）。父进程会立刻退出把活交给子进程，
 *     所以不能拿父进程存活当判据。
 *  2. 本地回环必须禁代理：系统代理开着时 127.0.0.1 也会被劫持，表现为 502。
 *  3. 陶瓦是状态机：上一次失败会停在 exception，此时再发 /state/guesting 会被拒。
 *     所以每次切状态前先发 /state/ide 拉回空闲。
 *
 * HTTP 本身不在这层：它只认 [Http]，默认拿 [JvmHttp]，本地回环走 `useProxy = false`。
 * 分开之后「端口是怎么找到的」「请求是怎么发的」各自能单独测，不必起真进程。
 *
 * 每个对外函数都是 `suspend`：等端口那 20 秒是挂起而不是占着线程。
 * 但底下还有文件读与进程启动，调用方仍然应该在 IO 上下文里调，别放在界面线程上。
 */
class TerracottaClient(
    private val dir: FsPath,
    private val timeoutMillis: Int = DEFAULT_TIMEOUT_MS,
    private val startTimeoutMillis: Long = DEFAULT_START_TIMEOUT_MS,
    private val http: Http = JvmHttp(),
    /** 起守护进程用。与 [http] 一样可以换，单测不必真起程序。 */
    private val processHost: ProcessHost = JvmProcess(),
    /**
     * 守护进程把端口写进哪个锁文件。真实环境永远是 [lockFileOf] 算出来的那个；
     * 可以换是为了单测：找端口、读状态、复位、关闭这一串全都不必起真进程。
     */
    private val lockFile: FsPath = lockFileOf(),
) {

    /** exe 的路径；没装返回 null。 */
    val exe: FsPath? get() = Terracotta.exeOf(dir)

    /** 装没装。 */
    val installed: Boolean get() = exe != null

    /** 上一次成功连上的端口，-1 表示还没有。 */
    @Volatile
    private var port: Int = -1

    /**
     * 找一个正在跑的守护进程，**不启动新进程**。没有返回 -1。
     *
     * 锁文件里可能是别的启动器（HMCL）起的，本机回环能通就直接复用 ——
     * 用户同时开着两个启动器时，各起一个守护进程会互相抢端口。
     */
    suspend fun runningPort(): Int {
        if (port > 0 && alive(port)) return port
        val locked = lockFilePort()
        if (locked > 0 && alive(locked)) {
            port = locked
            return locked
        }
        return -1
    }

    /**
     * 确保守护进程在跑（必要时启动），返回端口；起不来返回 -1。
     *
     * 启动方式与陶瓦的 HMCL 集成契约一致：给一个临时文件路径，它把端口写进去。
     */
    suspend fun ensure(): Int {
        val running = runningPort()
        if (running > 0) return running
        val executable = exe ?: return -1

        val portFile = try {
            createTempFile(prefix = "platypus-terracotta-", suffix = ".json")
        } catch (e: IOException) {
            return -1
        }
        try {
            // 输出直接丢给系统，**不要建管道再去关它**：
            // 2026-11-15 实测，先把 outputStream 接过来再 close inputStream，
            // 父进程会立刻以 0 退出（同一条命令不接管道跑得好好的）。
            // 原因是管道读端一关，子进程写日志就收到 EPIPE，Rust 那边直接 panic 退出。
            // 表现是「装了陶瓦却怎么都起不来」，而端口文件永远是空的。
            // ProcessRequest.discardOutput 做的正是这件事，别改成接管道。
            val started = processHost.start(
                ProcessRequest(
                    command = listOf(
                        executable.text,
                        "--hmcl",
                        portFile.toAbsolutePath().toString(),
                    ),
                    workingDir = (executable.parent ?: dir).text,
                    discardOutput = true,
                ),
            )
            if (started is Outcome.Failed) return -1
            // 父进程跑完把活交给子进程后立刻退出是正常的，这里不等它的退出码。

            val deadline = System.currentTimeMillis() + startTimeoutMillis
            while (System.currentTimeMillis() < deadline) {
                delay(POLL_MILLIS)
                val text = a4AttemptOrNull { Files.readString(portFile) }
                if (text.isNullOrBlank()) continue
                val parsed = Terracotta.parsePort(text) ?: continue
                if (alive(parsed)) {
                    port = parsed
                    return parsed
                }
            }
            return -1
        } catch (e: IOException) {
            return -1
        } finally {
            a4AttemptOrNull { portFile.deleteIfExists() }
        }
    }

    /**
     * 读一次状态。端口没有且 [autoStart] 为假时直接返回空状态 ——
     * 界面每秒轮询一次，不能因为轮询就把进程拉起来。
     */
    suspend fun state(autoStart: Boolean = false): TerracottaState {
        val target = if (autoStart) ensure() else runningPort()
        if (target <= 0) return TerracottaState()
        val text = try {
            httpGet(target, "/state", timeoutMillis)
        } catch (e: IOException) {
            port = -1
            return TerracottaState()
        }
        return Terracotta.parseState(text)
    }

    /**
     * 创建房间。返回给用户看的一句话。
     *
     * 会先读一次当前状态：如果已经有一个房间（可能是 HMCL 起的，也可能是上次没复位的），
     * 下面的 /state/scanning 会重建房间并换码 —— 这件事必须明说，
     * 否则用户以为复用了原码，把旧码发给朋友后对方连不上，而两边都不报错。
     */
    suspend fun host(roomCode: String = "", strings: UiStrings = UiStringsZhCn): String {
        val target = ensure()
        if (target <= 0) return startFailureText(strings)

        val before = state(false)
        val oldRoom = if (before.ok && before.stage == TerracottaStages.HOST_OK) before.room else ""

        ensureIdle(target)

        try {
            httpGet(target, hostPathOf(roomCode), LONG_TIMEOUT_MS, strings)
        } catch (e: IOException) {
            return strings.linkTerracottaStartHostFailed(e.message ?: strings[UiText.LINK_TC_CANNOT_REACH])
        }

        val after = state(false)
        if (oldRoom.isNotBlank() && !oldRoom.equals(after.room, ignoreCase = true)) {
            if (after.room.isBlank()) {
                return strings.linkTerracottaTakeoverNewPending(oldRoom)
            }
            return strings.linkTerracottaTakeoverNew(after.room, oldRoom)
        }
        if (after.stage == TerracottaStages.HOST_SCANNING) {
            return strings[UiText.LINK_TC_WAITING_FOR_LAN]
        }
        return strings.linkTerracottaHostRequested(Terracotta.stageText(after.stage, strings))
    }

    /** 加入房间。房间码不正时直接返回提示，不发请求。 */
    suspend fun join(rawCode: String, strings: UiStrings = UiStringsZhCn): String {
        val code = Terracotta.normalizeCode(rawCode)
        if (code.isBlank()) return Terracotta.codeFormatProblem(strings)
        if (!Terracotta.checkCode(code)) return Terracotta.codeChecksumProblem(strings)

        val target = ensure()
        if (target <= 0) return startFailureText(strings)
        ensureIdle(target)

        try {
            httpGet(target, guestPathOf(code), LONG_TIMEOUT_MS, strings)
        } catch (e: IOException) {
            return strings.linkTerracottaJoinFailed(e.message ?: strings[UiText.LINK_TC_CANNOT_REACH])
        }
        return strings.linkTerracottaJoinStarted(code)
    }

    /** 复位到空闲（取消建房 / 取消加入）。不启动新进程。 */
    suspend fun reset() {
        val target = runningPort()
        if (target <= 0) return
        quietGet(target, "/state/ide", RESET_TIMEOUT_MS)
    }

    /**
     * 切状态前先把守护进程拉回空闲。复位失败不阻断主流程：
     * 目标状态请求本身会返回错误，交给上层提示。
     */
    suspend fun ensureIdle(target: Int) {
        if (target <= 0) return
        quietGet(target, "/state/ide", RESET_TIMEOUT_MS)
    }

    /**
     * 关闭守护进程。它会直接 exit、不回响应，连接被重置属正常，所以异常吞掉。
     * 关掉之后房间码必然作废，调用方要同步清空界面上的码。
     */
    suspend fun shutdown() {
        val target = runningPort()
        if (target <= 0) return
        quietGet(target, "/panic?peaceful=true", RESET_TIMEOUT_MS)
        port = -1
    }

    /** 还没装时的说法。 */
    fun notInstalledText(strings: UiStrings = UiStringsZhCn): String = strings[UiText.LINK_TC_NOT_INSTALLED_START]

    /**
     * 起不来时的说法。**要分开「没装」与「装了但起不来」** ——
     * 2026-11-15 实测踩到过：exe 明明在盘上（installed = true），守护进程却没有起来，
     * 而旧代码不管哪种都回一句「还没装陶瓦联机」，用户于是去点「安装 / 更新」，
     * 重下一遍还是起不来，完全看不出真正的原因。
     */
    fun startFailureText(strings: UiStrings = UiStringsZhCn): String {
        if (exe == null) return notInstalledText(strings)
        return strings.linkTerracottaStartFailed(dir.text)
    }

    // ── 内部 ───────────────────────────────────────────────────────────────────

    /** 探活：该端口上是否有陶瓦在应答。/meta 会回一段含 version 的 JSON。 */
    private suspend fun alive(target: Int): Boolean {
        if (target <= 0) return false
        return try {
            httpGet(target, "/meta", PROBE_TIMEOUT_MS).contains("version")
        } catch (e: IOException) {
            false
        }
    }

    /**
     * 读全局锁文件里的端口（前两字节，大端）。文件不存在或读不到返回 -1。
     * 必须用共享读打开：守护进程正持有这个文件。
     */
    private fun lockFilePort(): Int {
        val file = lockFile
        if (!LocalFiles.isFile(file)) return -1
        return try {
            RandomAccessFile(file.toFile(), "r").use { handle ->
                val first = handle.read()
                val second = handle.read()
                if (first < 0 || second < 0) -1 else (first shl 8) or second
            }
        } catch (e: IOException) {
            -1
        }
    }

    /**
     * 发一个请求但不在乎结果（复位、关闭这类）。取消要放行，别的都吞掉。
     */
    private suspend fun quietGet(target: Int, path: String, timeout: Int) {
        try {
            httpGet(target, path, timeout)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 复位失败不阻断主流程；关闭时对方本来就不回响应。
        }
    }

    /**
     * 发一个 GET，返回正文；非 2xx 抛错。**显式禁用代理**：本地回环走系统代理会被劫持成 502，
     * 而用户开代理是常事（这台机器上的下载器都带代理）。
     */
    private suspend fun httpGet(
        target: Int,
        path: String,
        timeout: Int,
        strings: UiStrings = UiStringsZhCn,
    ): String {
        val request = HttpRequest(
            url = "http://127.0.0.1:" + target + path,
            method = HttpMethod.GET,
            headers = mapOf("Accept" to "application/json"),
            connectTimeoutMillis = timeout,
            readTimeoutMillis = timeout,
            followRedirects = false,
            useProxy = false,
        )
        val response = when (val outcome = http.execute(request)) {
            is Outcome.Ok -> outcome.value
            is Outcome.Failed -> throw IOException(outcome.reason.message)
            Outcome.Cancelled -> throw CancellationException(strings[UiText.LINK_TC_REQUEST_CANCELLED])
        }
        if (response.status !in 200..299) {
            val body = response.text
            throw IOException(strings.linkTerracottaHttpError(response.status, body.take(200)))
        }
        return response.text
    }

    /**
     * 建房请求的路径。房间码为空时不带查询串（正常用法就是这样）。
     *
     * 抽成 internal 是为了能被单测盯住 —— 见 [guestPathOf]。
     */
    internal fun hostPathOf(roomCode: String): String =
        if (roomCode.isBlank()) {
            "/state/scanning"
        } else {
            "/state/scanning?room=" + encode(roomCode.trim())
        }

    /**
     * 加入请求的路径。
     *
     * 房间码长这样 U/ABCD-EFGH-JKLM-NPQR，第一段是 U、第二段是斜杠。
     * 2026-11-15 实测：把斜杠原样塞进查询串，陶瓦直接回 400 Bad Request
     * （它把斜杠当成路径分隔符，多出一段）；换成 %2F 之后回 200，
     * 状态跟着进 guest-starting。
     *
     * 这一步出错时界面上只有一句「加入失败」，没有任何线索，
     * 所以把 URLEncoder 这个细节固化成单测，免得以后有人「顺手」改成手拼字符串。
     */
    internal fun guestPathOf(code: String): String =
        "/state/guesting?room=" + encode(code)

    /** 房间码里带 / 与空格，必须整体转义再放进查询串。 */
    private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")

    companion object {
        /** 普通请求（/state）的超时。轮询每秒一次，不能等太久。 */
        const val DEFAULT_TIMEOUT_MS: Int = 4_000

        /** 建房 / 加入这类会触发打洞的请求，陶瓦自己也要等一会儿。 */
        const val LONG_TIMEOUT_MS: Int = 5_000

        /** 复位 / 探活这类小请求。 */
        const val RESET_TIMEOUT_MS: Int = 2_500

        /** 探活。/meta 是纯本地计算，很快就回。 */
        const val PROBE_TIMEOUT_MS: Int = 1_500

        /** 等端口文件的上限。冷启动实测 0.1 秒，给 20 秒留足杀毒软件扫描的时间。 */
        const val DEFAULT_START_TIMEOUT_MS: Long = 20_000L

        /** 等端口文件的轮询间隔。 */
        private const val POLL_MILLIS: Long = 200L

        /**
         * 守护进程的全局锁文件：<临时目录>/terracotta/terracotta.lock，前两字节是端口（大端）。
         *
         * 这是陶瓦自己的约定，不是我们定的：文件在那里，别的启动器（HMCL）也能看见，
         * 所以同时开着两个启动器时会复用同一个守护进程，而不是各起一个抢端口。
         */
        fun lockFileOf(): FsPath =
            FsPath((System.getProperty("java.io.tmpdir") ?: ".").replace('\\', '/').trimEnd('/') + "/terracotta/terracotta.lock")
    }
}
