package io.github.huang404yan.platypus.core.engine.install

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.InstallMark
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntime
import io.github.huang404yan.platypus.core.engine.runtime.JavaRuntimeService
import io.github.huang404yan.platypus.core.engine.version.ManifestVersion
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.system.exitProcess

// 真实 ModpackImporter.import（mrpack 解析→一键装游戏→下包内文件→落盘核对→解 overrides→登记）
// 的离线探针：本地 HttpServer + 自造 versionManifest 透传，装完另起子 JVM 读回。手工任务，不进 check。
private const val MAIN = "io.github.huang404yan.platypus.core.engine.install.ModpackInstallProbeKt"
private const val PACK_ID = "offline-mp"
private const val PACK_NAME = "probe-pack"
private const val MOD_COUNT = 60
private const val OVERRIDE_COUNT = 60

private fun sha1(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }

private fun ensure(condition: Boolean, message: String) {
    if (!condition) error(message)
}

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
    exchange.sendResponseHeaders(200, body.size.toLong())
    exchange.responseBody.use { it.write(body) }
}

private fun stubJava() = object : JavaRuntimeService {
    private val runtime = JavaRuntime(path = "stub-java", majorVersion = 17, vendor = "probe")
    override suspend fun detect(): List<JavaRuntime> = listOf(runtime)
    override suspend fun ensure(major: Int, strings: io.github.huang404yan.platypus.core.engine.i18n.UiStrings, onProgress: (Float) -> Unit): Outcome<JavaRuntime> = Outcome.Ok(runtime)
}

private fun versionJson(base: String, clientSha: String, clientSize: Int, libSha: String, libSize: Int, emptySha: String): String {
    val libs = (0 until 8).joinToString(",") { i ->
        "{\"name\":\"probe.mp:lib$i:1.0\",\"downloads\":{\"artifact\":{\"sha1\":\"$libSha\",\"size\":$libSize,\"url\":\"$base/lib.jar\",\"path\":\"probe/mp/lib$i/1.0/lib$i-1.0.jar\"}}}"
    }
    return "{\"id\":\"$PACK_ID\",\"type\":\"release\",\"mainClass\":\"net.minecraft.client.main.Main\",\"assets\":\"\"," +
        "\"assetIndex\":{\"id\":\"empty\",\"sha1\":\"$emptySha\",\"size\":2,\"url\":\"$base/assets/empty.json\"}," +
        "\"downloads\":{\"client\":{\"sha1\":\"$clientSha\",\"size\":$clientSize,\"url\":\"$base/client.jar\"}}," +
        "\"libraries\":[$libs],\"javaVersion\":{\"component\":\"jre17\",\"majorVersion\":17}}"
}

private fun writePack(target: File, baseUrl: String, modSha: String, modSize: Int) {
    val filesJson = (0 until MOD_COUNT).joinToString(",") { i ->
        "{\"path\":\"mods/mod-$i.jar\",\"hashes\":{\"sha1\":\"$modSha\"},\"downloads\":[\"$baseUrl/mods/mod-$i.jar\"],\"fileSize\":$modSize}"
    }
    val index = "{\"formatVersion\":\"1\",\"game\":\"minecraft\",\"versionId\":\"1.0\",\"name\":\"$PACK_NAME\",\"files\":[$filesJson],\"dependencies\":{\"minecraft\":\"$PACK_ID\"}}"
    ZipOutputStream(FileOutputStream(target)).use { zos ->
        fun put(name: String, bytes: ByteArray) {
            zos.putNextEntry(ZipEntry(name))
            zos.write(bytes)
            zos.closeEntry()
        }
        put("modrinth.index.json", index.toByteArray(Charsets.UTF_8))
        put("overrides/config/probe.txt", "probe-override".toByteArray(Charsets.UTF_8))
        put("client-overrides/config/client.txt", "client-override".toByteArray(Charsets.UTF_8))
        for (i in 0 until OVERRIDE_COUNT) {
            put("overrides/config/cfg-$i.txt", "override-$i".toByteArray(Charsets.UTF_8))
        }
    }
}

