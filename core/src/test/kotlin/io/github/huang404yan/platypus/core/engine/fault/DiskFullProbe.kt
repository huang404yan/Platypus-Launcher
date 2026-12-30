package io.github.huang404yan.platypus.core.engine.fault

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import io.github.huang404yan.platypus.core.engine.download.DownloadFailureKind
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.HttpDownloader
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.install.InstallOutcome
import io.github.huang404yan.platypus.core.engine.install.InstallStep
import io.github.huang404yan.platypus.core.engine.install.OneClickInstaller
import io.github.huang404yan.platypus.core.engine.instance.InstallMark
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import io.github.huang404yan.platypus.core.engine.task.FileTaskFailureStore
import io.github.huang404yan.platypus.core.engine.version.ManifestVersion
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.core.platform.fs.AtomicFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

// 真实小卷 ENOSPC 与断电恢复探针（开发期手工任务，不进 check）。
// 只在总容量 <= 256MB 的小卷目录里操作：先写 filler 把卷逼到 ENOSPC，再验证真实代码路径；
// 断电场景由外部真断电（虚拟机硬关机）触发，重启后跑 verify-* 子命令校验。
private const val MAIN = "io.github.huang404yan.platypus.core.engine.fault.DiskFullProbeKt"
private const val MB = 1024L * 1024L
private const val CHUNK = 64 * 1024
private const val BIG_LIBS = 600
private const val PW_INSTALL_LIBS = 3
private const val PW_INSTALL_LIB_BYTES = 4 * 1024 * 1024
private const val POWER_PAYLOAD_SIZE = 8 * 1024 * 1024
private const val POWER_DOWNLOAD_SIZE = 6 * 1024 * 1024

private fun sha1(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }

private fun sha1File(file: File): String? = if (file.isFile) sha1(file.readBytes()) else null

private fun javaBin(): String {
    val exe = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) "java.exe" else "java"
    return File(System.getProperty("java.home"), "bin/$exe").path
}

private fun runChild(vararg args: String): Int {
    val cmd = mutableListOf(javaBin(), "-Dfile.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), MAIN, "child")
    cmd.addAll(args)
    val process = ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.INHERIT).start()
    if (!process.waitFor(120, TimeUnit.SECONDS)) {
        process.destroyForcibly()
        return -1
    }
    return process.exitValue()
}

private fun respond(exchange: HttpExchange, body: ByteArray, delayMs: Long = 2L) {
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
    try {
        exchange.responseBody.use { out ->
            var offset = start
            while (offset <= end) {
                val n = minOf(CHUNK, end - offset + 1)
                out.write(body, offset, n)
                out.flush()
                offset += n
                if (delayMs > 0 && offset <= end) Thread.sleep(delayMs)
            }
        }
    } catch (_: Exception) {
    }
}

private fun stubJava() = object : JavaRuntimeService {
    private val runtime = JavaRuntime(path = "stub-java", majorVersion = 17, vendor = "probe")
    override suspend fun detect(): List<JavaRuntime> = listOf(runtime)
    override suspend fun ensure(major: Int, strings: io.github.huang404yan.platypus.core.engine.i18n.UiStrings, onProgress: (Float) -> Unit): Outcome<JavaRuntime> = Outcome.Ok(runtime)
}

// 把 root 所在卷写到只剩 leaveFree 字节；返回的 filler 删掉即可恢复空间。
private fun fill(root: File, leaveFree: Long): File {
    val filler = File(root, "filler.bin")
    if (filler.exists()) filler.delete()
    var toWrite = root.usableSpace - leaveFree
    if (toWrite <= 0L) return filler
    val buf = ByteArray(1024 * 1024) { 7 }
    FileOutputStream(filler).use { out ->
        var left = toWrite
        while (left > 0L) {
            val n = minOf(buf.size.toLong(), left).toInt()
            out.write(buf, 0, n)
            left -= n
        }
        out.fd.sync()
    }
    return filler
}

