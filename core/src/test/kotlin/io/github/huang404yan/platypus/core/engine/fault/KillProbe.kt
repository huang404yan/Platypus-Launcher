package io.github.huang404yan.platypus.core.engine.fault

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.task.FileTaskFailureStore
import io.github.huang404yan.platypus.core.platform.fs.AtomicFiles
import kotlinx.coroutines.runBlocking
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import kotlin.system.exitProcess

// 真实杀进程恢复探针：runner 起子 JVM 写入/下载/存失败表，等到半成品出现后 destroyForcibly（TerminateProcess，
// 不等同于断电），再由新子 JVM 验证原子性、续传与读回。只在临时目录操作，不进 check。
private const val PAYLOAD_SIZE = 8 * 1024 * 1024
private const val DOWNLOAD_SIZE = 4 * 1024 * 1024
private const val CHUNK = 64 * 1024
private const val MAIN = "io.github.huang404yan.platypus.core.engine.fault.KillProbeKt"

private fun sha1(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }

private fun sha1File(file: File): String? = if (file.isFile) sha1(file.readBytes()) else null

private fun javaBin(): String {
    val exe = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) "java.exe" else "java"
    return File(System.getProperty("java.home"), "bin/$exe").path
}

private fun childProcess(vararg args: String, inherit: Boolean): Process {
    val cmd = mutableListOf(javaBin(), "-Dfile.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), MAIN, "child")
    cmd.addAll(args)
    val builder = ProcessBuilder(cmd)
    if (inherit) {
        builder.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.INHERIT)
    } else {
        builder.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD)
    }
    return builder.start()
}

private fun runChild(vararg args: String): Int {
    val process = childProcess(*args, inherit = true)
    if (!process.waitFor(90, TimeUnit.SECONDS)) {
        process.destroyForcibly()
        return -1
    }
    return process.exitValue()
}

private fun waitForPart(dir: File, name: String, minBytes: Long, timeoutMs: Long): Boolean {
    val part = File(dir, name)
    val deadline = System.nanoTime() + timeoutMs * 1_000_000L
    while (System.nanoTime() < deadline) {
        if (part.isFile && part.length() >= minBytes) return true
        Thread.sleep(2)
    }
    return false
}

private fun bodyA(round: Int): ByteArray = ByteArray(PAYLOAD_SIZE) { ((it * 31 + round * 7 + 3) % 251).toByte() }
private fun bodyB(round: Int): ByteArray = ByteArray(PAYLOAD_SIZE) { ((it * 17 + round * 11 + 5) % 251).toByte() }

private fun probeAtomic(base: File, round: Int): Boolean {
    val dir = File(base, "atomic-$round").apply { mkdirs() }
    val a = bodyA(round)
    val b = bodyB(round)
    val shaA = sha1(a)
    val shaB = sha1(b)
    val process = childProcess("atomic-write", dir.path, round.toString(), inherit = false)
    val sawPart = waitForPart(dir, "state.bin.part", 1L, 3_000)
    if (Random.nextBoolean()) Thread.sleep(1)
    val killed = process.destroyForcibly().waitFor(5, TimeUnit.SECONDS)
    val code = if (process.isAlive) -2 else process.exitValue()
    val verify = runChild("verify-atomic", dir.path, shaA, shaB)
    val ok = killed && verify == 0
    println("[kill-probe] mode=atomic round=$round sawPart=$sawPart killed=$killed childExit=$code verifyExit=$verify ok=$ok")
    dir.deleteRecursively()
    return ok
}

private fun respond(exchange: HttpExchange, body: ByteArray) {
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
    try {
        exchange.responseBody.use { out ->
            var offset = start
            while (offset <= end) {
                val n = minOf(CHUNK, end - offset + 1)
                out.write(body, offset, n)
                out.flush()
                offset += n
                if (offset <= end) Thread.sleep(3)
            }
        }
    } catch (_: Exception) {
    }
}

private fun probeDownload(base: File, round: Int, url: String, sha: String): Boolean {
    val dir = File(base, "download-$round").apply { mkdirs() }
    val target = File(dir, "big.bin")
    val process = childProcess("download", dir.path, url, sha, DOWNLOAD_SIZE.toString(), inherit = false)
    val sawPart = waitForPart(dir, "big.bin.part", DOWNLOAD_SIZE / 4L, 10_000)
    val killed = process.destroyForcibly().waitFor(5, TimeUnit.SECONDS)
    val code = if (process.isAlive) -2 else process.exitValue()
    val partLen = File(dir, "big.bin.part").let { if (it.isFile) it.length() else -1L }
    val targetExists = target.isFile
    val verify = runChild("resume-download", dir.path, url, sha, DOWNLOAD_SIZE.toString())
    val ok = verify == 0 && (!targetExists || target.length() == DOWNLOAD_SIZE.toLong())
    println("[kill-probe] mode=download round=$round sawPart=$sawPart partAtKill=$partLen targetAtKill=$targetExists killed=$killed childExit=$code verifyExit=$verify ok=$ok")
    dir.deleteRecursively()
    return ok
}

private fun failures(tag: String): List<TaskFailure> = (0 until 40).map { i ->
    TaskFailure(TaskKind.OTHER, "kill-probe-$tag", "stage-$tag", "message-$tag-${i}".repeat(20), "cause", "hint", 1000L + i)
}

