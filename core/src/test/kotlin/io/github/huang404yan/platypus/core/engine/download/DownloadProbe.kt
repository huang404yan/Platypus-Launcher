package io.github.huang404yan.platypus.core.engine.download

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.Executors
import kotlin.system.exitProcess

/**
 * 并发下载基线探针：本地 HttpServer 供 24 个 1 MiB 文件，按 1 / 4 / 16 / 64 并发各跑若干遍，
 * 打印每遍与中位数耗时/吞吐。只用于 D 维性能基线记录，不设阈值、不进 check。
 */
private const val FILE_COUNT = 24
private const val FILE_SIZE = 1024 * 1024
private const val CHUNK = 64 * 1024
private const val CHUNK_DELAY_MS = 2L

private fun sha1(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-1").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
}

private fun send(exchange: HttpExchange, body: ByteArray) {
    exchange.sendResponseHeaders(200, body.size.toLong())
    try {
        exchange.responseBody.use { out ->
            var offset = 0
            while (offset < body.size) {
                val end = minOf(offset + CHUNK, body.size)
                out.write(body, offset, end - offset)
                offset = end
                if (offset < body.size) Thread.sleep(CHUNK_DELAY_MS)
            }
        }
    } catch (_: Exception) {
        // 探针不关心客户端提前断开
    }
}

private fun median(values: List<Double>): Double {
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
}

fun main(args: Array<String>) {
    val passes = args.getOrNull(0)?.toIntOrNull() ?: 5
    val body = ByteArray(FILE_SIZE) { (it % 251).toByte() }
    val sha = sha1(body)
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.executor = Executors.newFixedThreadPool(64)
    server.createContext("/") { exchange ->
        val path = exchange.requestURI.path
        if (path.startsWith("/file-") && path.endsWith(".bin")) send(exchange, body)
        else {
            val bytes = "not found".toByteArray()
            exchange.sendResponseHeaders(404, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
    }
    server.start()
    val port = server.address.port
    val base = "http://127.0.0.1:$port"
    var allOk = true
    try {
        println("[download-probe] files=$FILE_COUNT fileMiB=1 passes=$passes defaultParallelism=${HttpDownloader.DEFAULT_PARALLELISM}")
        for (concurrency in listOf(1, 4, 16, 64)) {
            val times = mutableListOf<Double>()
            val throughputs = mutableListOf<Double>()
            for (pass in 1..passes) {
                val dir: File = Files.createTempDirectory("platypus-download-probe-").toFile()
                try {
                    val items = (0 until FILE_COUNT).map { index ->
                        DownloadItem(
                            url = "$base/file-$index.bin",
                            target = File(dir, "file-$index.bin").path,
                            sha1 = sha,
                            size = FILE_SIZE.toLong(),
                        )
                    }
                    val downloader = HttpDownloader(parallelism = concurrency, retries = 0)
                    val started = System.nanoTime()
                    val report = runBlocking { downloader.download(items) }
                    val elapsedMs = (System.nanoTime() - started) / 1_000_000.0
                    val ok = report.ok && items.all { File(it.target).length() == FILE_SIZE.toLong() }
                    if (!ok) allOk = false
                    val totalMiB = FILE_COUNT.toDouble()
                    val throughput = totalMiB / (elapsedMs / 1000.0)
                    times += elapsedMs
                    throughputs += throughput
                    println("[download-probe] concurrency=$concurrency pass=$pass elapsedMs=%.1f throughputMiBps=%.2f ok=%s failures=%d".format(elapsedMs, throughput, ok, report.failures.size))
                } finally {
                    dir.deleteRecursively()
                }
            }
            println("[download-probe] summary concurrency=$concurrency medianMs=%.1f minMs=%.1f maxMs=%.1f medianThroughputMiBps=%.2f".format(median(times), times.min(), times.max(), median(throughputs)))
        }
    } finally {
        server.stop(0)
        (server.executor as? java.util.concurrent.ExecutorService)?.shutdownNow()
    }
    exitProcess(if (allOk) 0 else 1)
}