private fun powerA(): ByteArray = ByteArray(POWER_PAYLOAD_SIZE) { ((it * 31 + 7) % 251).toByte() }
private fun powerB(): ByteArray = ByteArray(POWER_PAYLOAD_SIZE) { ((it * 17 + 11) % 251).toByte() }
private fun powerDownloadBody(): ByteArray = ByteArray(POWER_DOWNLOAD_SIZE) { ((it * 13 + 5) % 251).toByte() }

private fun powerFailures(tag: String): List<TaskFailure> = (0 until 40).map { i ->
    TaskFailure(TaskKind.OTHER, "pw-$tag", "stage-$tag", "message-$tag-${i}".repeat(20), "cause", "hint", 1000L + i)
}

private fun scenarioDownload(root: File): Boolean {
    val dir = File(root, "download").apply { mkdirs() }
    val body = ByteArray(6 * 1024 * 1024) { ((it * 13 + 5) % 251).toByte() }
    val sha = sha1(body)
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val pool = Executors.newFixedThreadPool(4)
    server.executor = pool
    server.createContext("/big.bin") { ex -> respond(ex, body, 2L) }
    server.start()
    val url = "http://127.0.0.1:${server.address.port}/big.bin"
    var ok = false
    try {
        val filler = fill(root, 1536L * 1024L)
        val target = File(dir, "big.bin")
        val item = DownloadItem(url, target.path, sha1 = sha, size = body.size.toLong())
        val report = runBlocking { HttpDownloader(retries = 0, parallelism = 1).download(listOf(item)) }
        val kind = report.failures.firstOrNull()?.kind
        val part = File(dir, "big.bin.part")
        val partAtFail = if (part.isFile) part.length() else -1L
        val targetAtFail = target.isFile
        val freeAtFail = root.usableSpace
        val failOk = !report.ok && kind == DownloadFailureKind.DISK && partAtFail > 0L && !targetAtFail
        println("[diskfull-probe] mode=download phase=enospc failOk=$failOk kind=$kind partAtFail=$partAtFail targetAtFail=$targetAtFail freeAtFail=$freeAtFail message=${report.failures.firstOrNull()?.reason ?: ""}")
        filler.delete()
        val resumed = runBlocking { HttpDownloader(retries = 0, parallelism = 1).download(listOf(item)) }
        val resumeOk = resumed.ok && sha1File(target) == sha && !part.exists()
        println("[diskfull-probe] mode=download phase=resume resumeOk=$resumeOk targetBytes=${target.length()} failures=${resumed.failures}")
        ok = failOk && resumeOk
    } finally {
        server.stop(0)
        pool.shutdownNow()
        dir.deleteRecursively()
    }
    return ok
}

private fun scenarioAtomic(root: File): Boolean {
    val dir = File(root, "atomic").apply { mkdirs() }
    val target = File(dir, "state.bin")
    val old = "OLD-CONTENT-INTACT".toByteArray()
    val init = AtomicFiles.write(target, old)
    val next = ByteArray(4 * 1024 * 1024) { ((it * 17 + 3) % 251).toByte() }
    val filler = fill(root, 128L * 1024L)
    val res = AtomicFiles.write(target, next)
    val failed = res is Outcome.Failed
    val intact = target.isFile && target.readBytes().contentEquals(old)
    val partLeft = File(dir, "state.bin.part").exists()
    val cause = (res as? Outcome.Failed)?.reason?.cause
    println("[diskfull-probe] mode=atomic phase=enospc failed=$failed intact=$intact partLeft=$partLeft cause=${cause?.javaClass?.simpleName}:${cause?.message}")
    filler.delete()
    val res2 = AtomicFiles.write(target, next)
    val ok2 = res2 is Outcome.Ok && target.readBytes().contentEquals(next) && !File(dir, "state.bin.part").exists()
    println("[diskfull-probe] mode=atomic phase=after-free ok=$ok2")
    dir.deleteRecursively()
    return init is Outcome.Ok && failed && intact && !partLeft && ok2
}

