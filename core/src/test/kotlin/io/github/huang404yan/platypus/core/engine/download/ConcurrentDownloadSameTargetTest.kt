package io.github.huang404yan.platypus.core.engine.download

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 同一目标文件被两个下载器同时下载：只真正写一次，后来者校验通过后直接复用。 */
class ConcurrentDownloadSameTargetTest {

    private fun sha1(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }

    private class SlowServer(
        private val big: ByteArray,
        private val small1: ByteArray,
        private val small2: ByteArray,
    ) : AutoCloseable {
        private val pool = Executors.newFixedThreadPool(8)
        private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val baseUrl: String = "http://127.0.0.1:${server.address.port}"
        val hits = ConcurrentHashMap<String, AtomicInteger>()
        val bothArrived = AtomicBoolean(false)
        private val parallelLatch = CountDownLatch(2)

        init {
            server.executor = pool
            server.createContext("/") { exchange ->
                val path = exchange.requestURI.path
                hits.computeIfAbsent(path) { AtomicInteger(0) }.incrementAndGet()
                try {
                    when (path) {
                        "/big.bin" -> {
                            exchange.sendResponseHeaders(200, big.size.toLong())
                            exchange.responseBody.use { out ->
                                var off = 0
                                while (off < big.size) {
                                    val n = minOf(64 * 1024, big.size - off)
                                    out.write(big, off, n)
                                    out.flush()
                                    off += n
                                    Thread.sleep(12)
                                }
                            }
                        }
                        "/p1.bin" -> {
                            parallelLatch.countDown()
                            if (parallelLatch.await(5, TimeUnit.SECONDS)) bothArrived.set(true)
                            exchange.sendResponseHeaders(200, small1.size.toLong())
                            exchange.responseBody.use { it.write(small1) }
                        }
                        "/p2.bin" -> {
                            parallelLatch.countDown()
                            if (parallelLatch.await(5, TimeUnit.SECONDS)) bothArrived.set(true)
                            exchange.sendResponseHeaders(200, small2.size.toLong())
                            exchange.responseBody.use { it.write(small2) }
                        }
                        else -> {
                            exchange.sendResponseHeaders(404, -1)
                            exchange.close()
                        }
                    }
                } catch (_: Exception) {
                    try { exchange.close() } catch (_: Exception) {}
                }
            }
            server.start()
        }

        override fun close() {
            server.stop(0)
            pool.shutdownNow()
        }
    }

    @Test
    fun `两个下载器并发下同一目标_只写一次且sha1通过`() = runBlocking {
        val root = Files.createTempDirectory("platypus-download-lock-").toFile()
        val big = ByteArray(1024 * 1024) { ((it * 37 + 11) % 251).toByte() }
        val server = SlowServer(big, ByteArray(0), ByteArray(0))
        try {
            val target = File(root, "out/target.bin")
            val item = DownloadItem(
                url = "${server.baseUrl}/big.bin",
                target = target.path,
                sha1 = sha1(big),
                size = big.size.toLong(),
            )
            val d1 = HttpDownloader(parallelism = 1, retries = 0)
            val d2 = HttpDownloader(parallelism = 1, retries = 0)
            val (r1, r2) = coroutineScope {
                val j1 = async(Dispatchers.IO) { d1.download(listOf(item)) }
                val j2 = async(Dispatchers.IO) { d2.download(listOf(item)) }
                j1.await() to j2.await()
            }
            assertTrue(r1.ok && r1.succeeded == 1, "第一个下载应成功：$r1")
            assertTrue(r2.ok && r2.succeeded == 1, "第二个下载应成功复用：$r2")
            assertEquals(1, server.hits["/big.bin"]?.get(), "同一目标只应真正下载一次")
            assertTrue(target.isFile)
            assertEquals(sha1(big), sha1(target.readBytes()), "目标文件不应被并发写坏")
            assertFalse(File(target.path + ".part").exists(), "不应残留 .part")
        } finally {
            server.close()
            root.deleteRecursively()
        }
    }

    @Test
    fun `不同目标仍并行下载_没有被同一把锁串起来`() = runBlocking {
        val root = Files.createTempDirectory("platypus-download-parallel-").toFile()
        val p1 = ByteArray(16 * 1024) { 1 }
        val p2 = ByteArray(16 * 1024) { 2 }
        val server = SlowServer(ByteArray(0), p1, p2)
        try {
            val t1 = File(root, "out/p1.bin")
            val t2 = File(root, "out/p2.bin")
            val i1 = DownloadItem(url = "${server.baseUrl}/p1.bin", target = t1.path, sha1 = sha1(p1), size = p1.size.toLong())
            val i2 = DownloadItem(url = "${server.baseUrl}/p2.bin", target = t2.path, sha1 = sha1(p2), size = p2.size.toLong())
            val d = HttpDownloader(parallelism = 2, retries = 0)
            val report = coroutineScope {
                val j1 = async(Dispatchers.IO) { d.download(listOf(i1)) }
                val j2 = async(Dispatchers.IO) { d.download(listOf(i2)) }
                j1.await() to j2.await()
            }
            assertTrue(report.first.ok && report.second.ok, "两个不同目标都应下载成功")
            assertTrue(server.bothArrived.get(), "两个不同目标应同时到达服务器（没有被同一把锁串行）")
            assertEquals(sha1(p1), sha1(t1.readBytes()))
            assertEquals(sha1(p2), sha1(t2.readBytes()))
        } finally {
            server.close()
            root.deleteRecursively()
        }
    }
}
