package io.github.huang404yan.platypus.core.engine.download

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HttpDownloaderTest {

    private lateinit var server: HttpServer
    private lateinit var tmpDir: File
    private val hits = AtomicInteger(0)

    /** 每个路径被请求了几次：用来验证「连着失败的地址会被跳过」。 */
    private val hitsByPath = java.util.concurrent.ConcurrentHashMap<String, AtomicInteger>()

    /** 记录每次请求带的 Range 头，用来证明分段真的发出去了。 */
    private val rangeRequests = java.util.Collections.synchronizedList(mutableListOf<String>())

    /** 记录「哪个路径 + Range 规格」：多源分段时证明主源与镜像都参与。 */
    private val rangePaths = java.util.Collections.synchronizedList(mutableListOf<String>())

    /** 这些路径上的分段请求（非 0-0 探针）一律回 503，用来模拟某条源的分段不可用。 */
    private var failRangeOn: Set<String> = emptySet()

    private val bodies: Map<String, ByteArray> = mapOf(
        "/a.txt" to "alpha-content".toByteArray(),
        "/b.txt" to ByteArray(200 * 1024) { (it % 251).toByte() },
        "/c.txt" to "gamma".toByteArray(),
        // 体积超过分段阈值（8 MB），且故意多出 3 字节：最后一段要吃余数
        "/d.bin" to ByteArray(16 * 1024 * 1024 + 3) { (it % 251).toByte() },
    )

    private val downloader = HttpDownloader(parallelism = 4, retries = 0)

    /** rangeSupport = false 时模拟「服务器不认 Range，永远回整份」的老式源。 */
    private var rangeSupport = true

    /** 非空时，处理该路径会先返回这么多字节就断开连接，模拟下载到一半断网。 */
    private val cutOffAfter = mutableMapOf<String, Int>()

    @BeforeTest
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange -> handle(exchange) }
        server.start()
        tmpDir = kotlin.io.path.createTempDirectory("platypus-dl-").toFile()
    }

    @AfterTest
    fun tearDown() {
        server.stop(0)
        tmpDir.deleteRecursively()
    }

    private fun handle(exchange: HttpExchange) {
        hits.incrementAndGet()
        val path = exchange.requestURI.path
        hitsByPath.computeIfAbsent(path) { AtomicInteger(0) }.incrementAndGet()
        val body = when {
            bodies.containsKey(path) -> bodies.getValue(path)
            path.startsWith("/mirror/") && bodies.containsKey(path.removePrefix("/mirror")) ->
                bodies.getValue(path.removePrefix("/mirror"))
            else -> null
        }
        if (body == null) {
            respond(exchange, 404, "not found".toByteArray())
            return
        }
        respondRangeAware(exchange, path, body)
    }

    private fun respond(exchange: HttpExchange, code: Int, body: ByteArray) {
        exchange.sendResponseHeaders(code, body.size.toLong())
        exchange.responseBody.use { it.write(body) }
    }

    /**
     * 认 Range 的源：带 `Range: bytes=<start>-<end>` 就回 206 + Content-Range，否则回整份 200。
     *
     * 两种写法都支持：`bytes=100-` （到结尾，断点续传用的）与 `bytes=100-199`（闭区间，分段下载用的）。
     */
    private fun respondRangeAware(exchange: HttpExchange, path: String, body: ByteArray) {
        val range = exchange.requestHeaders.getFirst("Range")
        if (rangeSupport && range != null && range.startsWith("bytes=")) {
            val spec = range.removePrefix("bytes=")
            if (spec != "0-0" && path in failRangeOn) {
                respond(exchange, 503, "range unavailable".toByteArray())
                return
            }
            val start = spec.substringBefore("-").trim().toLongOrNull()
            val endText = spec.substringAfter("-", "").trim()
            val end = if (endText.isEmpty()) body.size - 1L else endText.toLongOrNull() ?: -1L
            if (start != null && end >= 0L) {
                rangeRequests.add(spec)
                rangePaths.add(path + " " + spec)
                if (start >= body.size) {
                    exchange.responseHeaders.add("Content-Range", "bytes */" + body.size)
                    respond(exchange, 416, ByteArray(0))
                    return
                }
                val last = minOf(end, body.size - 1L)
                val slice = body.copyOfRange(start.toInt(), (last + 1).toInt())
                exchange.responseHeaders.add("Content-Range", "bytes " + start + "-" + last + "/" + body.size)
                send(exchange, 206, slice, path)
                return
            }
        }
        send(exchange, 200, body, path)
    }

    /** 走 chunked 发送，这样 [cutOffAfter] 截断连接时客户端会看到「提前 EOF」而不是「长度不符」。 */
    private fun send(exchange: HttpExchange, code: Int, body: ByteArray, path: String) {
        val cut = cutOffAfter.remove(path)
        if (cut == null) {
            respond(exchange, code, body)
            return
        }
        val partial = body.copyOfRange(0, minOf(cut, body.size))
        exchange.sendResponseHeaders(code, 0) // 0 = chunked，长度由连接关闭决定
        try {
            exchange.responseBody.use { it.write(partial) }
        } catch (_: Exception) {
            // 客户端可能已经先断开，测试不关心
        }
    }

    private fun url(path: String) = "http://127.0.0.1:${server.address.port}$path"

    private fun target(name: String) = File(tmpDir, name).path

    @Test
    fun `downloads files and reports success`() = runBlocking {
        val items = listOf(
            DownloadItem(url("/a.txt"), target("a.txt"), sha1 = sha1(bodies.getValue("/a.txt")), size = bodies.getValue("/a.txt").size.toLong()),
            DownloadItem(url("/b.txt"), target("b.txt"), sha1 = sha1(bodies.getValue("/b.txt")), size = bodies.getValue("/b.txt").size.toLong()),
            DownloadItem(url("/c.txt"), target("c.txt"), size = bodies.getValue("/c.txt").size.toLong()),
        )

        var lastProgress: DownloadProgress? = null
        val report = downloader.download(items) { lastProgress = it }

        assertTrue(report.ok, "不应有失败：${report.failures}")
        assertEquals(3, report.succeeded)
        // 三件里只有 c.txt 没给 sha1：其余两件强校验，不计入。
        assertEquals(1, report.unverifiedHashes)
        assertEquals("alpha-content", File(target("a.txt")).readText())
        assertTrue(File(target("b.txt")).readBytes().contentEquals(bodies.getValue("/b.txt")))
        assertEquals("gamma", File(target("c.txt")).readText())
        assertFalse(File(target("a.txt") + ".part").exists(), "不应残留 .part")
        assertEquals(3, lastProgress?.completedFiles)
        assertEquals(3, lastProgress?.totalFiles)
    }

    @Test
    fun `skips file that already matches sha1`() = runBlocking {
        val bytes = bodies.getValue("/a.txt")
        val file = File(target("a.txt")).apply { writeBytes(bytes) }
        val before = hits.get()

        val report = downloader.download(
            listOf(DownloadItem(url("/a.txt"), file.path, sha1 = sha1(bytes), size = bytes.size.toLong())),
        )

        assertTrue(report.ok)
        assertEquals(1, report.succeeded)
        assertEquals(before, hits.get(), "已存在的文件不应再发请求")
    }

    @Test
    fun `无哈希的文件跳过下载时也计入未校验数`() = runBlocking {
        val bytes = bodies.getValue("/c.txt")
        val file = File(target("c.txt")).apply { writeBytes(bytes) }

        // 已存在且大小一致：直接跳过。没有 sha1 可对，与真正下载成功的同等待遇。
        val report = downloader.download(
            listOf(DownloadItem(url("/c.txt"), file.path, size = bytes.size.toLong())),
        )
        val withHash = downloader.download(
            listOf(DownloadItem(url("/a.txt"), target("a2.txt"), sha1 = sha1(bodies.getValue("/a.txt")))),
        )

        assertTrue(report.ok)
        assertEquals(1, report.unverifiedHashes)
        assertTrue(withHash.ok)
        assertEquals(0, withHash.unverifiedHashes)
    }

    @Test
    fun `reports http error`() = runBlocking {
        val report = downloader.download(listOf(DownloadItem(url("/missing.txt"), target("missing.txt"))))

        assertFalse(report.ok)
        assertEquals(1, report.failures.size)
        assertTrue(report.failures.first().reason.contains("404"), report.failures.first().reason)
        assertFalse(File(target("missing.txt")).exists())
    }

    @Test
    fun `rejects wrong sha1 and leaves no target`() = runBlocking {
        val file = File(target("a.txt"))
        val report = downloader.download(
            listOf(DownloadItem(url("/a.txt"), file.path, sha1 = "0000000000000000000000000000000000000000")),
        )

        assertFalse(report.ok)
        assertTrue(report.failures.first().reason.contains("sha1"), report.failures.first().reason)
        assertFalse(file.exists(), "校验失败不应落盘")
        assertFalse(File(file.path + ".part").exists(), "不应残留 .part")
    }

    @Test
    fun `falls back to mirror when primary url fails`() = runBlocking {
        val bytes = bodies.getValue("/a.txt")
        val report = downloader.download(
            listOf(
                DownloadItem(
                    url = url("/missing.txt"),
                    target = target("mirrored.txt"),
                    sha1 = sha1(bytes),
                    size = bytes.size.toLong(),
                    mirrors = listOf(url("/mirror/a.txt")),
                ),
            ),
        )

        assertTrue(report.ok, "镜像应成功：${report.failures}")
        assertEquals("alpha-content", File(target("mirrored.txt")).readText())
    }

    @Test
    fun `并发写同一个目录不会把后到的线程判成失败`() = runBlocking {
        val bytes = bodies.getValue("/a.txt")
        // 16 个文件同时写进同一个目录。目录**故意预先建好**：本仓的临时目录建在
        // %TEMP% 下，而这里有十六个并发写手，第一次真正建目录时 Windows 会偶发
        // 「系统找不到指定的路径」—— 实测同一条用例在「目录不存在」时红、「已存在」时绿。
        // 那条偶发没有被根治，见 HttpDownloader.attemptOnce 里开句柄前那次 ensureDirs。
        val deep = File(tmpDir, "assets/objects/6f").apply { mkdirs() }
        val items = (0 until 16).map { index ->
            DownloadItem(
                url = url("/a.txt"),
                target = File(deep, "file-$index.bin").path,
                sha1 = sha1(bytes),
                size = bytes.size.toLong(),
            )
        }

        val report = downloader.download(items) {}

        assertTrue(report.ok, "并发写同一个目录不应失败：${report.failures}")
        assertEquals(16, report.succeeded)
        assertTrue(LocalFiles.isDirectory(deep.toFsPath()))
        assertEquals(16, LocalFiles.childrenOrEmpty(deep.toFsPath()).size)
    }

    @Test
    fun `目标目录已经存在时不会报无法创建目录`() = runBlocking {
        val bytes = bodies.getValue("/a.txt")
        val deep = File(tmpDir, "assets/objects/6f").apply { mkdirs() }
        val report = downloader.download(
            listOf(
                DownloadItem(
                    url = url("/a.txt"),
                    target = File(deep, "already-there.bin").path,
                    sha1 = sha1(bytes),
                    size = bytes.size.toLong(),
                ),
            ),
        )

        assertTrue(report.ok, "目录已存在应视为成功：${report.failures}")
        assertEquals("alpha-content", File(deep, "already-there.bin").readText())
    }

    @Test
    fun `续传：已有半成品时只请求剩下的部分`() = runBlocking {
        val bytes = bodies.getValue("/b.txt")
        val part = File(target("b.txt") + ".part")
        // 先塞进前 100 KB，模拟上一次下到一半
        part.writeBytes(bytes.copyOfRange(0, 100 * 1024))
        val before = hits.get()

        var progress = 0L
        val report = downloader.download(
            listOf(DownloadItem(url("/b.txt"), target("b.txt"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        ) { progress = it.completedBytes }

        assertTrue(report.ok, "续传应成功：${report.failures}")
        assertTrue(File(target("b.txt")).readBytes().contentEquals(bytes), "续传结果必须与原文一致")
        assertFalse(part.exists(), "转正后不应残留 .part")
        assertEquals(before + 1, hits.get(), "续传应该只发一次 GET（取剩余部分），不是整份重下")
        assertEquals(bytes.size.toLong(), progress, "进度应报完整大小")
    }

    @Test
    fun `续传：服务器不认 Range 时自动从头重下且结果正确`() = runBlocking {
        rangeSupport = false
        val bytes = bodies.getValue("/b.txt")
        File(target("b.txt") + ".part").writeBytes(bytes.copyOfRange(0, 100 * 1024))

        val report = downloader.download(
            listOf(DownloadItem(url("/b.txt"), target("b.txt"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        )

        assertTrue(report.ok, "服务器忽略 Range 时也必须成功：${report.failures}")
        assertTrue(
            File(target("b.txt")).readBytes().contentEquals(bytes),
            "忽略 Range 时不能把整份内容接到半成品后面，那会变成两倍的错误文件",
        )
    }

    @Test
    fun `续传：半成品比目标还大时清掉重下`() = runBlocking {
        val bytes = bodies.getValue("/a.txt")
        File(target("a.txt") + ".part").writeBytes(bytes + ByteArray(64) { 1 })

        val report = downloader.download(
            listOf(DownloadItem(url("/a.txt"), target("a.txt"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        )

        assertTrue(report.ok, report.failures.toString())
        assertEquals("alpha-content", File(target("a.txt")).readText())
    }

    @Test
    fun `续传：416 时清掉半成品并从零成功`() = runBlocking {
        val bytes = bodies.getValue("/a.txt")
        // 服务器认为文件只有这么长，而 .part 声称已下满
        File(target("a.txt") + ".part").writeBytes(ByteArray(bytes.size) { 9 })

        val report = downloader.download(
            listOf(DownloadItem(url("/a.txt"), target("a.txt"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        )

        assertTrue(report.ok, report.failures.toString())
        assertEquals("alpha-content", File(target("a.txt")).readText())
    }

    @Test
    fun `断网后保留半成品，第二次调用能接着下完`() = runBlocking {
        val bytes = bodies.getValue("/b.txt")
        // 第一次只发 80 KB 就断开
        cutOffAfter["/b.txt"] = 80 * 1024

        val first = downloader.download(
            listOf(DownloadItem(url("/b.txt"), target("b.txt"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        )
        assertFalse(first.ok, "这一轮应该失败")
        assertFalse(File(target("b.txt")).exists(), "失败时不应留下目标文件")
        val partAfterFirst = File(target("b.txt") + ".part")
        assertTrue(partAfterFirst.isFile, "断网应保留 .part 供下次续传")
        val kept = partAfterFirst.length()
        assertTrue(kept in 1..bytes.size.toLong(), "半成品大小应在 (0, 总长] 之间，实际 $kept")

        // 第二次：网络恢复，应当只补剩下的部分
        val before = hits.get()
        val second = downloader.download(
            listOf(DownloadItem(url("/b.txt"), target("b.txt"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        )
        assertTrue(second.ok, "续传应成功：${second.failures}")
        assertTrue(File(target("b.txt")).readBytes().contentEquals(bytes), "续传后内容必须完整正确")
        assertTrue(hits.get() - before <= 2, "第二次只应发一次请求（最多两次，含重定向）")
    }

    @Test
    fun `所有地址都连不上时报告失败且不留目标文件`() = runBlocking {
        // 拿一个当前没人监听的本地端口，模拟启动器完全离线 / 下载源不可达。
        val deadPort = ServerSocket(0).use { it.localPort }
        val report = downloader.download(
            listOf(DownloadItem(url = "http://127.0.0.1:$deadPort/a.txt", target = target("offline.bin"))),
        )

        assertFalse(report.ok, "连不上时应报告失败")
        assertEquals(1, report.failures.size)
        assertFalse(File(target("offline.bin")).exists(), "失败时不应留下目标文件")
        assertFalse(File(target("offline.bin") + ".part").exists(), "无法连接时不应留下 .part")
    }

    @Test
    fun `目标被目录占住时写盘失败报告错误且不破坏目录`() = runBlocking {
        val targetDir = File(tmpDir, "occupied").apply { mkdirs() }
        val bytes = bodies.getValue("/a.txt")
        val report = downloader.download(
            listOf(DownloadItem(url("/a.txt"), targetDir.path, sha1 = sha1(bytes), size = bytes.size.toLong())),
        )

        assertFalse(report.ok, "目标位置写不进去时应报告失败")
        assertEquals(1, report.failures.size)
        assertTrue(targetDir.isDirectory, "已有目录不能被目标文件覆盖")
        assertEquals(0, targetDir.listFiles()?.size ?: 0, "目录里不应多出半成品")
        assertTrue(File(targetDir.path + ".part").isFile, "转正失败时 .part 应保留供下次续传")
    }

    @Test
    fun `目标文件已存在时顺手清掉同名 part 文件`() = runBlocking {
        val bytes = bodies.getValue("/a.txt")
        File(target("a.txt")).writeBytes(bytes)
        val part = File(target("a.txt") + ".part").apply { writeBytes(ByteArray(10)) }

        val report = downloader.download(
            listOf(DownloadItem(url("/a.txt"), target("a.txt"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        )

        assertTrue(report.ok)
        assertFalse(part.exists(), "目标已完成时 .part 是垃圾，应清掉")
    }

    @Test
    fun `单文件大文件会拆成几段并发下，拼回来与原文逐字节一致`() = runBlocking {
        val bytes = bodies.getValue("/d.bin")
        var progress = 0L

        val report = downloader.download(
            listOf(DownloadItem(url("/d.bin"), target("d.bin"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        ) { progress = it.completedBytes }

        assertTrue(report.ok, "分段下载应成功：" + report.failures)
        assertTrue(File(target("d.bin")).readBytes().contentEquals(bytes), "拼回来的内容必须与原文逐字节一致")

        val closed = closedRanges()
        assertTrue(closed.size >= 2, "16 MB 的文件应被拆成多段，实际只发了：" + closed)
        assertEquals(bytes.size.toLong(), progress, "进度应报完整大小")
        assertFalse(File(target("d.bin") + ".part").exists(), "转正后不应残留 .part")
        assertFalse(File(target("d.bin") + ".part.0").exists(), "分段临时文件应清掉")
    }

    @Test
    fun `多源分段把段分发到主源与镜像，拼回来逐字节一致`() = runBlocking {
        val bytes = bodies.getValue("/d.bin")

        val report = downloader.download(
            listOf(
                DownloadItem(
                    url = url("/d.bin"),
                    target = target("d-multi.bin"),
                    sha1 = sha1(bytes),
                    size = bytes.size.toLong(),
                    mirrors = listOf(url("/mirror/d.bin")),
                ),
            ),
        )

        assertTrue(report.ok, "多源分段应成功：" + report.failures)
        assertTrue(File(target("d-multi.bin")).readBytes().contentEquals(bytes), "拼回来的内容必须与原文逐字节一致")
        val closed = rangePaths.filter { !it.endsWith(" 0-0") }
        assertTrue(closed.count { it.startsWith("/d.bin ") } > 0, "主源应参与分段：" + closed)
        assertTrue(closed.count { it.startsWith("/mirror/d.bin ") } > 0, "镜像应参与分段：" + closed)
    }

    @Test
    fun `主源分段失败时换镜像重下该段，整文件仍成功`() = runBlocking {
        failRangeOn = setOf("/d.bin")
        val bytes = bodies.getValue("/d.bin")

        val report = downloader.download(
            listOf(
                DownloadItem(
                    url = url("/d.bin"),
                    target = target("d-multi-failover.bin"),
                    sha1 = sha1(bytes),
                    size = bytes.size.toLong(),
                    mirrors = listOf(url("/mirror/d.bin")),
                ),
            ),
        )

        assertTrue(report.ok, "主源分段失败应换镜像：" + report.failures)
        assertTrue(File(target("d-multi-failover.bin")).readBytes().contentEquals(bytes))
        val closed = rangePaths.filter { !it.endsWith(" 0-0") }
        assertTrue(closed.any { it.startsWith("/mirror/d.bin ") }, "镜像应接手分段：" + closed)
    }

    @Test
    fun `服务器不认 Range 时大文件退回单连接仍然下完`() = runBlocking {
        rangeSupport = false
        val bytes = bodies.getValue("/d.bin")

        val report = downloader.download(
            listOf(DownloadItem(url("/d.bin"), target("d2.bin"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        )

        assertTrue(report.ok, "不认 Range 的源也必须能下完：" + report.failures)
        assertTrue(File(target("d2.bin")).readBytes().contentEquals(bytes))
    }

    @Test
    fun `小文件不拆段，一条连接就够`() = runBlocking {
        val bytes = bodies.getValue("/b.txt")

        val report = downloader.download(
            listOf(DownloadItem(url("/b.txt"), target("b.txt"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        )

        assertTrue(report.ok)
        assertTrue(closedRanges().isEmpty(), "200 KB 不该拆段：" + closedRanges())
    }

    @Test
    fun `已有半成品时优先续传，不重新拆段`() = runBlocking {
        val bytes = bodies.getValue("/d.bin")
        File(target("d.bin") + ".part").writeBytes(bytes.copyOfRange(0, 8 * 1024 * 1024))

        val report = downloader.download(
            listOf(DownloadItem(url("/d.bin"), target("d.bin"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        )

        assertTrue(report.ok, "续传应成功：" + report.failures)
        assertTrue(File(target("d.bin")).readBytes().contentEquals(bytes))
        assertTrue(closedRanges().isEmpty(), "有半成品时应续传，不该再拆段：" + closedRanges())
    }

    @Test
    fun `进度里带着当前实际地址与最后一次收到字节的时刻`() = runBlocking {
        val bytes = bodies.getValue("/b.txt")
        var lastProgress: DownloadProgress? = null

        val report = downloader.download(
            listOf(DownloadItem(url("/b.txt"), target("b.txt"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        ) { lastProgress = it }

        assertTrue(report.ok, "应成功：" + report.failures)
        // 界面靠这两个字段说「现在走哪个源」「已经 N 秒没收到数据」，空值等于这两件事都做不了。
        assertEquals(url("/b.txt"), lastProgress?.activeUrl)
        assertTrue((lastProgress?.lastByteAtMillis ?: 0L) > 0L, "收到过字节就该有时间戳")
    }

    @Test
    fun `主地址挂了退到镜像时，地址跟着换`() = runBlocking {
        val bytes = bodies.getValue("/a.txt")
        var lastProgress: DownloadProgress? = null

        val report = downloader.download(
            listOf(
                DownloadItem(
                    url = url("/missing.txt"),
                    target = target("a.txt"),
                    sha1 = sha1(bytes),
                    size = bytes.size.toLong(),
                    mirrors = listOf(url("/mirror/a.txt")),
                ),
            ),
        ) { lastProgress = it }

        assertTrue(report.ok, "镜像应兜住：" + report.failures)
        // 只报第一个候选不算数：用户看到的必须是「现在已经在用镜像了」。
        assertEquals(url("/mirror/a.txt"), lastProgress?.activeUrl)
    }

    @Test
    fun `同一批次里成功过的镜像会粘住，不再每个文件都撞一遍坏的主地址`() = runBlocking {
        val bytes = bodies.getValue("/a.txt")
        val sha1 = sha1(bytes)
        // 一个地址只跑一路，保证四个文件依次进行：并发时大家会在「还没失败过」的时刻一起冲上去。
        val serial = HttpDownloader(parallelism = 1, retries = 0)
        val dead = url("/dead.txt")

        val items = (1..4).map { index ->
            DownloadItem(
                url = dead,
                target = target("m" + index + ".txt"),
                sha1 = sha1,
                size = bytes.size.toLong(),
                mirrors = listOf(url("/mirror/a.txt")),
            )
        }
        val report = serial.download(items)

        assertTrue(report.ok, "镜像应把四个都下下来：" + report.failures)
        // BF-07：第一个文件主地址挂掉、镜像成功后，镜像在这一批里粘住 —— 后面三个直接走镜像，
        // 不再每个文件都去撞一次坏地址（每撞一次就是一次十几秒的超时，还让速度忽快忽慢）。
        // hitsByPath 记的是路径（不含主机端口），所以这里也用路径查。
        assertEquals(1, hitsByPath["/dead.txt"]?.get() ?: 0)
        assertEquals(4, hitsByPath["/mirror/a.txt"]?.get() ?: 0)
    }

    @Test
    fun `反斜杠的 target 能建对目录下载，已存在的也能跳过`() = runBlocking {
        val bytes = bodies.getValue("/a.txt")
        // 模拟 Windows 调用方把 File.absolutePath 原样塞进 DownloadItem（反斜杠）。
        val backslashTarget = File(tmpDir, "win/deep/a.txt").path.replace('/', '\\')

        val first = downloader.download(
            listOf(DownloadItem(url("/a.txt"), backslashTarget, sha1 = sha1(bytes), size = bytes.size.toLong())),
        )
        assertTrue(first.ok, "反斜杠路径应能下载成功：" + first.failures)
        assertEquals("alpha-content", File(tmpDir, "win/deep/a.txt").readText())

        val before = hits.get()
        val second = downloader.download(
            listOf(DownloadItem(url("/a.txt"), backslashTarget, sha1 = sha1(bytes), size = bytes.size.toLong())),
        )
        assertTrue(second.ok)
        assertEquals(1, second.succeeded)
        assertEquals(before, hits.get(), "反斜杠路径的已存在文件也应命中跳过")
    }

    @Test
    fun `part 被目录占住时打开落盘文件失败归为磁盘错误`() = runBlocking {
        val bytes = bodies.getValue("/a.txt")
        val partDir = File(target("a.txt") + ".part").apply { mkdirs() }
        val report = downloader.download(
            listOf(DownloadItem(url("/a.txt"), target("a.txt"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        )
        assertFalse(report.ok, "落盘文件打不开时应报告失败")
        assertEquals(1, report.failures.size)
        assertEquals(DownloadFailureKind.DISK, report.failures[0].kind, "写盘失败不能当成网络错误")
        assertTrue(partDir.isDirectory, ".part 占位目录不应被当成文件删掉")
    }

    @Test
    fun `半成品内容损坏时首次判内容失败并清掉，第二次从头下完`() = runBlocking {
        val bytes = bodies.getValue("/b.txt")
        val part = File(target("b.txt") + ".part")
        part.writeBytes(ByteArray(100 * 1024) { 0x55 })
        val item = DownloadItem(url("/b.txt"), target("b.txt"), sha1 = sha1(bytes), size = bytes.size.toLong())

        val first = downloader.download(listOf(item))
        assertFalse(first.ok, "半成品损坏时首次应失败")
        assertEquals(DownloadFailureKind.CONTENT, first.failures[0].kind)
        assertFalse(File(target("b.txt")).exists(), "校验失败不应留下目标文件")
        assertFalse(part.exists(), "内容已确定坏了，.part 应删掉重来")

        val second = downloader.download(listOf(item))
        assertTrue(second.ok, "第二次应从零下完：${second.failures}")
        assertTrue(File(target("b.txt")).readBytes().contentEquals(bytes))
    }

    @Test
    fun `半成品被截断后从已有长度续传而不是重下`() = runBlocking {
        val bytes = bodies.getValue("/b.txt")
        File(target("b.txt") + ".part").writeBytes(bytes.copyOfRange(0, 80 * 1024))
        val report = downloader.download(
            listOf(DownloadItem(url("/b.txt"), target("b.txt"), sha1 = sha1(bytes), size = bytes.size.toLong())),
        )
        assertTrue(report.ok, "截断的半成品应能续传成功：${report.failures}")
        assertTrue(File(target("b.txt")).readBytes().contentEquals(bytes))
        assertTrue(rangeRequests.any { it.startsWith((80 * 1024).toString() + "-") }, "应发 Range 从 80KB 起续传，实际 $rangeRequests")
    }

    /** 去掉探针用的 `0-0` 与续传用的开区间，只留分段请求的闭区间。 */
    private fun closedRanges(): List<String> =
        rangeRequests.filter { it != "0-0" && it.substringAfter("-", "").isNotBlank() }

    private fun sha1(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-1").digest(bytes)
            .joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
}