private fun scenarioTaskStore(root: File): Boolean {
    val dir = File(root, "taskstore").apply { mkdirs() }
    val file = File(dir, "task-failures.json")
    val store = FileTaskFailureStore(file)
    val a = (0 until 40).map { i -> TaskFailure(TaskKind.OTHER, "ds-A", "stage-A", "a$i-" + "x".repeat(20_000), "cause", "hint", 1000L + i) }
    val b = (0 until 40).map { i -> TaskFailure(TaskKind.OTHER, "ds-B", "stage-B", "b$i-" + "x".repeat(50_000), "cause", "hint", 1000L + i) }
    store.save(a)
    val loadedA = store.load() == a
    val lenA = file.length()
    val filler = fill(root, 128L * 1024L)
    store.save(b)
    val loadedAfter = store.load()
    val kept = loadedAfter == a && file.length() == lenA
    val partLeft = File(dir, "task-failures.json.part").exists()
    println("[diskfull-probe] mode=taskstore phase=enospc keptOld=$kept loadedSize=${loadedAfter.size} partLeft=$partLeft fileLen=$lenA")
    filler.delete()
    store.save(b)
    val ok2 = store.load() == b && !File(dir, "task-failures.json.part").exists()
    println("[diskfull-probe] mode=taskstore phase=after-free ok=$ok2")
    dir.deleteRecursively()
    return loadedA && kept && !partLeft && ok2
}

private fun verifyInstall(game: File, versionId: String, expectedName: String, expectedLibs: Int): Int {
    return try {
        val gameDir = game.toFsPath()
        val repository: InstanceRepository = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameDir))
        val instances = runBlocking { repository.list() }
        val instance = instances.firstOrNull { it.id == versionId }
            ?: error("实例不在登记表里：" + instances.map { it.id })
        if (instance.name != expectedName) error("实例名不符：${instance.name}")
        if (!instance.registered) error("实例未标记 registered")
        val versionDir = File(game, "versions/$versionId")
        val jsonFile = File(versionDir, "$versionId.json")
        if (!jsonFile.isFile) error("版本 json 不存在")
        val parsed = parseVersionJson(jsonFile.readText(Charsets.UTF_8))
        if (parsed.id != versionId) error("版本 json id 不符：${parsed.id}")
        val clientJar = File(versionDir, "$versionId.jar")
        if (!clientJar.isFile) error("客户端 jar 不存在")
        if (sha1(clientJar.readBytes()) != parsed.downloads?.client?.sha1) error("客户端 jar sha1 不符")
        val libs = parsed.libraries
        if (libs.size != expectedLibs) error("库数量不符：${libs.size}")
        for (lib in libs) {
            val artifact = lib.downloads?.artifact ?: error("库缺少 artifact")
            val rel = artifact.path ?: error("库缺少 path")
            val jar = File(game, "libraries/$rel")
            if (!jar.isFile) error("库 jar 不存在：$rel")
            if (sha1(jar.readBytes()) != artifact.sha1) error("库 sha1 不符：$rel")
        }
        val assetIndex = File(game, "assets/indexes/empty.json")
        if (!(assetIndex.isFile && assetIndex.readText() == "{}")) error("资源索引不对")
        if (InstallMark.isMarked(gameDir.child("versions").child(versionId))) error("安装标记未撤")
        val leftovers = game.walkTopDown().filter { it.isFile && it.name.endsWith(".part") }.toList()
        if (leftovers.isNotEmpty()) error("残留 .part：" + leftovers.map { it.name })
        println("[diskfull-probe] RESTART_OK instance=${instance.id} name=${instance.name} libs=${libs.size} client=${clientJar.length()} parts=0")
        0
    } catch (e: Throwable) {
        println("[diskfull-probe] RESTART_FAIL " + (e.message ?: e.javaClass.simpleName))
        1
    }
}

