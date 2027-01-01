package io.github.huang404yan.platypus.core.engine.install

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.download.DownloadPreferences
import io.github.huang404yan.platypus.core.engine.download.DownloadSource
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.engine.repair.RepairProgress
import io.github.huang404yan.platypus.core.engine.repair.RepairStage
import io.github.huang404yan.platypus.core.engine.version.ManifestVersion
import io.github.huang404yan.platypus.core.engine.version.VersionManifest
import io.github.huang404yan.platypus.core.engine.version.parseVersionJson
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.runBlocking
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InstanceRepairTest {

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

    private class LocalServer(
        private val dynamicRoutes: ((path: String, attempt: Int) -> ByteArray?)? = null,
        private val routesFor: (String) -> Map<String, ByteArray>,
    ) : AutoCloseable {
        private val pool = Executors.newFixedThreadPool(8)
        private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val baseUrl: String = "http://127.0.0.1:${server.address.port}"
        private val routes: Map<String, ByteArray> = routesFor(baseUrl)
        private val attempts = java.util.concurrent.ConcurrentHashMap<String, Int>()
        val requested: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())

        init {
            server.executor = pool
            server.createContext("/") { exchange ->
                val path = exchange.requestURI.path
                requested.add(path)
                try {
                    val attempt = attempts.merge(path, 1, Int::plus) ?: 1
                    val body = dynamicRoutes?.invoke(path, attempt) ?: routes[path]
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

    private fun tempDir(): File = Files.createTempDirectory("platypus-instance-repair-").toFile()

    private fun deleteTree(dir: File) {
        if (dir.exists()) dir.deleteRecursively()
    }

    private fun writeFile(file: File, bytes: ByteArray) {
        file.parentFile.mkdirs()
        file.writeBytes(bytes)
    }

    private fun instance(
        game: File,
        id: String,
        gameVersion: String = id,
        loader: LoaderKind = LoaderKind.VANILLA,
        loaderVersion: String? = null,
        javaPath: String? = null,
    ): Instance = Instance(
        id = id,
        name = id,
        gameVersion = gameVersion,
        loader = loader,
        loaderVersion = loaderVersion,
        directory = File(game, "versions/$id").path,
        javaPath = javaPath,
    )

    private fun routesForVersion(base: String, id: String, client: ByteArray, lib: ByteArray, empty: ByteArray): Map<String, ByteArray> {
        val libItem = library("probe:lib:1.0", "probe/lib/1.0/lib-1.0.jar", "$base/lib.jar", sha1(lib), lib.size)
        val json = versionJson(id, base, "/client-$id.jar", sha1(client), client.size, listOf(libItem), sha1(empty))
        return mapOf(
            "/$id.json" to json.toByteArray(Charsets.UTF_8),
            "/client-$id.jar" to client,
            "/lib.jar" to lib,
            "/assets/empty.json" to empty,
        )
    }

    @Test
    fun `only jar exists and json missing_diagnose_repairable_then_restore_and_keep_player_data`() = runBlocking {
        val root = tempDir()
        val game = File(root, "game").apply { mkdirs() }
        val gameDir = game.toFsPath()
        val client = bytes(5000, 1)
        val lib = bytes(6000, 2)
        val empty = "{}".toByteArray(Charsets.UTF_8)
        val server = LocalServer { base -> routesForVersion(base, "26.4", client, lib, empty) }
        try {
            val versionDir = File(game, "versions/26.4").apply { mkdirs() }
            writeFile(File(versionDir, "26.4.jar"), client)
            val modBytes = "mod".toByteArray()
            val saveBytes = "world".toByteArray()
            val optionsBytes = "opt".toByteArray()
            writeFile(File(versionDir, "mods/a.jar"), modBytes)
            writeFile(File(versionDir, "saves/w1/level.dat"), saveBytes)
            writeFile(File(versionDir, "options.txt"), optionsBytes)
            val inst = instance(game, "26.4")
            val diag = InstanceRepair.diagnose(gameDir, inst)
            assertEquals(1, diag.issues.size, "应只有 json 缺失：${diag.issues}")
            val issue = diag.issues.single()
            assertEquals(InstanceIssueKind.VERSION_JSON_MISSING, issue.kind)
            assertEquals("26.4", issue.versionId)
            assertTrue(issue.path.endsWith("26.4.json"), "path=${issue.path}")
            assertTrue(issue.repairable)
            assertTrue(diag.repairable)
            assertFalse(diag.hasUnrepairable)
            assertFalse(diag.healthy)
            val mf = manifest("26.4" to "${server.baseUrl}/26.4.json")
            val result = InstanceRepair.repair(
                gameDir = gameDir,
                instance = inst,
                preferences = DownloadPreferences(source = DownloadSource.AUTO),
                manifest = mf,
            )
            assertTrue(result is Outcome.Ok, "修复应成功：$result")
            val report = (result as Outcome.Ok).value
            assertTrue(report.ok, "修复后应无剩余问题：${report.remaining}")
            assertTrue(report.remaining.isEmpty())
            assertEquals(listOf("26.4"), report.restoredVersions)
            assertEquals(1, report.repaired.size)
            assertTrue(report.downloadFailures.isEmpty(), "不应有下载失败：${report.downloadFailures}")
            val jsonFile = File(versionDir, "26.4.json")
            assertTrue(jsonFile.isFile)
            assertEquals("26.4", parseVersionJson(jsonFile.readText(Charsets.UTF_8)).id)
            assertTrue(File(versionDir, "26.4.jar").isFile)
            assertEquals(sha1(client), sha1(File(versionDir, "26.4.jar").readBytes()))
            val libFile = File(game, "libraries/probe/lib/1.0/lib-1.0.jar")
            assertTrue(libFile.isFile, "库应补回")
            assertEquals(sha1(lib), sha1(libFile.readBytes()))
            assertTrue(File(game, "assets/indexes/empty.json").isFile)
            assertEquals(String(modBytes), File(versionDir, "mods/a.jar").readText(Charsets.UTF_8))
            assertEquals(String(saveBytes), File(versionDir, "saves/w1/level.dat").readText(Charsets.UTF_8))
            assertEquals(String(optionsBytes), File(versionDir, "options.txt").readText(Charsets.UTF_8))
            assertFalse(server.requested.contains("/client-26.4.jar"), "已有且正确的 jar 不应重新下载：${server.requested}")
            assertTrue(InstanceRepair.diagnose(gameDir, inst).healthy, "修复后应健康")
        } finally {
            server.close()
            deleteTree(root)
        }
    }

    @Test
    fun `json_present_one_library_missing_repair_downloads_only_that_library_and_keeps_json`() = runBlocking {
        val root = tempDir()
        val game = File(root, "game").apply { mkdirs() }
        val gameDir = game.toFsPath()
        val client = bytes(5000, 3)
        val lib = bytes(6000, 4)
        val empty = "{}".toByteArray(Charsets.UTF_8)
        val server = LocalServer { base -> routesForVersion(base, "26.4", client, lib, empty) }
        try {
            val versionDir = File(game, "versions/26.4").apply { mkdirs() }
            val libItem = library("probe:lib:1.0", "probe/lib/1.0/lib-1.0.jar", "${server.baseUrl}/lib.jar", sha1(lib), lib.size)
            val jsonText = versionJson("26.4", server.baseUrl, "/client-26.4.jar", sha1(client), client.size, listOf(libItem), sha1(empty))
            val jsonBytes = jsonText.toByteArray(Charsets.UTF_8)
            writeFile(File(versionDir, "26.4.json"), jsonBytes)
            writeFile(File(versionDir, "26.4.jar"), client)
            writeFile(File(game, "assets/indexes/empty.json"), empty)
            val inst = instance(game, "26.4")
            val diag = InstanceRepair.diagnose(gameDir, inst)
            val issue = diag.issues.singleOrNull() ?: error("应只报一个库缺失：${diag.issues}")
            assertEquals(InstanceIssueKind.LIBRARY_MISSING, issue.kind)
            assertTrue(issue.path.endsWith("probe/lib/1.0/lib-1.0.jar"), "path=${issue.path}")
            assertTrue(issue.repairable)
            val mf = manifest("26.4" to "${server.baseUrl}/26.4.json")
            val result = InstanceRepair.repair(
                gameDir = gameDir,
                instance = inst,
                preferences = DownloadPreferences(source = DownloadSource.AUTO),
                manifest = mf,
            )
            assertTrue(result is Outcome.Ok, "修复应成功：$result")
            val report = (result as Outcome.Ok).value
            assertTrue(report.ok, "剩余：${report.remaining}")
            assertTrue(report.restoredVersions.isEmpty(), "不该重装任何版本目录")
            assertEquals(1, report.repaired.size)
            val libFile = File(game, "libraries/probe/lib/1.0/lib-1.0.jar")
            assertTrue(libFile.isFile, "库应补回")
            assertEquals(sha1(lib), sha1(libFile.readBytes()))
            assertTrue(jsonBytes.contentEquals(File(versionDir, "26.4.json").readBytes()), "已有有效 json 不应被改写")
            assertEquals(listOf("/lib.jar"), server.requested.toList(), "只应下载缺的库")
            assertTrue(InstanceRepair.diagnose(gameDir, inst).healthy)
        } finally {
            server.close()
            deleteTree(root)
        }
    }

    @Test
    fun `healthy_instance_diagnose_empty_and_repair_is_noop_without_network`() = runBlocking {
        val root = tempDir()
        val game = File(root, "game").apply { mkdirs() }
        val gameDir = game.toFsPath()
        val client = bytes(5000, 5)
        val lib = bytes(6000, 6)
        val empty = "{}".toByteArray(Charsets.UTF_8)
        val server = LocalServer { base -> routesForVersion(base, "26.4", client, lib, empty) }
        try {
            val versionDir = File(game, "versions/26.4").apply { mkdirs() }
            val libItem = library("probe:lib:1.0", "probe/lib/1.0/lib-1.0.jar", "${server.baseUrl}/lib.jar", sha1(lib), lib.size)
            val jsonText = versionJson("26.4", server.baseUrl, "/client-26.4.jar", sha1(client), client.size, listOf(libItem), sha1(empty))
            writeFile(File(versionDir, "26.4.json"), jsonText.toByteArray(Charsets.UTF_8))
            writeFile(File(versionDir, "26.4.jar"), client)
            writeFile(File(game, "libraries/probe/lib/1.0/lib-1.0.jar"), lib)
            writeFile(File(game, "assets/indexes/empty.json"), empty)
            val inst = instance(game, "26.4")
            val diag = InstanceRepair.diagnose(gameDir, inst)
            assertTrue(diag.healthy, "应健康：${diag.issues}")
            assertTrue(diag.issues.isEmpty())
            assertFalse(diag.repairable)
            val mf = manifest("26.4" to "${server.baseUrl}/26.4.json")
            val result = InstanceRepair.repair(
                gameDir = gameDir,
                instance = inst,
                preferences = DownloadPreferences(source = DownloadSource.AUTO),
                manifest = mf,
            )
            assertTrue(result is Outcome.Ok, "$result")
            val report = (result as Outcome.Ok).value
            assertTrue(report.initialIssues.isEmpty())
            assertTrue(report.remaining.isEmpty())
            assertTrue(report.downloads.isEmpty())
            assertTrue(report.restoredVersions.isEmpty())
            assertFalse(report.reinstalledLoader)
            assertTrue(server.requested.isEmpty(), "健康实例不应发任何请求：${server.requested}")
        } finally {
            server.close()
            deleteTree(root)
        }
    }

    @Test
    fun `forge_instance_missing_parent_restores_parent_and_forge_files`() = runBlocking {
        val root = tempDir()
        val game = File(root, "game").apply { mkdirs() }
        val gameDir = game.toFsPath()
        val client = bytes(5000, 7)
        val lib = bytes(6000, 8)
        val empty = "{}".toByteArray(Charsets.UTF_8)
        val forgeLib = bytes(7000, 9)
        val server = LocalServer { base ->
            routesForVersion(base, "1.20.1", client, lib, empty) + mapOf("/forge-lib.jar" to forgeLib)
        }
        try {
            val forgeId = "1.20.1-forge-47.4.0"
            val versionDir = File(game, "versions/$forgeId").apply { mkdirs() }
            val forgeLibJson = library(
                "net.minecraftforge:forge:47.4.0:universal",
                "net/minecraftforge/forge/47.4.0/forge-47.4.0-universal.jar",
                "${server.baseUrl}/forge-lib.jar",
                sha1(forgeLib),
                forgeLib.size,
            )
            val forgeJson =
                "{" +
                    "\"id\":\"$forgeId\",\"inheritsFrom\":\"1.20.1\",\"type\":\"release\"," +
                    "\"mainClass\":\"cpw.mods.bootstraplauncher.BootstrapLauncher\"," +
                    "\"libraries\":[$forgeLibJson]}"
            val forgeJsonBytes = forgeJson.toByteArray(Charsets.UTF_8)
            writeFile(File(versionDir, "$forgeId.json"), forgeJsonBytes)
            val modBytes = "forge-mod".toByteArray()
            writeFile(File(versionDir, "mods/m.jar"), modBytes)
            val inst = instance(
                game = game,
                id = forgeId,
                gameVersion = "1.20.1",
                loader = LoaderKind.FORGE,
                loaderVersion = "47.4.0",
                javaPath = "stub-java",
            )
            val diag = InstanceRepair.diagnose(gameDir, inst)
            val kinds = diag.issues.map { it.kind }.toSet()
            assertTrue(kinds.contains(InstanceIssueKind.PARENT_VERSION_MISSING), "应报父版本缺失：${diag.issues}")
            assertTrue(kinds.contains(InstanceIssueKind.CLIENT_JAR_MISSING), "应报加载器 jar 缺失：${diag.issues}")
            assertTrue(kinds.contains(InstanceIssueKind.LIBRARY_MISSING), "应报加载器库缺失：${diag.issues}")
            val parentIssue = diag.issues.first { it.kind == InstanceIssueKind.PARENT_VERSION_MISSING }
            assertEquals("1.20.1", parentIssue.versionId)
            assertTrue(parentIssue.path.endsWith("1.20.1.json"), "path=${parentIssue.path}")
            assertTrue(diag.repairable, "父版本缺失应可修：${diag.issues}")
            val mf = manifest("1.20.1" to "${server.baseUrl}/1.20.1.json")
            val result = InstanceRepair.repair(
                gameDir = gameDir,
                instance = inst,
                preferences = DownloadPreferences(source = DownloadSource.AUTO),
                manifest = mf,
            )
            assertTrue(result is Outcome.Ok, "修复应成功：$result")
            val report = (result as Outcome.Ok).value
            assertTrue(report.ok, "剩余：${report.remaining}")
            assertEquals(listOf("1.20.1"), report.restoredVersions)
            assertFalse(report.reinstalledLoader, "父版本缺失只需补原版，不该重装加载器")
            assertTrue(File(game, "versions/1.20.1/1.20.1.json").isFile, "父版本 json 应恢复")
            val parentJar = File(game, "versions/1.20.1/1.20.1.jar")
            assertTrue(parentJar.isFile, "父版本 jar 应恢复")
            val forgeJar = File(versionDir, "$forgeId.jar")
            assertTrue(forgeJar.isFile, "Forge 自身 jar 应补回")
            assertEquals(sha1(client), sha1(forgeJar.readBytes()))
            assertEquals(sha1(client), sha1(parentJar.readBytes()))
            val restoredForgeLib = File(game, "libraries/net/minecraftforge/forge/47.4.0/forge-47.4.0-universal.jar")
            assertTrue(restoredForgeLib.isFile, "Forge 库应补回")
            assertEquals(sha1(forgeLib), sha1(restoredForgeLib.readBytes()))
            assertTrue(File(game, "libraries/probe/lib/1.0/lib-1.0.jar").isFile, "父版本库应恢复")
            assertTrue(File(game, "assets/indexes/empty.json").isFile, "资源索引应恢复")
            assertTrue(forgeJsonBytes.contentEquals(File(versionDir, "$forgeId.json").readBytes()), "已有有效 Forge json 不应被改写")
            assertEquals(String(modBytes), File(versionDir, "mods/m.jar").readText(Charsets.UTF_8))
            assertEquals(1, server.requested.count { it == "/client-1.20.1.jar" }, "父版本 jar 应只下载一次，加载器 jar 用本地复制")
            assertTrue(server.requested.contains("/forge-lib.jar"), "应下载缺失的加载器库：${server.requested}")
            val after = InstanceRepair.diagnose(gameDir, inst)
            assertTrue(after.healthy, "修复后应健康：${after.issues}")
        } finally {
            server.close()
            deleteTree(root)
        }
    }

    @Test
    fun `forge_own_json_missing_without_java_is_reported_unrepairable_and_repair_fails_cleanly`() = runBlocking {
        val root = tempDir()
        val game = File(root, "game").apply { mkdirs() }
        val gameDir = game.toFsPath()
        val forgeId = "1.20.1-forge-47.4.0"
        val versionDir = File(game, "versions/$forgeId").apply { mkdirs() }
        val modBytes = "keep-mod".toByteArray()
        writeFile(File(versionDir, "mods/m.jar"), modBytes)
        val inst = instance(
            game = game,
            id = forgeId,
            gameVersion = "1.20.1",
            loader = LoaderKind.FORGE,
            loaderVersion = "47.4.0",
            javaPath = null,
        )
        try {
            val diag = InstanceRepair.diagnose(gameDir, inst)
            val issue = diag.issues.singleOrNull() ?: error("应只报 json 缺失：${diag.issues}")
            assertEquals(InstanceIssueKind.VERSION_JSON_MISSING, issue.kind)
            assertFalse(issue.repairable, "没有 Java 时不能假装能重装 Forge")
            assertEquals(InstanceIssueReason.LOADER_REINSTALL_REQUIRES_JAVA, issue.reason)
            assertFalse(diag.repairable)
            assertTrue(diag.hasUnrepairable)
            val result = InstanceRepair.repair(gameDir, inst)
            assertTrue(result is Outcome.Failed, "不可修时应明确失败：$result")
            assertTrue((result as Outcome.Failed).reason.stage.contains("LOADER_REINSTALL_REQUIRES_JAVA"), "stage=${result.reason.stage}")
            assertFalse(File(versionDir, "$forgeId.json").exists(), "失败不应写出假 json")
            assertEquals(String(modBytes), File(versionDir, "mods/m.jar").readText(Charsets.UTF_8), "玩家数据保留")
            assertFalse(File(game, "versions/1.20.1").exists(), "不应偷偷动父版本目录")
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun `missing_library_repair_reports_stage_progress_and_download_fraction`() = runBlocking {
        val root = tempDir()
        val game = File(root, "game").apply { mkdirs() }
        val gameDir = game.toFsPath()
        val client = bytes(5000, 11)
        val lib = bytes(6000, 12)
        val empty = "{}".toByteArray(Charsets.UTF_8)
        val server = LocalServer { base -> routesForVersion(base, "26.4", client, lib, empty) }
        try {
            val versionDir = File(game, "versions/26.4").apply { mkdirs() }
            val libItem = library("probe:lib:1.0", "probe/lib/1.0/lib-1.0.jar", "${server.baseUrl}/lib.jar", sha1(lib), lib.size)
            val jsonText = versionJson("26.4", server.baseUrl, "/client-26.4.jar", sha1(client), client.size, listOf(libItem), sha1(empty))
            writeFile(File(versionDir, "26.4.json"), jsonText.toByteArray(Charsets.UTF_8))
            writeFile(File(versionDir, "26.4.jar"), client)
            writeFile(File(game, "assets/indexes/empty.json"), empty)
            val inst = instance(game, "26.4")
            val mf = manifest("26.4" to "${server.baseUrl}/26.4.json")
            val events = java.util.Collections.synchronizedList(mutableListOf<RepairProgress>())
            val result = InstanceRepair.repair(
                gameDir = gameDir,
                instance = inst,
                preferences = DownloadPreferences(source = DownloadSource.AUTO),
                manifest = mf,
                onProgress = { events += it },
            )
            assertTrue(result is Outcome.Ok, "修复应成功：$result")
            val report = (result as Outcome.Ok).value
            assertTrue(report.ok, "剩余：${report.remaining}")
            val all = events.toList()
            val stages = all.map { it.stage }
            assertEquals(RepairStage.DIAGNOSING, stages.first(), "$stages")
            assertTrue(RepairStage.PLANNING in stages, "应有 PLANNING：$stages")
            assertTrue(RepairStage.DOWNLOADING in stages, "应有 DOWNLOADING：$stages")
            assertTrue(RepairStage.VERIFYING in stages, "应有 VERIFYING：$stages")
            val planning = stages.indexOf(RepairStage.PLANNING)
            val downloading = stages.indexOf(RepairStage.DOWNLOADING)
            val verifying = stages.indexOf(RepairStage.VERIFYING)
            val done = stages.lastIndex
            assertTrue(planning < downloading, "PLANNING 应在 DOWNLOADING 前：$stages")
            assertTrue(downloading < verifying, "DOWNLOADING 应在 VERIFYING 前：$stages")
            assertTrue(verifying < done, "VERIFYING 应在 DONE 前：$stages")
            assertTrue(stages.indexOf(RepairStage.DIAGNOSING) < downloading, "DIAGNOSING 应在 DOWNLOADING 前：$stages")
            assertEquals(RepairStage.DONE, all.last().stage)
            assertEquals(1f, all.last().fraction)
            val downloads = all.filter { it.stage == RepairStage.DOWNLOADING }
            assertTrue(downloads.isNotEmpty(), "$stages")
            for (event in downloads) {
                val fraction = event.fraction
                assertNotNull(fraction, "本场景总量已知：$event")
                assertTrue(fraction in 0f..1f, "fraction 越界：$event")
                assertEquals(lib.size.toLong(), event.totalBytes, "总量应为缺失文件大小：$event")
                assertTrue(event.doneBytes in 0L..event.totalBytes, "字节越界：$event")
                assertEquals(1, event.totalFiles, "总文件数应为 1：$event")
                assertTrue(event.doneFiles in 0..event.totalFiles, "文件数越界：$event")
            }
            assertTrue(downloads.any { it.doneFiles == 1 && it.doneBytes == lib.size.toLong() }, "应报完成态：$downloads")
            assertTrue(File(game, "libraries/probe/lib/1.0/lib-1.0.jar").isFile)
        } finally {
            server.close()
            deleteTree(root)
        }
    }

    @Test
    fun `healthy_instance_reports_diagnosing_then_done`() = runBlocking {
        val root = tempDir()
        val game = File(root, "game").apply { mkdirs() }
        val gameDir = game.toFsPath()
        val versionDir = File(game, "versions/1.21").apply { mkdirs() }
        writeFile(
            File(versionDir, "1.21.json"),
            "{\"id\":\"1.21\",\"type\":\"release\",\"mainClass\":\"net.minecraft.client.main.Main\",\"assets\":\"\",\"libraries\":[]}"
                .toByteArray(Charsets.UTF_8),
        )
        try {
            val inst = instance(game, "1.21")
            assertTrue(InstanceRepair.diagnose(gameDir, inst).healthy)
            val events = mutableListOf<RepairProgress>()
            val result = InstanceRepair.repair(gameDir, inst, onProgress = { events += it })
            assertTrue(result is Outcome.Ok, "$result")
            assertEquals(listOf(RepairStage.DIAGNOSING, RepairStage.DONE), events.map { it.stage })
            assertNull(events.first().fraction)
            assertEquals(1f, events.last().fraction)
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun `failed_repair_still_reports_done_and_callback_exceptions_are_ignored`() = runBlocking {
        val root = tempDir()
        val game = File(root, "game").apply { mkdirs() }
        val gameDir = game.toFsPath()
        val forgeId = "1.20.1-forge-47.4.0"
        val versionDir = File(game, "versions/$forgeId").apply { mkdirs() }
        val inst = instance(
            game = game,
            id = forgeId,
            gameVersion = "1.20.1",
            loader = LoaderKind.FORGE,
            loaderVersion = "47.4.0",
            javaPath = null,
        )
        try {
            val events = java.util.Collections.synchronizedList(mutableListOf<RepairProgress>())
            val result = InstanceRepair.repair(gameDir, inst, onProgress = {
                events += it
                throw IllegalStateException("progress boom")
            })
            assertTrue(result is Outcome.Failed, "不可修时应明确失败：$result")
            assertTrue((result as Outcome.Failed).reason.stage.contains("LOADER_REINSTALL_REQUIRES_JAVA"), "stage=${result.reason.stage}")
            val all = events.toList()
            assertEquals(listOf(RepairStage.DIAGNOSING, RepairStage.DONE), all.map { it.stage })
            assertEquals(1f, all.last().fraction)
            assertFalse(File(versionDir, "$forgeId.json").exists())
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun `json_missing_with_all_other_files_present_repairs_only_json_and_leaves_settings_and_player_data_untouched`() = runBlocking {
        val root = tempDir()
        val game = File(root, "game").apply { mkdirs() }
        val gameDir = game.toFsPath()
        val client = bytes(5000, 21)
        val lib = bytes(6000, 22)
        val empty = "{}".toByteArray(Charsets.UTF_8)
        val server = LocalServer { base -> routesForVersion(base, "26.4", client, lib, empty) }
        try {
            val versionDir = File(game, "versions/26.4").apply { mkdirs() }
            writeFile(File(versionDir, "26.4.jar"), client)
            writeFile(File(game, "libraries/probe/lib/1.0/lib-1.0.jar"), lib)
            writeFile(File(game, "assets/indexes/empty.json"), empty)

            val protectedFiles = linkedMapOf(
                File(game, "platypus/settings.json") to "custom-settings-content".toByteArray(Charsets.UTF_8),
                File(game, "platypus/settings.json.bak") to "custom-settings-bak".toByteArray(Charsets.UTF_8),
                File(game, "platypus/instances.json") to "custom-instances".toByteArray(Charsets.UTF_8),
                File(game, "platypus/accounts.json") to "custom-accounts".toByteArray(Charsets.UTF_8),
                File(game, "platypus/launch-history.json") to "custom-launch-history".toByteArray(Charsets.UTF_8),
                File(game, "platypus/servers.json") to "custom-servers".toByteArray(Charsets.UTF_8),
                File(game, "platypus/manifest-cache.json") to "custom-manifest-cache".toByteArray(Charsets.UTF_8),
                File(versionDir, "options.txt") to "lang:zh_cn\nfov:0.5".toByteArray(Charsets.UTF_8),
                File(versionDir, "saves/w1/level.dat") to "save-world".toByteArray(Charsets.UTF_8),
                File(versionDir, "mods/a.jar") to "mod-bytes".toByteArray(Charsets.UTF_8),
                File(versionDir, "resourcepacks/p.zip") to "pack-bytes".toByteArray(Charsets.UTF_8),
                File(versionDir, "launcher_profiles.json") to "custom-profiles".toByteArray(Charsets.UTF_8),
                File(game, "launcher_profiles.json") to "root-profiles".toByteArray(Charsets.UTF_8),
            )
            protectedFiles.forEach { (file, body) -> writeFile(file, body) }

            val inst = instance(game, "26.4")
            val diag = InstanceRepair.diagnose(gameDir, inst)
            assertEquals(listOf(InstanceIssueKind.VERSION_JSON_MISSING), diag.issues.map { it.kind }, "${diag.issues}")

            val mf = manifest("26.4" to "${server.baseUrl}/26.4.json")
            val events = java.util.Collections.synchronizedList(mutableListOf<RepairProgress>())
            val result = InstanceRepair.repair(
                gameDir = gameDir,
                instance = inst,
                preferences = DownloadPreferences(source = DownloadSource.AUTO),
                manifest = mf,
                manifestCacheFile = File(game, "platypus/manifest-cache.json").toFsPath(),
                onProgress = { events += it },
            )
            assertTrue(result is Outcome.Ok, "修复应成功：$result")
            val report = (result as Outcome.Ok).value
            assertTrue(report.ok, "剩余：${report.remaining}")
            assertEquals(listOf("26.4"), report.restoredVersions)
            val jsonFile = File(versionDir, "26.4.json")
            assertTrue(jsonFile.isFile, "应写回版本 json")
            assertEquals("26.4", parseVersionJson(jsonFile.readText(Charsets.UTF_8)).id)
            assertEquals(listOf("/26.4.json"), server.requested.toList(), "只应拉取缺失的版本 json")
            assertTrue(client.contentEquals(File(versionDir, "26.4.jar").readBytes()), "已有 jar 不应重下")
            assertTrue(lib.contentEquals(File(game, "libraries/probe/lib/1.0/lib-1.0.jar").readBytes()), "已有库不应重下")
            assertTrue(empty.contentEquals(File(game, "assets/indexes/empty.json").readBytes()), "已有资源索引不应重下")
            protectedFiles.forEach { (file, body) ->
                assertTrue(file.isFile, "受保护文件不应被删除：${file.path}")
                assertTrue(body.contentEquals(file.readBytes()), "受保护文件不应被改写：${file.path}")
            }
            listOf("versions", "assets", "libraries").forEach { name ->
                assertFalse(File(versionDir, name).exists(), "实例版本目录下不应出现嵌套的 $name：${File(versionDir, name).path}")
            }
            assertTrue(InstanceRepair.diagnose(gameDir, inst).healthy, "修复后应健康")
            val stages = events.toList().map { it.stage }
            assertEquals(RepairStage.DIAGNOSING, stages.first())
            assertEquals(RepairStage.DONE, stages.last())
            assertTrue(RepairStage.FIXING in stages, "单文件写回应报 FIXING：$stages")
            assertTrue(RepairStage.VERIFYING in stages, "应报 VERIFYING：$stages")
        } finally {
            server.close()
            deleteTree(root)
        }
    }

    @Test
    fun `single_file_json_fetch_returning_empty_falls_back_to_full_plan_restore`() = runBlocking {
        val root = tempDir()
        val game = File(root, "game").apply { mkdirs() }
        val gameDir = game.toFsPath()
        val client = bytes(5000, 23)
        val lib = bytes(6000, 24)
        val empty = "{}".toByteArray(Charsets.UTF_8)
        val server = LocalServer(
            routesFor = { base -> routesForVersion(base, "26.4", client, lib, empty) },
            dynamicRoutes = { path, attempt ->
                if (path == "/26.4.json" && attempt == 1) ByteArray(0) else null
            },
        )
        try {
            val versionDir = File(game, "versions/26.4").apply { mkdirs() }
            val guarded = linkedMapOf(
                File(game, "platypus/settings.json") to "fallback-settings".toByteArray(Charsets.UTF_8),
                File(game, "platypus/instances.json") to "fallback-instances".toByteArray(Charsets.UTF_8),
                File(versionDir, "options.txt") to "fallback-options".toByteArray(Charsets.UTF_8),
                File(versionDir, "saves/w1/level.dat") to "fallback-save".toByteArray(Charsets.UTF_8),
            )
            guarded.forEach { (file, body) -> writeFile(file, body) }
            val inst = instance(game, "26.4")
            val mf = manifest("26.4" to "${server.baseUrl}/26.4.json")
            val result = InstanceRepair.repair(
                gameDir = gameDir,
                instance = inst,
                preferences = DownloadPreferences(source = DownloadSource.AUTO),
                manifest = mf,
            )
            assertTrue(result is Outcome.Ok, "修复应成功：$result")
            val report = (result as Outcome.Ok).value
            assertTrue(report.ok, "剩余：${report.remaining}")
            assertEquals(listOf("26.4"), report.restoredVersions)
            assertEquals(2, server.requested.count { it == "/26.4.json" }, "单文件空返回后整版兜底应再取一次 json：${server.requested}")
            assertTrue(server.requested.contains("/client-26.4.jar"), "整版兜底应补回 jar：${server.requested}")
            assertTrue(server.requested.contains("/lib.jar"), "整版兜底应补回库：${server.requested}")
            assertTrue(server.requested.contains("/assets/empty.json"), "整版兜底应补回资源索引：${server.requested}")
            assertTrue(File(versionDir, "26.4.json").isFile)
            assertEquals("26.4", parseVersionJson(File(versionDir, "26.4.json").readText(Charsets.UTF_8)).id)
            assertTrue(client.contentEquals(File(versionDir, "26.4.jar").readBytes()))
            assertTrue(lib.contentEquals(File(game, "libraries/probe/lib/1.0/lib-1.0.jar").readBytes()))
            assertTrue(empty.contentEquals(File(game, "assets/indexes/empty.json").readBytes()))
            guarded.forEach { (file, body) ->
                assertTrue(file.isFile, "受保护文件不应被删除：${file.path}")
                assertTrue(body.contentEquals(file.readBytes()), "受保护文件不应被改写：${file.path}")
            }
            listOf("versions", "assets", "libraries").forEach { name ->
                assertFalse(File(versionDir, name).exists(), "整版兜底不应在实例版本目录下建嵌套 $name：${File(versionDir, name).path}")
            }
            assertTrue(InstanceRepair.diagnose(gameDir, inst).healthy, "修复后应健康")
        } finally {
            server.close()
            deleteTree(root)
        }
    }

    @Test
    fun `unreadable_json_is_preserved_as_broken_and_single_file_repair_replaces_it`() = runBlocking {
        val root = tempDir()
        val game = File(root, "game").apply { mkdirs() }
        val gameDir = game.toFsPath()
        val client = bytes(5000, 25)
        val lib = bytes(6000, 26)
        val empty = "{}".toByteArray(Charsets.UTF_8)
        val server = LocalServer { base -> routesForVersion(base, "26.4", client, lib, empty) }
        try {
            val versionDir = File(game, "versions/26.4").apply { mkdirs() }
            writeFile(File(versionDir, "26.4.jar"), client)
            writeFile(File(game, "libraries/probe/lib/1.0/lib-1.0.jar"), lib)
            writeFile(File(game, "assets/indexes/empty.json"), empty)
            val brokenBytes = "{not valid version json".toByteArray(Charsets.UTF_8)
            writeFile(File(versionDir, "26.4.json"), brokenBytes)
            val inst = instance(game, "26.4")
            val diag = InstanceRepair.diagnose(gameDir, inst)
            assertEquals(InstanceIssueKind.VERSION_JSON_UNREADABLE, diag.issues.single().kind, "${diag.issues}")
            val mf = manifest("26.4" to "${server.baseUrl}/26.4.json")
            val result = InstanceRepair.repair(
                gameDir = gameDir,
                instance = inst,
                preferences = DownloadPreferences(source = DownloadSource.AUTO),
                manifest = mf,
            )
            assertTrue(result is Outcome.Ok, "修复应成功：$result")
            val report = (result as Outcome.Ok).value
            assertTrue(report.ok, "剩余：${report.remaining}")
            assertEquals(listOf("/26.4.json"), server.requested.toList())
            val broken = File(versionDir, "26.4.json.broken")
            assertTrue(broken.isFile, "坏 json 应保留为 .broken")
            assertTrue(brokenBytes.contentEquals(broken.readBytes()), "坏 json 原文应完整保留")
            assertEquals("26.4", parseVersionJson(File(versionDir, "26.4.json").readText(Charsets.UTF_8)).id)
            assertTrue(InstanceRepair.diagnose(gameDir, inst).healthy, "修复后应健康")

            // 再坏一次：已存在的 .broken 不能被新的坏文件覆盖。
            writeFile(File(versionDir, "26.4.json"), "{second bad json".toByteArray(Charsets.UTF_8))
            val second = InstanceRepair.repair(
                gameDir = gameDir,
                instance = inst,
                preferences = DownloadPreferences(source = DownloadSource.AUTO),
                manifest = mf,
            )
            assertTrue(second is Outcome.Ok, "第二次修复应成功：$second")
            assertTrue((second as Outcome.Ok).value.ok, "第二次修复后应无剩余：${second.value.remaining}")
            assertTrue(brokenBytes.contentEquals(broken.readBytes()), "已有 .broken 不应被覆盖")
            assertEquals("26.4", parseVersionJson(File(versionDir, "26.4.json").readText(Charsets.UTF_8)).id)
        } finally {
            server.close()
            deleteTree(root)
        }
    }
}
