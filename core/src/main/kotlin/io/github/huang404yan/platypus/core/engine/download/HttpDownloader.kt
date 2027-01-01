package io.github.huang404yan.platypus.core.engine.download

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.normalized
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.contract.http.Http
import io.github.huang404yan.platypus.core.contract.http.HttpMethod
import io.github.huang404yan.platypus.core.contract.http.HttpRequest
import io.github.huang404yan.platypus.core.engine.a3AttemptOrNull
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.install.InstallScope
import io.github.huang404yan.platypus.core.platform.fs.AtomicFiles
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.platform.http.JvmHttp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

// 同一目标文件的进程内互斥：多个安装/下载实例可能同时下同一个库或客户端 jar，
// 它们共用同一个 `<target>.part`，不串行就会互相截断/抢先转正。按归一化后的目标路径建锁。
private val httpTargetLocks = ConcurrentHashMap<String, Mutex>()

internal fun httpTargetLockKey(target: FsPath): String {
    val text = target.normalized().text
    return if (LocalFiles.caseInsensitive) text.lowercase() else text
}

private fun targetMutex(target: FsPath): Mutex =
    httpTargetLocks.computeIfAbsent(httpTargetLockKey(target)) { Mutex() }

/** 拿某个目标的下载锁；安装清理 `.part` 也要拿同一把，避免删到别的任务正在续写的暂存。 */
internal suspend fun <T> withTargetLock(target: FsPath, block: suspend () -> T): T =
    targetMutex(target).withLock { block() }

/**
 * 下载器：续传、换源、校验、拆段都在这一层。
 *
 * HTTP 本身不在这层：它只认 [`Http`]，默认拿 `JvmHttp`（底层是 HttpURLConnection）。
 * 这么分是因为下载器真正复杂的地方是「断了怎么接、坏了怎么办」，与用哪个 HTTP 客户端无关；
 * 分开之后这一层的每条规矩都能用假 `Http` 单测，不必起服务器（见 `HttpDownloaderTest`）。
 *
 * 行为约定：
 * - 先写 `<target>.part`，校验通过后才改名成 `<target>`，中途失败不会留下半个**目标**文件。
 * - **断点续传**：`.part` 里已有内容时发 `Range: bytes=<len>-`，拿到 206 就接着写；
 *   服务器忽略 Range 直接回 200 时自动回到从头写（不会把两段拼错）。
 * - **保留半成品的分寸**：网络异常、提前 EOF、HTTP 错误都**保留** `.part`，下次自动接着下；
 *   只有内容确定坏了（写多了、sha1 不符、416 明确拒绝、续传起点对不上）才删掉重来。
 * - `sha1` 非空时强校验；为空时只按 `size` 校验。续传时摘要会先补喂已有的字节，
 *   所以校验始终针对**整个文件**，不会只校验后半截。
 * - 目标文件已存在且校验通过则直接跳过，并顺手清掉同名的 `.part`。
 * - `mirrors` 在 `url` 失败后依次尝试，每个地址最多试 `retries + 1` 次。
 */