private fun scenarioInstall(root: File): Boolean {
    val game = File(root, "game").apply { mkdirs() }
    val clientBytes = ByteArray(512 * 1024) { ((it * 31 + 1) % 251).toByte() }
    val libBytes = ByteArray(64 * 1024) { ((it * 17 + 3) % 251).toByte() }
    val emptyBytes = "{}".toByteArray(Charsets.UTF_8)
    val clientSha = sha1(clientBytes)
    val libSha = sha1(libBytes)
    val emptySha = sha1(emptyBytes)
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val pool = Executors.newFixedThreadPool(16)
    server.executor = pool
    val port = server.address.port
    val baseUrl = "http://127.0.0.1:$port"
    val bigLibEntries = (0 until BIG_LIBS).joinToString(",") { i ->
        "{\"name\":\"probe.big:lib$i:1.0\",\"downloads\":{\"artifact\":{\"sha1\":\"$libSha\",\"size\":${libBytes.size},\"url\":\"$baseUrl/big/lib-$i.jar\",\"path\":\"probe/big/lib$i/1.0/lib$i-1.0.jar\"}}}"
    }
    val bigJson = "{\"id\":\"offline-big\",\"type\":\"release\",\"mainClass\":\"net.minecraft.client.main.Main\",\"assets\":\"\"," +
        "\"assetIndex\":{\"id\":\"empty\",\"sha1\":\"$emptySha\",\"size\":2,\"url\":\"$baseUrl/assets/empty.json\"}," +
        "\"downloads\":{\"client\":{\"sha1\":\"$clientSha\",\"size\":${clientBytes.size},\"url\":\"$baseUrl/client.jar\"}}," +
        "\"libraries\":[$bigLibEntries],\"javaVersion\":{\"component\":\"jre17\",\"majorVersion\":17}}"
    server.createContext("/") { exchange ->
        when (exchange.requestURI.path) {
            "/version-big.json" -> respond(exchange, bigJson.toByteArray(Charsets.UTF_8))
            "/client.jar" -> respond(exchange, clientBytes)
            "/lib.jar" -> respond(exchange, libBytes)
            "/assets/empty.json" -> respond(exchange, emptyBytes)
            else -> if (exchange.requestURI.path.startsWith("/big/lib-") && exchange.requestURI.path.endsWith(".jar")) {
                respond(exchange, libBytes)
            } else {
                val body = "not found".toByteArray(Charsets.UTF_8)
                exchange.sendResponseHeaders(404, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }
    }
    server.start()
    val manifest = VersionManifest(versions = listOf(ManifestVersion(id = "offline-big", type = "release", url = "$baseUrl/version-big.json")))
    var ok = false
    try {
        val filler = fill(root, 4L * 1024L * 1024L)
        val stepsFail = mutableListOf<InstallStep>()
        val doneFail = runBlocking {
            OneClickInstaller.install(
                gameDir = game.toFsPath(),
                versionId = "offline-big",
                javaRuntimes = stubJava(),
                instances = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(game.toFsPath())),
                manifest = manifest,
                instanceName = "diskfull-big",
                memoryMb = 1024,
                strings = UiStringsZhCn,
                preferences = DownloadPreferences(),
                onProgress = { stepsFail += it.step },
            )
        }
        val failed = doneFail is Outcome.Failed
        val reason = (doneFail as? Outcome.Failed)?.reason
        val versionDirGone = !File(game, "versions/offline-big").exists()
        val instancesRepo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(game.toFsPath()))
        val registeredAfterFail = runBlocking { instancesRepo.list() }
        val versionParts = if (versionDirGone) 0 else (File(game, "versions/offline-big").walkTopDown().count { it.isFile && it.name.endsWith(".part") })
        val libPartsLeft = game.walkTopDown().count { it.isFile && it.name.endsWith(".part") }
        val diskReason = reason?.message?.contains("写不进磁盘") == true || reason?.message?.contains("check free space") == true
        val cleanupOk = failed && versionDirGone && registeredAfterFail.isEmpty() && versionParts == 0
        println("[diskfull-probe] mode=install phase=enospc failed=$failed cleanupOk=$cleanupOk versionDirGone=$versionDirGone registered=${registeredAfterFail.size} libPartsLeft=$libPartsLeft diskReason=$diskReason step=${reason?.stage} message=${reason?.message}")
        filler.delete()
        val stepsOk = mutableListOf<InstallStep>()
        val started = System.nanoTime()
        val doneOk = runBlocking {
            OneClickInstaller.install(
                gameDir = game.toFsPath(),
                versionId = "offline-big",
                javaRuntimes = stubJava(),
                instances = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(game.toFsPath())),
                manifest = manifest,
                instanceName = "diskfull-big",
                memoryMb = 1024,
                strings = UiStringsZhCn,
                preferences = DownloadPreferences(),
                onProgress = { stepsOk += it.step },
            )
        }
        val elapsed = (System.nanoTime() - started) / 1_000_000
        val ok2 = doneOk is Outcome.Ok && doneOk.value.instance.id == "offline-big"
        val verifyExit = if (ok2) runChild("verify-install", game.path) else -1
        println("[diskfull-probe] mode=install phase=after-free ok=$ok2 elapsedMs=$elapsed verifyExit=$verifyExit steps=${stepsOk.distinct()}")
        if (doneOk is Outcome.Failed) println("[diskfull-probe] install after-free failed: step=${doneOk.reason.stage} message=${doneOk.reason.message}")
        ok = cleanupOk && diskReason && ok2 && verifyExit == 0
    } finally {
        server.stop(0)
        pool.shutdownNow()
    }
    return ok
}

