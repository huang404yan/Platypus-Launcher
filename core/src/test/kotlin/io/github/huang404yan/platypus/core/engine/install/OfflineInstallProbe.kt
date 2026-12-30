package io.github.huang404yan.platypus.core.engine.install

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.InstallMark
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.runBlocking
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.system.exitProcess

// 离线一键安装→落盘→新进程读回探针。runner 起本地 HttpServer 供版本 json / 客户端 jar / 库 /
// 空资源索引，真实 OneClickInstaller.install 只走本机 127.0.0.1 与桩 JavaRuntimeService；
// 装完另起子 JVM 通过 JsonInstanceRepository + 磁盘文件读回。开发期手工任务，不进 check。
private const val MAIN = "io.github.huang404yan.platypus.core.engine.install.OfflineInstallProbeKt"

private fun sha1(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }

private fun javaBin(): String {
    val exe = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) "java.exe" else "java"
    return File(System.getProperty("java.home"), "bin/$exe").path
}

private fun runChild(vararg args: String): Int {
    val cmd = mutableListOf(javaBin(), "-Dfile.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), MAIN, "child")
    cmd.addAll(args)
    val process = ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.INHERIT).start()
    if (!process.waitFor(90, TimeUnit.SECONDS)) {
        process.destroyForcibly()
        return -1
    }
    return process.exitValue()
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

private fun stubJava() = object : JavaRuntimeService {
    private val runtime = JavaRuntime(path = "stub-java", majorVersion = 17, vendor = "probe")
    override suspend fun detect(): List<JavaRuntime> = listOf(runtime)
    override suspend fun ensure(major: Int, strings: io.github.huang404yan.platypus.core.engine.i18n.UiStrings, onProgress: (Float) -> Unit): Outcome<JavaRuntime> = Outcome.Ok(runtime)
}

private fun versionJson(id: String, base: String, clientUrl: String, clientSha: String, clientSize: Int, libSha: String, libSize: Int, emptySha: String): String =
    "{" +
        "\"id\":\"$id\",\"type\":\"release\",\"mainClass\":\"net.minecraft.client.main.Main\",\"assets\":\"\"," +
        "\"assetIndex\":{\"id\":\"empty\",\"sha1\":\"$emptySha\",\"size\":2,\"url\":\"$base/assets/empty.json\"}," +
        "\"downloads\":{\"client\":{\"sha1\":\"$clientSha\",\"size\":$clientSize,\"url\":\"$base$clientUrl\"}}," +
        "\"libraries\":[{\"name\":\"probe:lib:1.0\",\"downloads\":{\"artifact\":{\"sha1\":\"$libSha\",\"size\":$libSize,\"url\":\"$base/lib.jar\",\"path\":\"probe/lib/1.0/lib-1.0.jar\"}}}]," +
        "\"javaVersion\":{\"component\":\"jre17\",\"majorVersion\":17}" +
        "}"

private fun check(condition: Boolean, message: String) {
    if (!condition) throw IllegalStateException(message)
}

private fun childVerify(rootDir: File, expectedId: String, expectedName: String): Int {
    return try {
        val gameDir = rootDir.toFsPath()
        val index = JsonInstanceRepository.defaultIndexFile(gameDir)
        val repository: InstanceRepository = JsonInstanceRepository(index)
        val instances = runBlocking { repository.list() }
        val instance = instances.firstOrNull { it.id == expectedId }
            ?: error("实例不在登记表里：" + instances.map { it.id })
        check(instance.name == expectedName, "实例名不符：${instance.name}")
        check(instance.gameVersion == expectedId, "游戏版本不符：${instance.gameVersion}")
        check(instance.registered, "实例未标记 registered")
        check(instance.loader == LoaderKind.VANILLA, "加载器不符：${instance.loader}")
        check(instance.javaPath == "stub-java", "javaPath 不符：${instance.javaPath}")
        check(instance.memoryMb == 1024, "内存不符：${instance.memoryMb}")
        val versionDir = File(rootDir, "versions/$expectedId")
        val jsonFile = File(versionDir, "$expectedId.json")
        check(jsonFile.isFile, "版本 json 不存在：${jsonFile.path}")
        val parsed = parseVersionJson(jsonFile.readText(Charsets.UTF_8))
        check(parsed.id == expectedId, "版本 json id 不符：${parsed.id}")
        val clientJar = File(versionDir, "$expectedId.jar")
        check(clientJar.isFile, "客户端 jar 不存在")
        val clientSha = sha1(clientJar.readBytes())
        check(clientSha == parsed.downloads?.client?.sha1, "客户端 jar sha1 不符")
        val artifact = parsed.libraries.firstOrNull()?.downloads?.artifact ?: error("版本 json 没有库定义")
        val libPath = artifact.path ?: error("库缺少 path")
        val libJar = File(rootDir, "libraries/$libPath")
        check(libJar.isFile, "库 jar 不存在：${libJar.path}")
        check(sha1(libJar.readBytes()) == artifact.sha1, "库 jar sha1 不符")
        val assetIndex = File(rootDir, "assets/indexes/empty.json")
        check(assetIndex.isFile && assetIndex.readText() == "{}", "资源索引不对")
        check(!InstallMark.isMarked(gameDir.child("versions").child(expectedId)), "安装标记未撤")
        val leftovers = versionDir.listFiles()?.filter { it.name.endsWith(".part") }.orEmpty()
        check(leftovers.isEmpty(), "残留 .part：" + leftovers.map { it.name })
        println("[install-probe] RESTART_OK instance=$expectedId name=${instance.name} clientSha=$clientSha")
        0
    } catch (e: Throwable) {
        println("[install-probe] RESTART_FAIL " + (e.message ?: e.javaClass.simpleName))
        1
    }
}

private fun runner(): Int {
    val base = Files.createTempDirectory("platypus-install-probe-").toFile()
    val clientBytes = ByteArray(512 * 1024) { ((it * 31 + 1) % 251).toByte() }
    val libBytes = ByteArray(64 * 1024) { ((it * 17 + 3) % 251).toByte() }
    val emptyBytes = "{}".toByteArray(Charsets.UTF_8)
    val clientSha = sha1(clientBytes)
    val libSha = sha1(libBytes)
    val emptySha = sha1(emptyBytes)
    val missingHits = AtomicInteger(0)
    val hits = AtomicInteger(0)
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val pool = Executors.newFixedThreadPool(8)
    server.executor = pool
    val port = server.address.port
    val baseUrl = "http://127.0.0.1:$port"
    val okJson = versionJson("offline-1.0", baseUrl, "/client.jar", clientSha, clientBytes.size, libSha, libBytes.size, emptySha)
    val failJson = versionJson("offline-fail", baseUrl, "/missing.jar", clientSha, clientBytes.size, libSha, libBytes.size, emptySha)
    val bigLibCount = 600
    val bigLibEntries = (0 until bigLibCount).joinToString(",") { i ->
        "{\"name\":\"probe.big:lib$i:1.0\",\"downloads\":{\"artifact\":{\"sha1\":\"$libSha\",\"size\":${libBytes.size},\"url\":\"$baseUrl/big/lib-$i.jar\",\"path\":\"probe/big/lib$i/1.0/lib$i-1.0.jar\"}}}"
    }
    val bigJson = "{\"id\":\"offline-big\",\"type\":\"release\",\"mainClass\":\"net.minecraft.client.main.Main\",\"assets\":\"\"," +
        "\"assetIndex\":{\"id\":\"empty\",\"sha1\":\"$emptySha\",\"size\":2,\"url\":\"$baseUrl/assets/empty.json\"}," +
        "\"downloads\":{\"client\":{\"sha1\":\"$clientSha\",\"size\":${clientBytes.size},\"url\":\"$baseUrl/client.jar\"}}," +
        "\"libraries\":[$bigLibEntries],\"javaVersion\":{\"component\":\"jre17\",\"majorVersion\":17}}"
    server.createContext("/") { exchange ->
        hits.incrementAndGet()
        when (exchange.requestURI.path) {
            "/version.json" -> respond(exchange, okJson.toByteArray(Charsets.UTF_8))
            "/version-fail.json" -> respond(exchange, failJson.toByteArray(Charsets.UTF_8))
            "/client.jar" -> respond(exchange, clientBytes)
            "/lib.jar" -> respond(exchange, libBytes)
            "/version-big.json" -> respond(exchange, bigJson.toByteArray(Charsets.UTF_8))
            "/assets/empty.json" -> respond(exchange, emptyBytes)
            else -> if (exchange.requestURI.path.startsWith("/big/lib-") && exchange.requestURI.path.endsWith(".jar")) {
                respond(exchange, libBytes)
            } else {
                missingHits.incrementAndGet()
                val body = "not found".toByteArray(Charsets.UTF_8)
                exchange.sendResponseHeaders(404, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }
    }
    server.start()
    var allOk = true
    try {
        println("[install-probe] server=$baseUrl clientBytes=${clientBytes.size} libBytes=${libBytes.size}")
        // ① 全新离线安装 → 新进程读回
        val gameA = File(base, "game-fresh").apply { mkdirs() }
        val stepsA = mutableListOf<InstallStep>()
        val doneA = runBlocking {
            OneClickInstaller.install(
                gameDir = gameA.toFsPath(),
                versionId = "offline-1.0",
                javaRuntimes = stubJava(),
                instances = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameA.toFsPath())),
                manifest = io.github.huang404yan.platypus.core.engine.version.VersionManifest(
                    versions = listOf(io.github.huang404yan.platypus.core.engine.version.ManifestVersion(id = "offline-1.0", type = "release", url = "$baseUrl/version.json")),
                ),
                instanceName = "离线验收实例",
                memoryMb = 1024,
                strings = UiStringsZhCn,
                preferences = DownloadPreferences(),
                onProgress = { stepsA += it.step },
            )
        }
        val okA = doneA is Outcome.Ok && doneA.value.instance.id == "offline-1.0" && doneA.value.javaInstalled.not()
        val verifyA = if (okA) runChild("verify", gameA.path, "offline-1.0", "离线验收实例") else -1
        val uniq = stepsA.distinct()
        val expectSteps = listOf(InstallStep.PLANNING, InstallStep.DOWNLOADING, InstallStep.JAVA_CHECK, InstallStep.REGISTERING, InstallStep.DONE)
        val stepsOk = uniq == expectSteps
        println("[install-probe] phase=fresh ok=$okA verifyExit=$verifyA steps=$uniq stepsOk=$stepsOk")
        allOk = okA && verifyA == 0 && stepsOk && allOk
        if (doneA is Outcome.Failed) println("[install-probe] fresh failed: " + doneA.reason.message)
        // ② 带半成品 .part 的安装（续传）→ 新进程读回
        val gameB = File(base, "game-resume").apply { mkdirs() }
        val versionDirB = File(gameB, "versions/offline-1.0").apply { mkdirs() }
        File(versionDirB, "offline-1.0.jar.part").writeBytes(clientBytes.copyOfRange(0, clientBytes.size / 2))
        val doneB = runBlocking {
            OneClickInstaller.install(
                gameDir = gameB.toFsPath(),
                versionId = "offline-1.0",
                javaRuntimes = stubJava(),
                instances = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameB.toFsPath())),
                manifest = io.github.huang404yan.platypus.core.engine.version.VersionManifest(
                    versions = listOf(io.github.huang404yan.platypus.core.engine.version.ManifestVersion(id = "offline-1.0", type = "release", url = "$baseUrl/version.json")),
                ),
                instanceName = "离线续传实例",
                memoryMb = 1024,
                strings = UiStringsZhCn,
                preferences = DownloadPreferences(),
            )
        }
        val okB = doneB is Outcome.Ok
        val verifyB = if (okB) runChild("verify", gameB.path, "offline-1.0", "离线续传实例") else -1
        val partLeftB = File(versionDirB, "offline-1.0.jar.part").exists()
        println("[install-probe] phase=resume ok=$okB verifyExit=$verifyB partLeft=$partLeftB")
        allOk = okB && verifyB == 0 && !partLeftB && allOk
        if (doneB is Outcome.Failed) println("[install-probe] resume failed: " + doneB.reason.message)
        // ③ 下载目标 404 → 安装失败、目录清理、不登记实例
        val gameC = File(base, "game-fail").apply { mkdirs() }
        val doneC = runBlocking {
            OneClickInstaller.install(
                gameDir = gameC.toFsPath(),
                versionId = "offline-fail",
                javaRuntimes = stubJava(),
                instances = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameC.toFsPath())),
                manifest = io.github.huang404yan.platypus.core.engine.version.VersionManifest(
                    versions = listOf(io.github.huang404yan.platypus.core.engine.version.ManifestVersion(id = "offline-fail", type = "release", url = "$baseUrl/version-fail.json")),
                ),
                strings = UiStringsZhCn,
                preferences = DownloadPreferences(),
            )
        }
        val cleanupOk = !File(gameC, "versions/offline-fail").exists()
        val registeredC = runBlocking {
            JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameC.toFsPath())).list()
        }
        val failOk = doneC is Outcome.Failed && cleanupOk && registeredC.isEmpty() && missingHits.get() > 0
        println("[install-probe] phase=fail-404 failed=${doneC is Outcome.Failed} cleanupOk=$cleanupOk registered=${registeredC.size} missingHits=${missingHits.get()} ok=$failOk")
        allOk = failOk && allOk
        // ④ 大版本安装基线：600 个库 + 客户端 + 资源索引（合成夹具，全程本机 127.0.0.1）
        val gameD = File(base, "game-big").apply { mkdirs() }
        val startedBig = System.nanoTime()
        val doneD = runBlocking {
            OneClickInstaller.install(
                gameDir = gameD.toFsPath(),
                versionId = "offline-big",
                javaRuntimes = stubJava(),
                instances = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameD.toFsPath())),
                manifest = io.github.huang404yan.platypus.core.engine.version.VersionManifest(
                    versions = listOf(io.github.huang404yan.platypus.core.engine.version.ManifestVersion(id = "offline-big", type = "release", url = "$baseUrl/version-big.json")),
                ),
                instanceName = "big-install",
                memoryMb = 1024,
                strings = UiStringsZhCn,
                preferences = DownloadPreferences(),
            )
        }
        val elapsedBigMs = (System.nanoTime() - startedBig) / 1_000_000
        val okD = doneD is Outcome.Ok
        val verifyD = if (okD) runChild("verify", gameD.path, "offline-big", "big-install") else -1
        println("[install-probe] phase=big libs=$bigLibCount files=${bigLibCount + 3} downloadBytes=${clientBytes.size + bigLibCount * libBytes.size + emptyBytes.size} elapsedMs=$elapsedBigMs outcomeElapsedMs=${(doneD as? Outcome.Ok)?.value?.elapsedMs} ok=$okD verifyExit=$verifyD")
        allOk = okD && verifyD == 0 && allOk
        if (doneD is Outcome.Failed) println("[install-probe] big failed: " + doneD.reason.message)
        println("[install-probe] summary ok=$allOk totalHits=${hits.get()}")
    } catch (e: Throwable) {
        println("[install-probe] EXCEPTION " + (e.message ?: e.javaClass.simpleName))
        allOk = false
    } finally {
        server.stop(0)
        pool.shutdownNow()
        base.deleteRecursively()
    }
    return if (allOk) 0 else 1
}

fun main(args: Array<String>) {
    if (args.firstOrNull() == "child") {
        val code = if (args.getOrNull(1) == "verify") {
            childVerify(File(args[2]), args[3], args[4])
        } else 2
        exitProcess(code)
    }
    exitProcess(runner())
}