private fun probeTaskStore(base: File, round: Int): Boolean {
    val dir = File(base, "store-$round").apply { mkdirs() }
    val storeFile = File(dir, "task-failures.json")
    val process = childProcess("taskstore-loop", dir.path, inherit = false)
    val deadline = System.nanoTime() + 5_000_000_000L
    while (System.nanoTime() < deadline && !(storeFile.isFile && storeFile.length() > 100L)) Thread.sleep(2)
    if (Random.nextBoolean()) Thread.sleep(1)
    val killed = process.destroyForcibly().waitFor(5, TimeUnit.SECONDS)
    val code = if (process.isAlive) -2 else process.exitValue()
    val verify = runChild("verify-taskstore", dir.path)
    val ok = killed && verify == 0
    println("[kill-probe] mode=taskstore round=$round fileExists=${File(dir, "task-failures.json").exists()} killed=$killed childExit=$code verifyExit=$verify ok=$ok")
    dir.deleteRecursively()
    return ok
}

private fun runner(rounds: Int): Int {
    val base = Files.createTempDirectory("platypus-kill-probe-").toFile()
    val source = ByteArray(DOWNLOAD_SIZE) { ((it * 13 + 5) % 251).toByte() }
    val sha = sha1(source)
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val pool = Executors.newFixedThreadPool(8)
    server.executor = pool
    server.createContext("/big.bin") { exchange -> respond(exchange, source) }
    server.start()
    val url = "http://127.0.0.1:${server.address.port}/big.bin"
    var allOk = true
    try {
        println("[kill-probe] rounds=$rounds downloadBytes=$DOWNLOAD_SIZE atomicBytes=$PAYLOAD_SIZE note=destroyForcibly-is-TerminateProcess-not-power-loss")
        for (round in 1..rounds) {
            allOk = probeAtomic(base, round) && allOk
            allOk = probeDownload(base, round, url, sha) && allOk
            allOk = probeTaskStore(base, round) && allOk
        }
    } finally {
        server.stop(0)
        pool.shutdownNow()
        base.deleteRecursively()
    }
    println("[kill-probe] summary rounds=$rounds ok=$allOk")
    return if (allOk) 0 else 1
}

private fun childMain(args: List<String>): Int {
    return when (args.getOrNull(0)) {
        "atomic-write" -> {
            val dir = File(args[1]).apply { mkdirs() }
            val round = args.getOrNull(2)?.toIntOrNull() ?: 0
            val target = File(dir, "state.bin")
            val a = bodyA(round)
            val b = bodyB(round)
            var i = 0
            while (true) {
                val done = AtomicFiles.write(target, if (i % 2 == 0) a else b)
                if (done is io.github.huang404yan.platypus.core.contract.Outcome.Failed) return 3
                i++
            }
            0
        }
        "verify-atomic" -> {
            val dir = File(args[1])
            val target = File(dir, "state.bin")
            val shaA = args[2]
            val shaB = args[3]
            val current = sha1File(target)
            if (current != null && current != shaA && current != shaB) {
                println("[kill-probe] FAIL atomic target mixed/corrupt sha=$current")
                return 1
            }
            val final = "final-after-kill".toByteArray()
            val done = AtomicFiles.write(target, final)
            if (done !is io.github.huang404yan.platypus.core.contract.Outcome.Ok) return 2
            if (!target.readBytes().contentEquals(final)) return 3
            if (File(dir, "state.bin.part").exists()) return 4
            println("[kill-probe] verify atomic ok targetAtKill=${if (current == null) "absent" else if (current == shaA) "A" else "B"}")
            0
        }
        "download" -> {
            val dir = File(args[1])
            val item = DownloadItem(args[2], File(dir, "big.bin").path, sha1 = args[3], size = args[4].toLong())
            val report = runBlocking { HttpDownloader(retries = 0).download(listOf(item)) }
            when { report.ok -> 0; else -> 2 }
        }
        "resume-download" -> {
            val dir = File(args[1])
            val target = File(dir, "big.bin")
            val item = DownloadItem(args[2], target.path, sha1 = args[3], size = args[4].toLong())
            val report = runBlocking { HttpDownloader(retries = 0).download(listOf(item)) }
            if (!report.ok) { println("[kill-probe] FAIL resume ${report.failures}"); return 1 }
            if (sha1File(target) != args[3]) return 2
            if (File(dir, "big.bin.part").exists()) return 3
            println("[kill-probe] verify download ok")
            0
        }
        "taskstore-loop" -> {
            val dir = File(args[1]).apply { mkdirs() }
            val store = FileTaskFailureStore(File(dir, "task-failures.json"))
            val a = failures("A")
            val b = failures("B")
            var i = 0
            while (true) {
                store.save(if (i % 2 == 0) a else b)
                i++
            }
            0
        }
        "verify-taskstore" -> {
            val dir = File(args[1])
            val store = FileTaskFailureStore(File(dir, "task-failures.json"))
            val loaded = store.load()
            val titles = loaded.map { it.title }.toSet()
            val storeFile = File(dir, "task-failures.json")
            if (storeFile.isFile && storeFile.length() > 0L && loaded.isEmpty()) {
                println("[kill-probe] FAIL taskstore file present but loaded empty")
                return 1
            }
            if (titles.isNotEmpty() && titles != setOf("kill-probe-A") && titles != setOf("kill-probe-B")) {
                println("[kill-probe] FAIL taskstore mixed titles=$titles size=${loaded.size}")
                return 1
            }
            val final = failures("FINAL")
            store.save(final)
            if (store.load() != final) return 2
            if (File(dir, "task-failures.json.part").exists()) return 3
            println("[kill-probe] verify taskstore ok loadedAtKill=${loaded.size}")
            0
        }
        else -> 2
    }
}

fun main(args: Array<String>) {
    if (args.firstOrNull() == "child") exitProcess(childMain(args.drop(1)))
    val rounds = args.firstOrNull()?.toIntOrNull() ?: 3
    exitProcess(runner(rounds))
}