private fun runner(target: File): Int {
    val root = target.absoluteFile
    if (!root.exists() && !root.mkdirs()) {
        println("[diskfull-probe] TARGET_MKDIR_FAILED ${root.path}")
        return 2
    }
    val total = root.totalSpace
    if (total <= 0L || total > 256L * MB) {
        println("[diskfull-probe] SAFETY_REFUSE target=${root.path} totalSpace=$total (must be <= 256MB) ")
        return 2
    }
    root.listFiles()?.forEach { it.deleteRecursively() }
    val total2 = root.totalSpace
    println("[diskfull-probe] target=${root.path} totalSpace=$total2 freeStart=${root.usableSpace} note=real-NTFS-small-volume")
    var allOk = true
    allOk = scenarioDownload(root) && allOk
    allOk = scenarioAtomic(root) && allOk
    allOk = scenarioTaskStore(root) && allOk
    allOk = scenarioInstall(root) && allOk
    println("[diskfull-probe] summary ok=$allOk")
    return if (allOk) 0 else 1
}

private fun powerDownloadLoop(dir: File): Int {
    dir.mkdirs()
    val body = powerDownloadBody()
    val sha = sha1(body)
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val pool = Executors.newFixedThreadPool(4)
    server.executor = pool
    server.createContext("/big.bin") { ex -> respond(ex, body, 100L) }
    server.start()
    try {
        val url = "http://127.0.0.1:${server.address.port}/big.bin"
        val target = File(dir, "big.bin")
        val item = DownloadItem(url, target.path, sha1 = sha, size = body.size.toLong())
        while (true) {
            val report = runBlocking { HttpDownloader(retries = 0, parallelism = 1).download(listOf(item)) }
            if (report.ok) {
                if (target.isFile) target.delete()
            } else {
                println("[diskfull-probe] power-download attempt failed: " + report.failures)
                Thread.sleep(100)
            }
        }
    } finally {
        server.stop(0)
        pool.shutdownNow()
    }
    return 0
}

private class PwInstallFixture(
    val server: HttpServer,
    val pool: ExecutorService,
    val baseUrl: String,
) {
    fun stop() {
        server.stop(0)
        pool.shutdownNow()
    }
}

private fun pwLibBody(index: Int): ByteArray =
    ByteArray(PW_INSTALL_LIB_BYTES) { ((it * (index * 2 + 17) + 3 + index) % 251).toByte() }

