package io.github.huang404yan.platypus.core.engine.install

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadSource
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.InstallMark
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import io.github.huang404yan.platypus.core.engine.version.ManifestVersion
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 并发一键安装回归：真实 [OneClickInstaller] 走本机 HTTP 源，覆盖用户现场
 * （同 gameDir 同时装 2×26.4.1 + 26.4，其中一个失败/取消）。
 */
class ConcurrentOneClickInstallTest {

    private fun sha1(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun bytes(size: Int, seed: Int): ByteArray = ByteArray(size) { ((it * 31 + seed) % 251).toByte() }

    private fun versionJson(
        id: String,
        base: String,
        clientPath: String,
        clientSha: String,
        clientSize: Int,
        libraries: List<String>,
        emptySha: String,
    ): String =
        "{" +
            "\"id\":\"$id\",\"type\":\"release\",\"mainClass\":\"net.minecraft.client.main.Main\",\"assets\":\"\"," +
            "\"assetIndex\":{\"id\":\"empty\",\"sha1\":\"$emptySha\",\"size\":2,\"url\":\"$base/assets/empty.json\"}," +
            "\"downloads\":{\"client\":{\"sha1\":\"$clientSha\",\"size\":$clientSize,\"url\":\"$base$clientPath\"}}," +
            "\"libraries\":[${libraries.joinToString(",")}],\"javaVersion\":{\"component\":\"jre17\",\"majorVersion\":17}}"

    private fun library(name: String, path: String, url: String, sha: String, size: Int): String =
        "{\"name\":\"$name\",\"downloads\":{\"artifact\":{\"sha1\":\"$sha\",\"size\":$size,\"url\":\"$url\",\"path\":\"$path\"}}}"

    private fun manifest(vararg entries: Pair<String, String>): VersionManifest =
        VersionManifest(versions = entries.map { ManifestVersion(id = it.first, type = "release", url = it.second) })

    private fun okJava(): JavaRuntimeService = object : JavaRuntimeService {
        private val runtime = JavaRuntime(path = "stub-java", majorVersion = 17, vendor = "test")
        override suspend fun detect(): List<JavaRuntime> = listOf(runtime)
        override suspend fun ensure(major: Int, strings: UiStrings, onProgress: (Float) -> Unit): Outcome<JavaRuntime> =
            Outcome.Ok(runtime)
    }

    private fun failingJava(): JavaRuntimeService = object : JavaRuntimeService {
        private val runtime = JavaRuntime(path = "stub-java", majorVersion = 17, vendor = "test")
        override suspend fun detect(): List<JavaRuntime> = throw IOException("模拟 Java 探测失败")
        override suspend fun ensure(major: Int, strings: UiStrings, onProgress: (Float) -> Unit): Outcome<JavaRuntime> =
            Outcome.Ok(runtime)
    }

    private fun blockingJava(entered: CompletableDeferred<Unit>, gate: CompletableDeferred<Unit>): JavaRuntimeService =
        object : JavaRuntimeService {
            private val runtime = JavaRuntime(path = "stub-java", majorVersion = 17, vendor = "test")
            override suspend fun detect(): List<JavaRuntime> {
                entered.complete(Unit)
                gate.await()
                return listOf(runtime)
            }
            override suspend fun ensure(major: Int, strings: UiStrings, onProgress: (Float) -> Unit): Outcome<JavaRuntime> =
                Outcome.Ok(runtime)
        }

    /** 本地回环 HTTP 源；[onRequest] 可卡住某个文件的响应，[overrideHandler] 可发半截响应。 */
    private class LocalServer(
        private val routesFor: (String) -> Map<String, ByteArray>,
        private val onRequest: (String) -> Unit = {},
        private val overrideHandler: ((HttpExchange, String) -> Boolean)? = null,
    ) : AutoCloseable {
        private val pool = Executors.newFixedThreadPool(24)
        private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val baseUrl: String = "http://127.0.0.1:${server.address.port}"
        private val routes: Map<String, ByteArray> = routesFor(baseUrl)

        init {
            server.executor = pool
            server.createContext("/") { exchange ->
                val path = exchange.requestURI.path
                try {
                    onRequest(path)
                    if (overrideHandler != null && overrideHandler.invoke(exchange, path)) return@createContext
                    val body = routes[path]
                    if (body == null) {
                        val miss = "not found".toByteArray(Charsets.UTF_8)
                        exchange.sendResponseHeaders(404, miss.size.toLong())
                        exchange.responseBody.use { it.write(miss) }
                    } else {
                        respond(exchange, body)
                    }
                } catch (_: Exception) {
                    try { exchange.close() } catch (_: Exception) {}
                }
            }
            server.start()
        }

        private fun respond(exchange: HttpExchange, body: ByteArray) {
            exchange.responseHeaders.add("Accept-Ranges", "bytes")
            val range = exchange.requestHeaders.getFirst("Range")
            var start = 0
            var end = body.size - 1
            var code = 200
            if (range != null && range.startsWith("bytes=")) {
                val spec = range.removePrefix("bytes=")
                val s = spec.substringBefore("-").trim().toLongOrNull()
                val eText = spec.substringAfter("-", "").trim()
                val e = if (eText.isEmpty()) body.size - 1L else eText.toLongOrNull() ?: -1L
                if (s != null && e >= 0 && s < body.size) {
                    start = s.toInt()
                    end = minOf(e, body.size - 1L).toInt()
                    code = 206
                    exchange.responseHeaders.add("Content-Range", "bytes $start-$end/${body.size}")
                }
            }
            exchange.sendResponseHeaders(code, (end - start + 1).toLong())
            exchange.responseBody.use { it.write(body, start, end - start + 1) }
        }

        override fun close() {
            server.stop(0)
            pool.shutdownNow()
        }
    }

    /** 发半截响应后立刻断 TCP：让客户端马上读到提前 EOF（而不是等 Content-Length 读超时）。 */
    private class RawPartialServer(private val partial: ByteArray, private val fullSize: Int) : AutoCloseable {
        private val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        val baseUrl: String = "http://127.0.0.1:${server.localPort}"
        private val thread = Thread {
            while (!server.isClosed) {
                try {
                    val socket = server.accept()
                    Thread {
                        try {
                            val input = socket.getInputStream()
                            var tail = 0
                            while (true) {
                                val b = input.read()
                                if (b < 0) break
                                tail = (tail shl 8) or b
                                if (tail == 0x0D0A0D0A) break
                            }
                            val head = ("HTTP/1.1 200 OK\r\nContent-Length: $fullSize\r\nConnection: close\r\n\r\n")
                                .toByteArray(Charsets.ISO_8859_1)
                            val out = socket.getOutputStream()
                            out.write(head)
                            out.write(partial)
                            out.flush()
                        } catch (_: Exception) {
                        } finally {
                            try { socket.close() } catch (_: Exception) {}
                        }
                    }.apply { isDaemon = true; start() }
                } catch (_: Exception) {
                    break
                }
            }
        }.apply { isDaemon = true; start() }

        override fun close() {
            try { server.close() } catch (_: Exception) {}
        }
    }

    private fun tempDir(): File = Files.createTempDirectory("platypus-concurrent-install-").toFile()

    private fun deleteTree(dir: File) {
        if (dir.exists()) dir.deleteRecursively()
    }

    private fun assertValidInstance(gameDir: File, instance: Instance) {
        val versionDir = File(gameDir, "versions/${instance.id}")
        assertTrue(versionDir.isDirectory, "版本目录不存在：${versionDir.path}")
        val json = File(versionDir, "${instance.id}.json")
        assertTrue(json.isFile, "版本 json 不存在：${json.path}")
        val parsed = parseVersionJson(json.readText(Charsets.UTF_8))
        assertEquals(instance.id, parsed.id, "版本 json id 不对")
        val clientJar = File(versionDir, "${instance.id}.jar")
        assertTrue(clientJar.isFile, "客户端 jar 不存在：${clientJar.path}")
        assertEquals(parsed.downloads?.client?.sha1, sha1(clientJar.readBytes()), "客户端 jar 校验失败")
        assertFalse(InstallMark.isMarked(gameDir.toFsPath().child("versions").child(instance.id)), "安装标记未撤")
        val leftovers = versionDir.walkTopDown().filter { it.isFile && it.name.endsWith(".part") }.toList()
        assertTrue(leftovers.isEmpty(), "版本目录里残留 .part：${leftovers.map { it.name }}")
    }

    private fun baseRoutes(
        baseUrl: String,
        clients: Map<String, ByteArray>,
        versions: List<String>,
        libBytes: ByteArray,
        emptyBytes: ByteArray,
    ): Map<String, ByteArray> {
        val libItem = library("probe:lib:1.0", "probe/lib/1.0/lib-1.0.jar", "$baseUrl/lib.jar", sha1(libBytes), libBytes.size)
        val out = mutableMapOf<String, ByteArray>()
        out["/lib.jar"] = libBytes
        out["/assets/empty.json"] = emptyBytes
        for (id in versions) {
            val client = clients.getValue(id)
            val json = versionJson(
                id = id,
                base = baseUrl,
                clientPath = "/client-$id.jar",
                clientSha = sha1(client),
                clientSize = client.size,
                libraries = listOf(libItem),
                emptySha = sha1(emptyBytes),
            )
            out["/$id.json"] = json.toByteArray(Charsets.UTF_8)
            out["/client-$id.jar"] = client
        }
        return out
    }

    private suspend fun install(
        gameDir: FsPath,
        versionId: String,
        java: JavaRuntimeService,
        repo: JsonInstanceRepository,
        manifest: VersionManifest,
    ): Outcome<InstallOutcome> = OneClickInstaller.install(
        gameDir = gameDir,
        versionId = versionId,
        javaRuntimes = java,
        instances = repo,
        manifest = manifest,
        duplicateIfExists = true,
        strings = UiStringsZhCn,
        // 测试源都在本机 127.0.0.1：必须用 AUTO 保持调用方给的顺序，默认的镜像优先会把
        // BMCLAPI 官方镜像排到本机地址前面，离线/受限机器上会先卡在外部连接超时。
        preferences = DownloadPreferences(source = DownloadSource.AUTO),
    )

    @Test
    fun `并发装两个同版本与另一版本_一个失败_其它目录和登记都在`() = runBlocking {
        val root = tempDir()
        val gameDirFile = File(root, "game").apply { mkdirs() }
        val gameDir = gameDirFile.toFsPath()
        val libBytes = bytes(80_000, 3)
        val emptyBytes = "{}".toByteArray(Charsets.UTF_8)
        val client2641 = bytes(300_000, 1)
        val client264 = bytes(420_000, 7)
        val slowStarted = CountDownLatch(1)
        val releaseSlow = CountDownLatch(1)
        val seenPaths = java.util.Collections.synchronizedList(mutableListOf<String>())
        val server = LocalServer(
            routesFor = { baseUrl ->
                baseRoutes(
                    baseUrl = baseUrl,
                    clients = mapOf("26.4.1" to client2641, "26.4" to client264),
                    versions = listOf("26.4.1", "26.4"),
                    libBytes = libBytes,
                    emptyBytes = emptyBytes,
                )
            },
            onRequest = { path ->
                seenPaths.add(path)
                if (path == "/client-26.4.jar") {
                    slowStarted.countDown()
                    releaseSlow.await(15, TimeUnit.SECONDS)
                }
            },
        )
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameDir))
            val mf = manifest(
                "26.4.1" to "${server.baseUrl}/26.4.1.json",
                "26.4" to "${server.baseUrl}/26.4.json",
            )
            val cJob = async(Dispatchers.IO) { install(gameDir, "26.4", okJava(), repo, mf) }
            assertTrue(slowStarted.await(15, TimeUnit.SECONDS), "26.4 的客户端下载没有开始 seen=$seenPaths jobDone=${cJob.isCompleted}")
            val aJob = async(Dispatchers.IO) { install(gameDir, "26.4.1", failingJava(), repo, mf) }
            val bJob = async(Dispatchers.IO) { install(gameDir, "26.4.1", okJava(), repo, mf) }
            val a = aJob.await()
            val b = bJob.await()
            assertTrue(a is Outcome.Failed, "Java 探测失败的 26.4.1 安装应失败：$a")
            assertTrue(b is Outcome.Ok, "26.4.1 应有一个装成功：$b")
            releaseSlow.countDown()
            val c = cJob.await()
            assertTrue(c is Outcome.Ok, "26.4 应装成功：$c")
            val list = repo.list()
            val bId = (b as Outcome.Ok).value.instance.id
            val cId = (c as Outcome.Ok).value.instance.id
            assertEquals(setOf(bId, cId), list.map { it.id }.toSet(), "登记表应正好有两条")
            assertEquals(2, list.size)
            for (instance in list) assertValidInstance(gameDirFile, instance)
            val versionsRoot = File(gameDirFile, "versions")
            val onDisk = versionsRoot.listFiles().orEmpty().filter { it.isDirectory }.map { it.name }.toSet()
            assertEquals(setOf(bId, cId), onDisk, "versions/ 下不应留下没登记的半成品目录")
            val libFile = File(gameDirFile, "libraries/probe/lib/1.0/lib-1.0.jar")
            assertTrue(libFile.isFile, "共享库应保留")
            assertEquals(sha1(libBytes), sha1(libFile.readBytes()), "共享库内容不对")
            assertTrue(File(gameDirFile, "assets/indexes/empty.json").isFile, "资源索引应保留")
        } finally {
            releaseSlow.countDown()
            server.close()
            deleteTree(root)
        }
    }

    @Test
    fun `并发装两个同版本都成功_复制成两个不同目录且都登记`() = runBlocking {
        val root = tempDir()
        val gameDirFile = File(root, "game").apply { mkdirs() }
        val gameDir = gameDirFile.toFsPath()
        val libBytes = bytes(60_000, 5)
        val emptyBytes = "{}".toByteArray(Charsets.UTF_8)
        val client = bytes(280_000, 9)
        val server = LocalServer(
            routesFor = { baseUrl ->
                baseRoutes(
                    baseUrl = baseUrl,
                    clients = mapOf("28.0" to client),
                    versions = listOf("28.0"),
                    libBytes = libBytes,
                    emptyBytes = emptyBytes,
                )
            },
        )
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameDir))
            val mf = manifest("28.0" to "${server.baseUrl}/28.0.json")
            val first = async(Dispatchers.IO) { install(gameDir, "28.0", okJava(), repo, mf) }
            val second = async(Dispatchers.IO) { install(gameDir, "28.0", okJava(), repo, mf) }
            val one = first.await()
            val two = second.await()
            assertTrue(one is Outcome.Ok, "第一次 28.0 安装应成功：$one")
            assertTrue(two is Outcome.Ok, "第二次 28.0 安装应成功：$two")
            val list = repo.list()
            assertEquals(setOf("28.0", "28.0_2"), list.map { it.id }.toSet(), "同版本并发安装应各自登记")
            assertEquals(2, list.size)
            for (instance in list) assertValidInstance(gameDirFile, instance)
            val onDisk = File(gameDirFile, "versions").listFiles().orEmpty()
                .filter { it.isDirectory }.map { it.name }.toSet()
            assertEquals(setOf("28.0", "28.0_2"), onDisk)
        } finally {
            server.close()
            deleteTree(root)
        }
    }

    @Test
    fun `取消只删本次自建版本目录_其它任务目录与共享库保留`() = runBlocking {
        val root = tempDir()
        val gameDirFile = File(root, "game").apply { mkdirs() }
        val gameDir = gameDirFile.toFsPath()
        val libBytes = bytes(70_000, 11)
        val emptyBytes = "{}".toByteArray(Charsets.UTF_8)
        val client271 = bytes(200_000, 13)
        val client272 = bytes(260_000, 17)
        val slowStarted = CountDownLatch(1)
        val releaseSlow = CountDownLatch(1)
        val server = LocalServer(
            routesFor = { baseUrl ->
                baseRoutes(
                    baseUrl = baseUrl,
                    clients = mapOf("27.1" to client271, "27.2" to client272),
                    versions = listOf("27.1", "27.2"),
                    libBytes = libBytes,
                    emptyBytes = emptyBytes,
                )
            },
            onRequest = { path ->
                if (path == "/client-27.2.jar") {
                    slowStarted.countDown()
                    releaseSlow.await(15, TimeUnit.SECONDS)
                }
            },
        )
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameDir))
            val mf = manifest(
                "27.1" to "${server.baseUrl}/27.1.json",
                "27.2" to "${server.baseUrl}/27.2.json",
            )
            val otherJob = async(Dispatchers.IO) { install(gameDir, "27.2", okJava(), repo, mf) }
            assertTrue(slowStarted.await(15, TimeUnit.SECONDS), "27.2 的客户端下载没有开始")
            val entered = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            val cancelJob = launch(Dispatchers.IO) {
                install(gameDir, "27.1", blockingJava(entered, gate), repo, mf)
            }
            entered.await()
            assertTrue(File(gameDirFile, "versions/27.1/27.1.json").isFile, "取消前 27.1 的 json 应已写好")
            cancelJob.cancelAndJoin()
            assertTrue(cancelJob.isCancelled, "27.1 任务应被取消")
            assertFalse(File(gameDirFile, "versions/27.1").exists(), "取消后本次新建的 27.1 版本目录应被删掉")
            releaseSlow.countDown()
            val other = otherJob.await()
            assertTrue(other is Outcome.Ok, "27.2 应装成功：$other")
            val list = repo.list()
            assertEquals(listOf("27.2"), list.map { it.id }, "只应登记没被取消的那条")
            assertValidInstance(gameDirFile, list.single())
            val libFile = File(gameDirFile, "libraries/probe/lib/1.0/lib-1.0.jar")
            assertTrue(libFile.isFile, "取消不应删共享库")
            assertEquals(sha1(libBytes), sha1(libFile.readBytes()))
            assertTrue(File(gameDirFile, "assets/indexes/empty.json").isFile, "取消不应删共享资源")
            assertEquals(setOf("27.2"), File(gameDirFile, "versions").listFiles().orEmpty()
                .filter { it.isDirectory }.map { it.name }.toSet())
        } finally {
            releaseSlow.countDown()
            server.close()
            deleteTree(root)
        }
    }

    @Test
    fun `失败清理自己下载的_part_共享目录其它文件保留`() = runBlocking {
        val root = tempDir()
        val gameDirFile = File(root, "game").apply { mkdirs() }
        val gameDir = gameDirFile.toFsPath()
        val libBytes = bytes(64_000, 19)
        val emptyBytes = "{}".toByteArray(Charsets.UTF_8)
        val client = bytes(180_000, 23)
        val partialBytes = bytes(40_000, 29)
        val fullPartial = ByteArray(partialBytes.size * 2) { 7 }
        val partialServer = RawPartialServer(partialBytes, fullPartial.size)
        val server = LocalServer(
            routesFor = { baseUrl ->
                val goodLib = library("probe:lib:1.0", "probe/lib/1.0/lib-1.0.jar", "$baseUrl/lib.jar", sha1(libBytes), libBytes.size)
                val badLib = library("probe:partial:1.0", "probe/partial/1.0/partial-1.0.jar", "${partialServer.baseUrl}/partial.jar", sha1(fullPartial), fullPartial.size)
                val json = versionJson(
                    id = "27.3",
                    base = baseUrl,
                    clientPath = "/client-27.3.jar",
                    clientSha = sha1(client),
                    clientSize = client.size,
                    libraries = listOf(goodLib, badLib),
                    emptySha = sha1(emptyBytes),
                )
                mapOf(
                    "/27.3.json" to json.toByteArray(Charsets.UTF_8),
                    "/client-27.3.jar" to client,
                    "/lib.jar" to libBytes,
                    "/assets/empty.json" to emptyBytes,
                )
            },
        )
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameDir))
            val mf = manifest("27.3" to "${server.baseUrl}/27.3.json")
            val result = install(gameDir, "27.3", okJava(), repo, mf)
            assertTrue(result is Outcome.Failed, "半截下载应让安装失败：$result")
            val part = File(gameDirFile, "libraries/probe/partial/1.0/partial-1.0.jar.part")
            assertFalse(part.exists(), "失败安装自己新建的共享库 .part 应清掉")
            val libFile = File(gameDirFile, "libraries/probe/lib/1.0/lib-1.0.jar")
            assertTrue(libFile.isFile, "共享库里已下好的文件应保留")
            assertEquals(sha1(libBytes), sha1(libFile.readBytes()))
            assertTrue(File(gameDirFile, "assets/indexes/empty.json").isFile, "共享资源索引应保留")
            assertFalse(File(gameDirFile, "versions/27.3").exists(), "失败任务新建的版本目录应整棵删掉")
            assertTrue(repo.list().isEmpty(), "失败任务不应登记实例")
        } finally {
            partialServer.close()
            server.close()
            deleteTree(root)
        }
    }
}