class HttpDownloader(
    // 下载偏好由调用方显式传入：源排序与并发数都随它走，不再是进程级全局。
    private val preferences: DownloadPreferences = DownloadPreferences(),
    private val parallelism: Int = preferences.effectiveConnections(),
    private val retries: Int = DEFAULT_RETRIES,
    private val connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    private val readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS,
    private val userAgent: String = DEFAULT_USER_AGENT,
    // 传输层从这里注入：这一层只管「续传、换源、校验、拆段」，不碰 HTTP 细节。
    // 默认实现取本机那份，超时与 UA 从上面的参数传下去，三十多处创建点一个字都不用改。
    private val http: Http = JvmHttp(
        userAgent = userAgent,
        defaultConnectTimeoutMillis = connectTimeoutMs,
        defaultReadTimeoutMillis = readTimeoutMs,
    ),
    // 失败原因会原样进 DownloadReport 再上界面，所以得跟着界面语言走。
    // 这里是构造参数而不是方法参数：Downloader 是 contract 接口，往它的签名里塞语言等于
    // 把界面的事写进协议；而调用方（十几个安装器）手上也拿不到语言。
    private val strings: UiStrings = UiStringsZhCn,
) : Downloader {

    override suspend fun download(
        items: List<DownloadItem>,
        onProgress: (DownloadProgress) -> Unit,
    ): DownloadReport = coroutineScope {
        if (items.isEmpty()) return@coroutineScope DownloadReport(succeeded = 0, failures = emptyList())

        val totalFiles = items.size
        val totalBytes = items.sumOf { if (it.size > 0) it.size else 0L }
        // 分母里漏掉的条目数：交给界面判断百分比能不能信（详见 DownloadProgress.unknownSizeFiles）
        val unknownSizeFiles = items.count { it.size <= 0 }
        val completedFiles = AtomicInteger(0)
        val completedBytes = AtomicLong(0)
        // 其中只有大小可核（sha1 没给）的文件数：下载报告里带出去，界面好补一句「未校验哈希」。
        val unverifiedFiles = AtomicInteger(0)
        // 其中「接着上次没下完的部分」有多少：只是给界面一个「真的在续传」的凭据
        val resumedFiles = AtomicInteger(0)
        val resumedBytes = AtomicLong(0)
        val failures = Collections.synchronizedList(mutableListOf<DownloadFailure>())
        val lock = Any()
        var lastEmitAt = 0L
        // 界面要的两样东西：现在实际在跟哪个地址说话、最后一次收到字节是什么时候。
        // 用原子量而不是普通 var：并发下载时每个文件都在改它们，而 emit 在锁外读。
        val activeAddress = AtomicReference("")
        val lastByteAt = AtomicLong(0L)
        // 这一批里哪些地址已经不可信：见 AddressMemo 的说明。
        val memo = AddressMemo()

        fun emit(force: Boolean) {
            synchronized(lock) {
                val now = System.currentTimeMillis()
                if (!force && now - lastEmitAt < EMIT_INTERVAL_MS) return
                lastEmitAt = now
                onProgress(
                    DownloadProgress(
                        completedFiles = completedFiles.get(),
                        totalFiles = totalFiles,
                        completedBytes = completedBytes.get(),
                        totalBytes = totalBytes,
                        resumedFiles = resumedFiles.get(),
                        resumedBytes = resumedBytes.get(),
                        unknownSizeFiles = unknownSizeFiles,
                        activeUrl = activeAddress.get(),
                        lastByteAtMillis = lastByteAt.get(),
                    ),
                )
            }
        }

        val gate = Semaphore(parallelism)
        // 分段下载的名额：整个批次只让一个条目拆段。
        // 16 路文件级并行已经吃满带宽时再给每个文件各开 4 段，对端多半开始限流；
        // 但原版安装里常有一个几十 MB 的大 jar，它一个人就占了总量的多半，
        // 让它单独走分段比「全都单连接」快得多。
        val segmentSlots = AtomicInteger(SEGMENT_SLOTS_PER_BATCH)
        emit(force = true)
        // 当前协程若属于某次一键安装，下载器新建的 `.part` 要登记给这次安装清理用。
        val installScope = currentCoroutineContext()[InstallScope]

        items.map { item ->
            async(Dispatchers.IO) {
                gate.withPermit {
                    // 同一目标串行：先到的写完并转正，后到的等锁释放后再判一次「已校验通过」直接复用。
                    withTargetLock(targetOf(item)) {
                        if (isUpToDate(item)) {
                            completedBytes.addAndGet(existingBytes(item))
                            completedFiles.incrementAndGet()
                            if (item.sha1.isNullOrBlank()) unverifiedFiles.incrementAndGet()
                        } else {
                            // 够大 + 占总量过半（或整批就这一个文件）才有资格拆段，并且要抢到名额
                            val bigEnough = item.size >= SEGMENT_THRESHOLD_BYTES &&
                                (totalFiles == 1 || item.size.toDouble() / totalBytes.coerceAtLeast(1L) >= 0.5)
                            val allowSegment = bigEnough && segmentSlots.getAndUpdate { if (it > 0) it - 1 else it } > 0
                            val outcome = fetch(
                                item = item,
                                allowSegment = allowSegment,
                                memo = memo,
                                onAddress = { url -> activeAddress.set(url) },
                                onAlive = { lastByteAt.set(System.currentTimeMillis()) },
                                scope = installScope,
                            ) { delta ->
                                completedBytes.addAndGet(delta)
                                emit(force = false)
                            }
                            val reason = outcome.reason
                            if (reason == null) {
                                completedFiles.incrementAndGet()
                                if (item.sha1.isNullOrBlank()) unverifiedFiles.incrementAndGet()
                                if (outcome.resumedBytes > 0) {
                                    resumedFiles.incrementAndGet()
                                    resumedBytes.addAndGet(outcome.resumedBytes)
                                }
                            } else {
                                failures.add(DownloadFailure(item, reason, outcome.kind))
                            }
                        }
                        emit(force = true)
                    }
                }
            }
        }.awaitAll()

        emit(force = true)
        DownloadReport(succeeded = completedFiles.get(), failures = failures.toList(), unverifiedHashes = unverifiedFiles.get())
    }

    /** 目标已存在且能通过校验：省掉这次下载。顺手把没用的半成品清掉。 */
    private fun isUpToDate(item: DownloadItem): Boolean {
        val target = targetOf(item)
        if (!LocalFiles.isFile(target)) return false
        val sha1 = item.sha1
        val ok = if (!sha1.isNullOrBlank()) {
            sha1Of(target).equals(sha1, ignoreCase = true)
        } else {
            item.size >= 0 && LocalFiles.sizeOrZero(target) == item.size
        }
        if (ok) removePart(partOf(target))
        return ok
    }

    private fun existingBytes(item: DownloadItem): Long {
        val length = LocalFiles.sizeOrZero(targetOf(item))
        return if (length > 0) length else item.size.coerceAtLeast(0L)
    }

    /**
     * 打开写盘句柄，开不了就重试一次。
     *
     * 为什么要有重试：上层已经 ensureDirs 过一次，所以这里的失败不可能是「建不出目录」，
     * 只可能是并发下的瞬时状态（十几条协程同时往同一个新目录里写盘时，Windows 偶发
     * 「系统找不到指定的路径」—— 实测过一次）。这种失败重一次就好，没必要让用户看到
     * 一条文件失败，更没必要让它带着「这条地址坏了」继续传播。
     */
    private fun openSink(part: FsPath, append: Boolean): FileOutputStream {
        return try {
            FileOutputStream(part.text, append)
        } catch (e: IOException) {
            part.parent?.let { LocalFiles.ensureDirs(it) }
            try {
                FileOutputStream(part.text, append)
            } catch (second: IOException) {
                throw IOException(part.text + " (" + second.message + ")", second)
            }
        }
    }

    /** target 是外部给的路径文本，Windows 的反斜杠先归一成 `/`，否则 parent 把 `D:\` 切成 `D:`、目录建错。 */
    private fun targetOf(item: DownloadItem): FsPath = FsPath(item.target).normalized()

    /** 半成品就是目标名后面加 [PART_SUFFIX]；分段临时文件再往后接 `.<序号>`。 */
    private fun partOf(target: FsPath, index: Int? = null): FsPath =
        FsPath(target.text + PART_SUFFIX + (index?.let { "." + it } ?: ""))

    /** 删掉半成品；删不掉不算错，下一次写会直接覆盖它。 */
    private fun removePart(part: FsPath) {
        if (LocalFiles.isFile(part)) LocalFiles.delete(part)
    }

    /** 分段下载用到的一段：自己的临时文件 + 闭区间 [start, end]。 */
    private data class Segment(val file: FsPath, val start: Long, val end: Long)

    /**
     * 单个条目的下载结果：reason 为 null 表示成功，resumedBytes 表示这次有多少字节是接着上次下的。
     *
     * [kind] 是和 [reason] 同时产生的：每种失败在这一层就已经知道自己属于哪一类，
     * 让上层只看文本猜性质是猜不准的（「HTTP 404」和「sha1 校验失败」都是字符串）。
     */
    private data class FetchOutcome(
        val reason: String?,
        val kind: DownloadFailureKind = DownloadFailureKind.UNKNOWN,
        val resumedBytes: Long = 0L,
    ) {
        val ok: Boolean get() = reason == null
    }

    /**
     * 同一批次的候选地址记忆。
     *
     * 起因：一个地址挂了之后，候选表里每个文件仍然先去撞它一遍 —— 一次撞墙就是一次
     * 15 秒的连接超时（[DEFAULT_CONNECT_TIMEOUT_MS]），几百个文件乘上去就是几十分钟的
     * 「重试后反而更慢」。所以一个地址在同一批次里连着失败到 [DEAD_ADDRESS_FAILURES] 次，
     * 后面的文件就跳过它；下一批次（用户点重试）重新从零开始，临时抽风的地址不会被永久拉黑。
     *
     * 用计数而不是「失败一次就拉黑」：单个文件 404、sha1 不符这类问题只说明那个文件有问题，
     * 不说明地址不通，连错三次才当回事。
     */
    private class AddressMemo {
        private val failures = ConcurrentHashMap<String, AtomicInteger>()

        /** 这一批里还能用的地址；全都拉黑了就退回原表 —— 宁可再撞一次，也不能一个地址都不试。 */
        fun alive(candidates: List<String>): List<String> {
            val kept = candidates.filter { (failures[it]?.get() ?: 0) < DEAD_ADDRESS_FAILURES }
            return if (kept.isEmpty()) candidates else kept
        }

        fun failed(url: String) {
            failures.computeIfAbsent(url) { AtomicInteger(0) }.incrementAndGet()
        }

        private val lastGood = AtomicReference<String?>(null)

        /** 这一批里最近成功过的地址排到最前：一次成功之后，后面的文件不再来回换源（回执 BF-07）。 */
        fun prefer(candidates: List<String>): List<String> {
            val good = lastGood.get() ?: return candidates
            return if (good in candidates) listOf(good) + candidates.filter { it != good } else candidates
        }

        fun succeeded(url: String) {
            failures.remove(url)
            lastGood.set(url)
        }
    }

    /**
     * 下载单个条目。
     *
     * [onBytes] 之外的副作用只有磁盘上的 `<target>.part` 与最终的目标文件。
     */
    private suspend fun fetch(
        item: DownloadItem,
        allowSegment: Boolean = false,
        memo: AddressMemo? = null,
        onAddress: (String) -> Unit = {},
        onAlive: () -> Unit = {},
        scope: InstallScope? = null,
        onBytes: (Long) -> Unit,
    ): FetchOutcome {
        val target = targetOf(item)
        target.parent?.let { parent ->
            // 并发下载时另一个协程刚把同名目录建好，这里也必须算成功：走 LocalFiles.ensureDirs
            // （内部就是 Files.createDirectories，幂等）。不能用 makeDirs —— 它走的是
            // File.mkdirs()，目录已存在时返回 false，会被误判成失败。
            when (val made = LocalFiles.ensureDirs(parent)) {
                is Outcome.Ok -> Unit
                // 建目录都失败，跟网络无关，是盘上的问题
                is Outcome.Failed -> return FetchOutcome(made.reason.message, DownloadFailureKind.DISK)
                is Outcome.Cancelled -> throw CancellationException(strings.httpDownloadCancelledMakeDir)
            }
        }

        // 候选顺序由进程级的下载源偏好决定：用户选了「优先国内镜像」时镜像排前面，
        // 否则维持「官方源在前、失败再换镜像」的老行为。
        val ordered = DownloadSources.order(item.url, item.mirrors, preferences.source)
        // 回执 BF-07：同一批里刚成功过的地址优先 —— 避免每个文件都从官方源重新试、
        // 在官方与镜像之间来回切，速度一会儿快一会儿慢。
        val alive = memo?.alive(ordered) ?: ordered
        val candidates = memo?.prefer(alive) ?: alive
        // 空壳包里地址全是空串，候选表必然为空 —— 这时给一句「去填镜像」比「没有可用的下载地址」有用。
        if (candidates.isEmpty()) {
            return FetchOutcome(
                if (!Endpoints.serviceReady()) Endpoints.SHELL_HINT else strings.httpDownloadNoUrl,
                DownloadFailureKind.SERVER,
            )
        }

        // 收到正数字节 = 连接还活着；负数是我们自己在回滚已经报过的进度，不算「有动静」。
        fun received(delta: Long) {
            if (delta > 0) onAlive()
            onBytes(delta)
        }

        // 大文件先试分段：一条连接在丢包链路上跑不满带宽，拆成几段并发更接近实际带宽。
        // 只在「单文件下载」时启用（allowSegment），否则会和文件级并行叠加把服务端打限流。
        // 已经有半成品 .part 时也不分段 —— 接着老进度续传比重新拆段更省。
        if (allowSegment && item.size >= SEGMENT_THRESHOLD_BYTES) {
            val part = partOf(target)
            if (!LocalFiles.isFile(part) || LocalFiles.sizeOrZero(part) <= 0L) {
                onAddress(candidates.first())
                val segmented = trySegments(candidates, item, target, ::received, scope)
                if (segmented != null && segmented.ok) {
                    memo?.succeeded(candidates.first())
                    return segmented
                }
            }
        }

        var lastReason = strings.httpDownloadFailed
        // 与 lastReason 同步更新：换地址时性质可能变（主地址 404、镜像连不上），
        // 报给用户的性质要跟着最后一次尝试走。
        var lastKind = DownloadFailureKind.UNKNOWN
        for (candidate in candidates) {
            // 每一个候选地址都报一次：主地址挂了退到镜像时，界面上的「现在走哪」要跟着变。
            onAddress(candidate)
            repeat(retries + 1) { attempt ->
                val outcome = attemptOnce(candidate, item, target, ::received, scope)
                if (outcome.ok) {
                    memo?.succeeded(candidate)
                    return outcome
                }
                lastKind = outcome.kind
                val reason = outcome.reason ?: strings.httpDownloadFailed
                lastReason = if (attempt < retries) strings.httpDownloadRetrying(reason) else reason
            }
            // 一个地址上的重试全部用完才记一次失败：记的是「这个地址对这份内容不行」，
            // 不是「这一次尝试不行」。按尝试次数记的话，默认 retries = 1 时两个文件就能把
            // 一个地址拉黑，而那时候可能只是这两个文件碰巧都缺。
            memo?.failed(candidate)
        }
        return FetchOutcome(lastReason, lastKind)
    }

    private suspend fun attemptOnce(
        url: String,
        item: DownloadItem,
        target: FsPath,
        onBytes: (Long) -> Unit,
        scope: InstallScope? = null,
    ): FetchOutcome {
        val part = partOf(target)

        // 上一轮留下的 .part：能续就续，坏了就清。
        var base = if (LocalFiles.isFile(part)) LocalFiles.sizeOrZero(part) else 0L
        if (base > 0 && item.size >= 0) {
            if (base > item.size) {
                // 比目标还大，只能是坏的重下
                removePart(part)
                base = 0
            } else if (base == item.size) {
                // 其实已经下完了，只是没来得及转正
                if (partMatches(part, item)) {
                    onBytes(item.size)
                    return FetchOutcome(promote(part, target), DownloadFailureKind.DISK, resumedBytes = item.size)
                }
                removePart(part)
                base = 0
            }
        }

        // 本次尝试报给上层的字节数，失败时按这个数原样退回
        var charged = 0L
        var received = 0L
        var append = false
        // 摘要从一开始就建好：续传时 onStart 里先把磁盘上已有的字节补喂进去，
        // 之后 onChunk 顺着往下喂，校验到的始终是整个文件。
        val digest = MessageDigest.getInstance("SHA-1")
        // 落盘的文件句柄。在 onStart 里打开（那时才知道是续写还是重写），
        // 在 onStart/onChunk 的闭包里用，所以得是这一层的变量。
        var sink: FileOutputStream? = null
        // onStart 里判出来的「不用读了」的理由（非 2xx、续传起点对不上、半成品读不全）。
        // 靠它把「关连接」和「返回什么」分成两步：回调只能返回 boolean，说不清原因。
        var rejection: String? = null
        // 与 rejection 成对出现：服务器不给（4xx/5xx、不认断点）是 SERVER，
        // 盘上那份半成品读不全则是 CONTENT。这两个原因用户要做的事完全不同。
        var rejectionKind = DownloadFailureKind.SERVER
        // 写盘/刷盘失败要单独记下：流式读的兜底会把普通 IOException 都当成网络问题，
        // 磁盘满或文件被占用时换镜像重试没有意义。
        var diskError: Exception? = null

        val request = HttpRequest(
            url = url,
            method = HttpMethod.GET,
            headers = buildMap {
                // gzip 会让 Range 的字节偏移对不上，明示只要原始字节
                put("Accept-Encoding", "identity")
                if (base > 0) put("Range", "bytes=" + base + "-")
            },
            connectTimeoutMillis = connectTimeoutMs,
            readTimeoutMillis = readTimeoutMs,
        )

        /** 把已写下的字节刷到磁盘并关掉句柄。sync 失败会抛，交给外层当成这一次尝试的失败。 */
        fun closeSink() {
            val open = sink ?: return
            sink = null
            try {
                open.fd.sync()
            } finally {
                open.close()
            }
        }

        /** 收尾用：走到这里说明这次尝试已经失败了，不再报 sync 的错，只是别把句柄漏掉。 */
        fun dropSink() {
            val open = sink ?: return
            sink = null
            runCatching { open.close() }
        }

        val onStart: suspend (Int, Map<String, String>) -> Boolean = start@{ status, headers ->
            if (status !in 200..299) {
                rejectionKind = DownloadFailureKind.SERVER
                rejection = if (status == HTTP_RANGE_NOT_SATISFIABLE) {
                    removePart(part)
                    strings.httpDownloadRangeRejected
                } else {
                    "HTTP " + status
                }
                return@start false
            }

            append = status == HTTP_PARTIAL && base > 0
            if (append) {
                val from = headers["content-range"]
                    ?.substringAfter("bytes ", "")
                    ?.substringBefore("-")
                    ?.trim()
                    ?.toLongOrNull()
                if (from != null && from != base) {
                    removePart(part)
                    rejectionKind = DownloadFailureKind.SERVER
                    rejection = strings.httpDownloadResumeMismatch(base, from)
                    return@start false
                }
                // 续传要拿到整个文件的 sha1，得先把磁盘上已有的字节补喂进摘要
                val fed = try {
                    digestFile(part, digest)
                } catch (e: Exception) {
                    diskError = e
                    throw e
                }
                if (fed != base) {
                    removePart(part)
                    rejectionKind = DownloadFailureKind.CONTENT
                    rejection = strings.httpDownloadPartShort(base, fed)
                    return@start false
                }
                charged += base
                // 续传时已落盘的字节也要报进度，否则进度条会突然从 0 跳到一半
                onBytes(base)
            } else if (base > 0) {
                // 没给 206：服务器要发整份，之前的半成品作废，从头写
                base = 0
            }

            // 目录可能在这一刻还没被别的协程建好（十几个协程同时起步），开句柄前再幂等地建一次。
            // 真的开不了就地重试一次：这里在 onStart 里，没法回传 Failed/Cancelled，
            // 抛出去只会让这条地址被判失败、整个文件跟着红。
            part.parent?.let { LocalFiles.ensureDirs(it) }
            // 本次安装第一次落盘的暂存才登记归属；续传自上次/别人的 .part 不算本次新建。
            if (!LocalFiles.isFile(part)) scope?.ownPart(part)
            sink = try {
                openSink(part, append)
            } catch (e: Exception) {
                diskError = e
                throw e
            }
            true
        }

        val onChunk: suspend (ByteArray, Int) -> Boolean = { buffer, length ->
            val open = sink ?: throw IOException(strings.httpDownloadNotReady(part.text))
            try {
                open.write(buffer, 0, length)
            } catch (e: Exception) {
                diskError = e
                throw e
            }
            digest.update(buffer, 0, length)
            received += length
            charged += length
            onBytes(length.toLong())
            true
        }

        return try {
            val streamed = http.stream(
                request = request,
                onStart = onStart,
                onChunk = onChunk,
            )
            when (streamed) {
                is Outcome.Ok -> Unit
                is Outcome.Failed -> {
                    dropSink()
                    // 连都没连上：保留 .part，下次同一个文件会自动续上
                    return FetchOutcome(
                        rollback(onBytes, charged, streamed.reason.message),
                        DownloadFailureKind.NETWORK,
                    )
                }
                Outcome.Cancelled -> {
                    dropSink()
                    throw CancellationException(strings.httpDownloadCancelled)
                }
            }

            try {
                closeSink()
            } catch (e: Exception) {
                diskError = e
                throw e
            }

            // onStart 里已经判死的（非 2xx、续传起点对不上、半成品读不全）：
            // 那时只来得及挂个理由并让 stream 停手，原因在这里说清楚。
            val refused = rejection
            if (refused != null) return FetchOutcome(rollback(onBytes, charged, refused), rejectionKind)

            val total = base + received
            if (item.size >= 0 && total != item.size) {
                if (total < item.size) {
                    // 提前 EOF：连接断了，但已经拿到的字节是好的，留着下次续
                    return FetchOutcome(
                        rollback(onBytes, charged, strings.httpDownloadInterrupted(total, item.size)),
                        DownloadFailureKind.NETWORK,
                    )
                }
                removePart(part)
                return FetchOutcome(
                    rollback(onBytes, charged, strings.httpDownloadSizeMismatch(item.size, total)),
                    DownloadFailureKind.CONTENT,
                )
            }

            val actualSha1 = digest.digest().joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
            if (!item.sha1.isNullOrBlank() && !actualSha1.equals(item.sha1, ignoreCase = true)) {
                removePart(part)
                return FetchOutcome(
                    rollback(onBytes, charged, strings.httpDownloadSha1Mismatch(item.sha1.orEmpty(), actualSha1)),
                    DownloadFailureKind.CONTENT,
                )
            }

            val promoteError = promote(part, target)
            // 转正（.part 改名成目标）失败是磁盘的事，跟网络无关
            if (promoteError != null) {
                return FetchOutcome(rollback(onBytes, charged, promoteError), DownloadFailureKind.DISK)
            }
            FetchOutcome(reason = null, resumedBytes = base)
        } catch (e: CancellationException) {
            dropSink()
            throw e
        } catch (e: Exception) {
            dropSink()
            val disk = diskError
            // 网络/磁盘失败都保留 .part 供续传，但性质要分开：写盘失败换镜像重试不会变好。
            FetchOutcome(
                rollback(onBytes, charged, strings.httpDownloadFailedWith((disk ?: e).message ?: (disk ?: e)::class.simpleName ?: strings.httpDownloadFailed)),
                if (disk != null) DownloadFailureKind.DISK else DownloadFailureKind.NETWORK,
            )
        }
    }

    /**
     * 试着把 [item] 拆成几段并发下。
     *
     * 返回 null 表示「这条地址干不了分段」（服务器不给 Content-Length、不认 Range、体积不够切），
     * 调用方应当退回单连接路径 —— 那是保底，断点续传语义在那边。
     *
     * 成功时已经把文件拼进 `<target>.part` 并转正，失败时删掉所有分段临时文件并退回已报的字节数。
     */
    private suspend fun trySegments(
        urls: List<String>,
        item: DownloadItem,
        target: FsPath,
        onBytes: (Long) -> Unit,
        scope: InstallScope? = null,
    ): FetchOutcome? = coroutineScope {
        // 主源与镜像里凡是支持 Range 的都参与：各源先探一次总长，不支持的就退出本轮分段。
        val probed = urls.map { url -> async(Dispatchers.IO) { url to probeSegmented(url) } }.awaitAll()
        val sources = probed.filter { it.second != null }.map { it.first }.distinct()
        if (sources.isEmpty()) return@coroutineScope null
        val total = if (item.size > 0) item.size else probed.firstNotNullOfOrNull { it.second } ?: return@coroutineScope null
        if (total < SEGMENT_THRESHOLD_BYTES) return@coroutineScope null

        // 多个源同时分段时把块切细一点：谁先下完一段就立刻领下一段，快的源自然多分担。
        val maxChunks = if (sources.size > 1) SEGMENT_COUNT * sources.size else SEGMENT_COUNT
        val count = (total / SEGMENT_MIN_BYTES).coerceIn(2L, maxChunks.toLong()).toInt()
        if (count < 2) return@coroutineScope null
        val chunk = total / count
        val segments = (0 until count).map { index ->
            val start = index.toLong() * chunk
            // 最后一段兜到底：total 除不尽时余数全给最后一段，否则会漏字节
            val end = if (index == count - 1) total - 1 else start + chunk - 1
            Segment(partOf(target, index), start, end)
        }

        var charged = 0L
        val chargedLock = Any()
        fun charge(delta: Long) {
            synchronized(chargedLock) { charged += delta }
            onBytes(delta)
        }

        val pending = java.util.concurrent.ConcurrentLinkedQueue(segments.indices.toList())
        try {
            coroutineScope {
                sources.map { source ->
                    async(Dispatchers.IO) {
                        while (true) {
                            val index = pending.poll() ?: break
                            val segment = segments[index]
                            var lastError: Throwable? = null
                            var done = false
                            // 这一段在当前源上失败就换下一条源从头重下这一段（已计入的进度先扣回去）。
                            for (candidate in listOf(source) + sources.filter { it != source }) {
                                var attemptBytes = 0L
                                try {
                                    downloadSegment(candidate, segment) { delta ->
                                        attemptBytes += delta
                                        charge(delta)
                                    }
                                    done = true
                                    break
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Throwable) {
                                    if (attemptBytes > 0) charge(-attemptBytes)
                                    lastError = e
                                }
                            }
                            if (!done) throw IOException(lastError?.message ?: strings.httpDownloadFailed, lastError)
                        }
                    }
                }.awaitAll()
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            // 用户点了取消：清掉分段文件后原样往上抛，不能当成「这条地址不行」
            segments.forEach { removePart(it.file) }
            throw e
        } catch (e: Exception) {
            segments.forEach { removePart(it.file) }
            if (charged > 0) onBytes(-charged)
            // 分段炸了不等于这个文件下不了：退回单连接（.part 都没有，等于从头下）
            return@coroutineScope null
        }

        val part = partOf(target)
        if (!LocalFiles.isFile(part)) scope?.ownPart(part)
        val merged = try {
            FileOutputStream(part.text, false).use { output ->
                for (segment in segments) {
                    FileInputStream(segment.file.text).use { input -> input.copyTo(output, BUFFER_SIZE) }
                }
                output.fd.sync()
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
        segments.forEach { removePart(it.file) }
        if (!merged) {
            removePart(part)
            if (charged > 0) onBytes(-charged)
            return@coroutineScope null
        }

        if (item.size >= 0 && LocalFiles.sizeOrZero(part) != item.size) {
            removePart(part)
            if (charged > 0) onBytes(-charged)
            return@coroutineScope null
        }
        if (!item.sha1.isNullOrBlank() && !sha1Of(part).equals(item.sha1, ignoreCase = true)) {
            removePart(part)
            if (charged > 0) onBytes(-charged)
            return@coroutineScope null
        }
        val promoteError = promote(part, target)
        if (promoteError != null) {
            if (charged > 0) onBytes(-charged)
            return@coroutineScope null
        }
        FetchOutcome(reason = null)
    }

    /** 探一下这条地址能不能分段：能返回整份长度，不能返回 null。只发一个 Range 0-0 的小请求。 */
    private suspend fun probeSegmented(url: String): Long? {
        var total: Long? = null
        val streamed = try {
            http.stream(
                request = HttpRequest(
                    url = url,
                    method = HttpMethod.GET,
                    headers = mapOf("Accept-Encoding" to "identity", "Range" to "bytes=0-0"),
                    connectTimeoutMillis = connectTimeoutMs,
                    readTimeoutMillis = readTimeoutMs,
                ),
                onStart = { status, headers ->
                    if (status == HTTP_PARTIAL) {
                        val length = headers["content-range"]
                            ?.substringAfter('/', "")
                            ?.trim()
                            ?.toLongOrNull()
                        if (length != null && length > 0L) total = length
                    }
                    // 只要响应头，体一个字节都不用读
                    false
                },
                onChunk = { _, _ -> false },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        }
        when (streamed) {
            is Outcome.Ok -> Unit
            is Outcome.Failed -> return null
            Outcome.Cancelled -> throw CancellationException(strings.httpDownloadProbeCancelled)
        }
        return total
    }

    /** 下一段。任何异常都往外抛，由 [trySegments] 统一收尾。 */
    private suspend fun downloadSegment(url: String, segment: Segment, onBytes: (Long) -> Unit) {
        val expected = segment.end - segment.start + 1
        var got = 0L
        var output: FileOutputStream? = null
        try {
            val streamed = http.stream(
                request = HttpRequest(
                    url = url,
                    method = HttpMethod.GET,
                    headers = mapOf(
                        "Accept-Encoding" to "identity",
                        "Range" to "bytes=" + segment.start + "-" + segment.end,
                    ),
                    connectTimeoutMillis = connectTimeoutMs,
                    readTimeoutMillis = readTimeoutMs,
                ),
                onStart = { status, _ ->
                    // 服务端这次不认 Range 了：整条路作废，让上层退回单连接
                    if (status != HTTP_PARTIAL) {
                        throw IOException(strings.httpDownloadNoPartial(status))
                    }
                    output = FileOutputStream(segment.file.text, false)
                    true
                },
                onChunk = { buffer, length ->
                    val open = output ?: throw IOException(
                        strings.httpDownloadSegmentNotReady(segment.file.text),
                    )
                    open.write(buffer, 0, length)
                    got += length
                    onBytes(length.toLong())
                    // 只读自己那一段：够了就停，这正是 stoppedEarly 的用途
                    got < expected
                },
            )
            when (streamed) {
                is Outcome.Ok -> Unit
                is Outcome.Failed -> throw IOException(streamed.reason.message)
                Outcome.Cancelled -> throw CancellationException(strings.httpDownloadSegmentCancelled)
            }
        } catch (e: Throwable) {
            output?.let { open -> a3AttemptOrNull { open.close() } }
            output = null
            throw e
        }
        output?.let { open ->
            try {
                open.fd.sync()
            } finally {
                open.close()
            }
        }
        if (got != expected) throw IOException(strings.httpDownloadSegmentShort(got, expected))
    }

    /**
     * 把 `.part` 转正成目标文件。成功返回 null，失败返回中文原因。
     *
     * 失败时 `.part` **原样留着**（[AtomicFiles.replace] 不动它），下一次续传还从它接着写。
     * 早先这里是「先删目标再改名」：删成功而改名失败时，用户原来那个文件就没了。
     */
    private fun promote(part: FsPath, target: FsPath): String? =
        when (val done = AtomicFiles.replace(part.toFile(), target.toFile())) {
            is Outcome.Ok -> null
            is Outcome.Failed -> AtomicFiles.oneLine(done.reason)
            Outcome.Cancelled -> strings.httpDownloadPromoteCancelled
        }

    private fun partMatches(part: FsPath, item: DownloadItem): Boolean {
        if (item.size >= 0 && LocalFiles.sizeOrZero(part) != item.size) return false
        return item.sha1.isNullOrBlank() || sha1Of(part).equals(item.sha1, ignoreCase = true)
    }

    /** 失败时把已经报给上层的字节数退回去，避免进度条虚高。 */
    private fun rollback(onBytes: (Long) -> Unit, charged: Long, reason: String): String {
        if (charged > 0) onBytes(-charged)
        return reason
    }

    /** 把文件内容喂进 [digest]，返回读到的字节数。 */
    private fun digestFile(file: FsPath, digest: MessageDigest): Long {
        var total = 0L
        FileInputStream(file.text).use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
                total += read
            }
        }
        return total
    }

    private fun sha1Of(file: FsPath): String {
        val digest = MessageDigest.getInstance("SHA-1")
        digestFile(file, digest)
        return digest.digest().joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
    }

    companion object {
        const val DEFAULT_PARALLELISM: Int = 16
        const val DEFAULT_RETRIES: Int = 1

        private const val DEFAULT_CONNECT_TIMEOUT_MS = 15_000
        private const val DEFAULT_READ_TIMEOUT_MS = 60_000
        private const val EMIT_INTERVAL_MS = 80L
        private const val BUFFER_SIZE = 64 * 1024
        private const val PART_SUFFIX = ".part"

        /** 小于这个体积不值得拆段：切开再合并的磁盘开销会盖过并发收益。 */
        private const val SEGMENT_THRESHOLD_BYTES = 8L * 1024 * 1024

        /** 每段至少这么大，否则连接建立与握手的开销占比太高。 */
        private const val SEGMENT_MIN_BYTES = 4L * 1024 * 1024

        /** 最多拆几段。再多对端通常开始限速，收益反而下降。 */
        private const val SEGMENT_COUNT = 4

        /** 一个批次里允许几个条目走分段。见 download() 里的说明。 */
        private const val SEGMENT_SLOTS_PER_BATCH = 1

        /**
         * 一个地址在同一批次里连着失败几次就跳过它。
         *
         * 定成 3：单次失败可能只是那个文件的问题（404、残缺），连着三次更像是地址本身不通。
         */
        private const val DEAD_ADDRESS_FAILURES = 3

        /** 服务器按 Range 只回了这一段。 */
        private const val HTTP_PARTIAL = 206

        /** 断点续传要的起点比文件还靠后，服务器用这个码拒绝。 */
        private const val HTTP_RANGE_NOT_SATISFIABLE = 416

        private const val DEFAULT_USER_AGENT =
            "PlatypusLauncher/0.1 (+https://github.com/huang404yan/Platypus-Launcher)"
    }
}