private fun pwClientBody(): ByteArray = ByteArray(512 * 1024) { ((it * 31 + 1) % 251).toByte() }

private fun startPwInstallFixture(delayMs: Long): PwInstallFixture {
    val clientBytes = pwClientBody()
    val libBodies = (0 until PW_INSTALL_LIBS).map { pwLibBody(it) }
    val emptyBytes = "{}".toByteArray(Charsets.UTF_8)
    val clientSha = sha1(clientBytes)
    val emptySha = sha1(emptyBytes)
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val pool = Executors.newFixedThreadPool(16)
    server.executor = pool
    val baseUrl = "http://127.0.0.1:${server.address.port}"
    val libEntries = libBodies.mapIndexed { i, b ->
        "{\"name\":\"probe.pw:lib$i:1.0\",\"downloads\":{\"artifact\":{\"sha1\":\"${sha1(b)}\",\"size\":${b.size},\"url\":\"$baseUrl/pw/lib-$i.jar\",\"path\":\"probe/pw/lib$i/1.0/lib$i-1.0.jar\"}}}"
    }.joinToString(",")
    val json = "{\"id\":\"offline-pw\",\"type\":\"release\",\"mainClass\":\"net.minecraft.client.main.Main\",\"assets\":\"\"," +
        "\"assetIndex\":{\"id\":\"empty\",\"sha1\":\"$emptySha\",\"size\":2,\"url\":\"$baseUrl/assets/empty.json\"}," +
        "\"downloads\":{\"client\":{\"sha1\":\"$clientSha\",\"size\":${clientBytes.size},\"url\":\"$baseUrl/client.jar\"}}," +
        "\"libraries\":[$libEntries],\"javaVersion\":{\"component\":\"jre17\",\"majorVersion\":17}}"
    server.createContext("/") { exchange ->
        val path = exchange.requestURI.path
        when {
            path == "/version-pw.json" -> respond(exchange, json.toByteArray(Charsets.UTF_8), 0L)
            path == "/client.jar" -> respond(exchange, clientBytes, delayMs)
            path == "/assets/empty.json" -> respond(exchange, emptyBytes, 0L)
            path.startsWith("/pw/lib-") && path.endsWith(".jar") -> {
                val idx = path.removePrefix("/pw/lib-").removeSuffix(".jar").toIntOrNull() ?: -1
                if (idx in libBodies.indices) {
                    respond(exchange, libBodies[idx], delayMs)
                } else {
                    val body = "not found".toByteArray(Charsets.UTF_8)
                    exchange.sendResponseHeaders(404, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
            }
            else -> {
                val body = "not found".toByteArray(Charsets.UTF_8)
                exchange.sendResponseHeaders(404, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }
    }
    server.start()
    return PwInstallFixture(server, pool, baseUrl)
}

private fun installPw(game: File, baseUrl: String, onStep: (InstallStep) -> Unit): Outcome<InstallOutcome> = runBlocking {
    OneClickInstaller.install(
        gameDir = game.toFsPath(),
        versionId = "offline-pw",
        javaRuntimes = stubJava(),
        instances = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(game.toFsPath())),
        manifest = VersionManifest(versions = listOf(ManifestVersion(id = "offline-pw", type = "release", url = "$baseUrl/version-pw.json"))),
        instanceName = "pw-install",
        memoryMb = 1024,
        strings = UiStringsZhCn,
        preferences = DownloadPreferences(),
        onProgress = { onStep(it.step) },
    )
}

private fun childMain(args: List<String>): Int = when (args.getOrNull(0)) {
    "verify-install" -> verifyInstall(File(args[1]), "offline-big", "diskfull-big", BIG_LIBS)
    "verify-pw-install" -> verifyInstall(File(args[1]), "offline-pw", "pw-install", PW_INSTALL_LIBS)
    "power-install" -> {
        val game = File(args[1]).apply { mkdirs() }
        val fixture = startPwInstallFixture(60L)
        try {
            val steps = mutableListOf<InstallStep>()
            val outcome = installPw(game, fixture.baseUrl) { steps += it }
            when (outcome) {
                is Outcome.Failed -> {
                    println("[diskfull-probe] power-install failed step=${outcome.reason.stage} message=${outcome.reason.message}")
                    3
                }
                Outcome.Cancelled -> {
                    println("[diskfull-probe] power-install cancelled")
                    4
                }
                is Outcome.Ok -> {
                    println("[diskfull-probe] power-install completed before cut steps=${steps.distinct()}")
                    0
                }
            }
        } finally {
            fixture.stop()
        }
    }
    "inspect-pw-install" -> {
        val game = File(args[1])
        val versionDir = File(game, "versions/offline-pw")
        val gameDirPath = game.toFsPath()
        val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameDirPath))
        val ids = runBlocking { repo.list().map { it.id } }
        val marked = InstallMark.isMarked(gameDirPath.child("versions").child("offline-pw"))
        val libsPresent = (0 until PW_INSTALL_LIBS).count { i ->
            File(game, "libraries/probe/pw/lib$i/1.0/lib$i-1.0.jar").isFile
        }
        val parts = game.walkTopDown().filter { it.isFile && it.name.endsWith(".part") }
            .map { it.relativeTo(game).path + ":" + it.length() }.toList()
        println("[diskfull-probe] inspect-pw-install versionDir=${versionDir.isDirectory} json=${File(versionDir, "offline-pw.json").isFile} client=${File(versionDir, "offline-pw.jar").isFile} marked=$marked registered=${ids.size} ids=$ids libsPresent=$libsPresent/$PW_INSTALL_LIBS parts=${parts.size} partDetails=$parts")
        0
    }
    "resume-pw-install" -> {
        val game = File(args[1])
        val fixture = startPwInstallFixture(2L)
        try {
            val steps = mutableListOf<InstallStep>()
            val started = System.nanoTime()
            val outcome = installPw(game, fixture.baseUrl) { steps += it }
            val elapsed = (System.nanoTime() - started) / 1_000_000
            when (outcome) {
                is Outcome.Failed -> {
                    println("[diskfull-probe] resume-pw-install failed elapsedMs=$elapsed step=${outcome.reason.stage} message=${outcome.reason.message}")
                    3
                }
                Outcome.Cancelled -> {
                    println("[diskfull-probe] resume-pw-install cancelled elapsedMs=$elapsed")
                    4
                }
                is Outcome.Ok -> {
                    println("[diskfull-probe] resume-pw-install ok elapsedMs=$elapsed steps=${steps.distinct()}")
                    verifyInstall(game, "offline-pw", "pw-install", PW_INSTALL_LIBS)
                }
            }
        } finally {
            fixture.stop()
        }
    }
    "power-atomic" -> {
        val dir = File(args[1]).apply { mkdirs() }
        val target = File(dir, "state.bin")
        val a = powerA()
        val b = powerB()
        var i = 0
        while (true) {
            val done = AtomicFiles.write(target, if (i % 2 == 0) a else b)
            if (done is Outcome.Failed) { println("[diskfull-probe] power-atomic write failed: " + done.reason.message); return 3 }
            i++
        }
        0
    }
    "verify-power-atomic" -> {
        val dir = File(args[1])
        val target = File(dir, "state.bin")
        val shaA = sha1(powerA())
        val shaB = sha1(powerB())
        val current = sha1File(target)
        if (current != null && current != shaA && current != shaB) {
            println("[diskfull-probe] FAIL power-atomic corrupted sha=$current")
            return 1
        }
        val partLen = File(dir, "state.bin.part").let { if (it.isFile) it.length() else -1L }
        val final = "final-after-powercut".toByteArray()
        val done = AtomicFiles.write(target, final)
        if (done !is Outcome.Ok) return 2
        if (!target.readBytes().contentEquals(final)) return 3
        if (File(dir, "state.bin.part").exists()) return 4
        println("[diskfull-probe] verify power-atomic ok targetAtBoot=${if (current == null) "absent" else if (current == shaA) "A" else "B"} partAtBoot=$partLen")
        0
    }
    "power-download" -> powerDownloadLoop(File(args[1]))
    "verify-power-download" -> {
        val dir = File(args[1])
        val target = File(dir, "big.bin")
        val part = File(dir, "big.bin.part")
        val partAtBoot = if (part.isFile) part.length() else -1L
        val targetAtBoot = if (target.isFile) target.length() else -1L
        val body = powerDownloadBody()
        val sha = sha1(body)
        if (target.isFile && (target.length() != body.size.toLong() || sha1File(target) != sha)) {
            println("[diskfull-probe] FAIL power-download target present but invalid len=${target.length()}")
            return 1
        }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val pool = Executors.newFixedThreadPool(4)
        server.executor = pool
        server.createContext("/big.bin") { ex -> respond(ex, body, 2L) }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/big.bin"
            val item = DownloadItem(url, target.path, sha1 = sha, size = body.size.toLong())
            val first = runBlocking { HttpDownloader(retries = 0, parallelism = 1).download(listOf(item)) }
            var ok = first.ok && sha1File(target) == sha && !part.exists()
            var firstKind: DownloadFailureKind? = null
            if (!ok) {
                firstKind = first.failures.firstOrNull()?.kind
                println("[diskfull-probe] power-download firstAttempt failed kind=$firstKind failures=${first.failures}")
                if (part.exists()) {
                    println("[diskfull-probe] FAIL power-download .part left after first attempt")
                } else {
                    val second = runBlocking { HttpDownloader(retries = 0, parallelism = 1).download(listOf(item)) }
                    ok = second.ok && sha1File(target) == sha && !part.exists()
                    println("[diskfull-probe] power-download secondAttempt ok=$ok failures=${second.failures}")
                }
            }
            println("[diskfull-probe] verify power-download partAtBoot=$partAtBoot targetAtBoot=$targetAtBoot resumedOk=$ok firstKind=$firstKind failures=${first.failures}")
            if (ok) 0 else 2
        } finally {
            server.stop(0)
            pool.shutdownNow()
        }
    }
    "power-taskstore" -> {
        val dir = File(args[1]).apply { mkdirs() }
        val store = FileTaskFailureStore(File(dir, "task-failures.json"))
        val a = powerFailures("A")
        val b = powerFailures("B")
        var i = 0
        while (true) {
            store.save(if (i % 2 == 0) a else b)
            i++
        }
        0
    }
    "verify-power-taskstore" -> {
        val dir = File(args[1])
        val storeFile = File(dir, "task-failures.json")
        val store = FileTaskFailureStore(storeFile)
        val loaded = store.load()
        val titles = loaded.map { it.title }.toSet()
        if (storeFile.isFile && storeFile.length() > 0L && loaded.isEmpty()) {
            println("[diskfull-probe] FAIL power-taskstore file present but loaded empty")
            return 1
        }
        if (titles.isNotEmpty() && titles != setOf("pw-A") && titles != setOf("pw-B")) {
            println("[diskfull-probe] FAIL power-taskstore mixed titles=$titles size=${loaded.size}")
            return 1
        }
        val partLen = File(dir, "task-failures.json.part").let { if (it.isFile) it.length() else -1L }
        val final = powerFailures("FINAL")
        store.save(final)
        if (store.load() != final) return 2
        if (File(dir, "task-failures.json.part").exists()) return 3
        println("[diskfull-probe] verify power-taskstore ok loadedAtBoot=${loaded.size} titles=$titles partAtBoot=$partLen")
        0
    }
    else -> 2
}

fun main(args: Array<String>) {
    if (args.firstOrNull() == "child") exitProcess(childMain(args.drop(1)))
    val target = args.firstOrNull() ?: run {
        println("[diskfull-probe] usage: DiskFullProbeKt <small-volume-target-dir> | child <mode> ...")
        exitProcess(2)
    }
    exitProcess(runner(File(target)))
}