private fun childVerify(rootDir: File, modSha: String): Int {
    return try {
        val gameDir = rootDir.toFsPath()
        val repository: InstanceRepository = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameDir))
        val instances = runBlocking { repository.list() }
        val instance = instances.firstOrNull { it.id == PACK_ID } ?: error("实例不在登记表里：" + instances.map { it.id })
        ensure(instance.name == PACK_NAME, "实例名不符：${instance.name}")
        ensure(instance.gameVersion == PACK_ID, "游戏版本不符：${instance.gameVersion}")
        ensure(instance.registered && instance.loader == LoaderKind.VANILLA, "登记/加载器不符")
        ensure(instance.javaPath == "stub-java" && instance.memoryMb == 1024, "java/内存不符")
        val versionDir = File(rootDir, "versions/$PACK_ID")
        val json = File(versionDir, "$PACK_ID.json")
        ensure(json.isFile && parseVersionJson(json.readText(Charsets.UTF_8)).id == PACK_ID, "版本 json 不对")
        ensure(File(versionDir, "$PACK_ID.jar").isFile, "客户端 jar 不存在")
        val mod0 = File(versionDir, "mods/mod-0.jar")
        val modLast = File(versionDir, "mods/mod-${MOD_COUNT - 1}.jar")
        ensure(mod0.isFile && sha1(mod0.readBytes()) == modSha, "mod-0 缺失或 sha1 不符")
        ensure(modLast.isFile && sha1(modLast.readBytes()) == modSha, "最后一个 mod 缺失或 sha1 不符")
        ensure(File(versionDir, "config/probe.txt").readText() == "probe-override", "overrides 未解出")
        ensure(File(versionDir, "config/client.txt").readText() == "client-override", "client-overrides 未解出")
        ensure(File(versionDir, "config/cfg-${OVERRIDE_COUNT - 1}.txt").readText() == "override-${OVERRIDE_COUNT - 1}", "override 末项内容不符")
        ensure(!InstallMark.isMarked(gameDir.child("versions").child(PACK_ID)), "安装标记未撤")
        ensure(versionDir.walkTopDown().none { it.name.endsWith(".part") }, "残留 .part")
        println("[modpack-probe] RESTART_OK instance=$PACK_ID name=${instance.name} mods=$MOD_COUNT overrides=$OVERRIDE_COUNT")
        0
    } catch (e: Throwable) {
        println("[modpack-probe] RESTART_FAIL " + (e.message ?: e.javaClass.simpleName))
        1
    }
}

private fun runner(): Int {
    val base = Files.createTempDirectory("platypus-modpack-probe-").toFile()
    val clientBytes = ByteArray(128 * 1024) { ((it * 13 + 7) % 251).toByte() }
    val libBytes = ByteArray(16 * 1024) { ((it * 29 + 5) % 251).toByte() }
    val emptyBytes = "{}".toByteArray(Charsets.UTF_8)
    val modBytes = ByteArray(8 * 1024) { ((it * 37 + 11) % 251).toByte() }
    val modSha = sha1(modBytes)
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val pool = Executors.newFixedThreadPool(8)
    server.executor = pool
    val baseUrl = "http://127.0.0.1:${server.address.port}"
    val vJson = versionJson(baseUrl, sha1(clientBytes), clientBytes.size, sha1(libBytes), libBytes.size, sha1(emptyBytes))
    server.createContext("/") { exchange ->
        val path = exchange.requestURI.path
        when {
            path == "/version-mp.json" -> respond(exchange, vJson.toByteArray(Charsets.UTF_8))
            path == "/client.jar" -> respond(exchange, clientBytes)
            path == "/lib.jar" -> respond(exchange, libBytes)
            path == "/assets/empty.json" -> respond(exchange, emptyBytes)
            path.startsWith("/mods/mod-") && path.endsWith(".jar") -> respond(exchange, modBytes)
            else -> {
                val body = "not found".toByteArray(Charsets.UTF_8)
                exchange.sendResponseHeaders(404, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }
    }
    server.start()
    var ok = false
    try {
        val pack = File(base, "probe-pack.mrpack")
        writePack(pack, baseUrl, modSha, modBytes.size)
        val gameDir = File(base, "game").apply { mkdirs() }
        val steps = mutableListOf<ModpackStep>()
        val done = runBlocking {
            ModpackImporter.import(
                archive = pack.toFsPath(),
                gameDir = gameDir.toFsPath(),
                javaRuntimes = stubJava(),
                instances = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(gameDir.toFsPath())),
                memoryMb = 1024,
                strings = UiStringsZhCn,
                preferences = DownloadPreferences(),
                onProgress = { steps += it.step },
                versionManifest = VersionManifest(
                    versions = listOf(ManifestVersion(id = PACK_ID, type = "release", url = "$baseUrl/version-mp.json")),
                ),
            )
        }
        val okImport = done is Outcome.Ok
        val outcome = (done as? Outcome.Ok)?.value
        val contentOk = outcome != null && outcome.complete && outcome.fileIssues.isEmpty() &&
            outcome.downloadedFiles == MOD_COUNT && outcome.overrideFiles == OVERRIDE_COUNT + 2 &&
            outcome.instance.id == PACK_ID && outcome.instance.name == PACK_NAME
        val verify = if (okImport) runChild("verify", gameDir.path, modSha) else -1
        ok = okImport && contentOk && verify == 0
        println("[modpack-probe] phase=import ok=$okImport contentOk=$contentOk verifyExit=$verify elapsedMs=${outcome?.elapsedMs} downloadedFiles=${outcome?.downloadedFiles} overrideFiles=${outcome?.overrideFiles} packBytes=${pack.length()} steps=${steps.distinct()}")
        if (done is Outcome.Failed) println("[modpack-probe] FAILED stage=${done.reason.stage} " + done.reason.message)
        println("[modpack-probe] summary ok=$ok")
    } catch (e: Throwable) {
        println("[modpack-probe] EXCEPTION " + (e.message ?: e.javaClass.simpleName))
    } finally {
        server.stop(0)
        pool.shutdownNow()
        base.deleteRecursively()
    }
    return if (ok) 0 else 1
}

fun main(args: Array<String>) {
    if (args.firstOrNull() == "child") {
        exitProcess(if (args.getOrNull(1) == "verify") childVerify(File(args[2]), args[3]) else 2)
    }
    exitProcess(runner())
}
