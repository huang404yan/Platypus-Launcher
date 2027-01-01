package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.ModQuery
import io.github.huang404yan.platypus.core.contract.mod.ModSource
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModUpdateCheckerTest {

    private fun tempDir(name: String): File =
        Files.createTempDirectory("platypus-update-" + name).toFile().also { it.deleteOnExit() }

    private fun write(dir: File, name: String, text: String): File {
        val f = File(dir, name)
        f.writeText(text, Charsets.UTF_8)
        return f
    }

    @Test
    fun `空文件 sha1 是已知常量`() {
        val dir = tempDir("sha1-empty")
        val empty = write(dir, "empty.jar", "")
        assertEquals("da39a3ee5e6b4b0d3255bfef95601890afd80709", ModUpdateChecker.sha1Of(empty.toFsPath()))
    }

    @Test
    fun `abc 的 sha1 是已知常量`() {
        val dir = tempDir("sha1-abc")
        val f = write(dir, "abc.jar", "abc")
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", ModUpdateChecker.sha1Of(f.toFsPath()))
    }

    @Test
    fun `hex 每字节补足两位`() {
        assertEquals("00010f10ff", ModUpdateChecker.hex(byteArrayOf(0, 1, 15, 16, -1)))
    }

    @Test
    fun `读不存在的文件说清是哪个`() {
        val dir = tempDir("sha1-missing")
        val e = assertFailsWith<java.io.IOException> {
            ModUpdateChecker.sha1Of(File(dir, "nope.jar").toFsPath())
        }
        assertTrue(e.message.orEmpty().contains("nope.jar"), e.message.orEmpty())
    }

    @Test
    fun `请求体里每个哈希各自带引号`() {
        val body = ModUpdateChecker.versionFilesBody(listOf("aaa", "bbb"))
        assertEquals("""{"hashes":["aaa","bbb"],"algorithm":"sha1"}""", body)
    }

    @Test
    fun `单个哈希的请求体不会被粘在一起`() {
        assertEquals(
            """{"hashes":["abc"],"algorithm":"sha1"}""",
            ModUpdateChecker.versionFilesBody(listOf("abc")),
        )
    }

    @Test
    fun `请求体可以被 JSON 解析回同样的哈希列表`() {
        val body = ModUpdateChecker.versionFilesBody(listOf("a1", "b2", "c3"))
        val parsed = kotlinx.serialization.json.Json
            .parseToJsonElement(body)
            .let { it as kotlinx.serialization.json.JsonObject }
        val hashes = (parsed["hashes"] as kotlinx.serialization.json.JsonArray).map {
            (it as kotlinx.serialization.json.JsonPrimitive).content
        }
        assertEquals(listOf("a1", "b2", "c3"), hashes)
    }

    @Test
    fun `按一百条一批切开`() {
        val items = (1..250).toList()
        val batches = ModUpdateChecker.batches(items)
        assertEquals(3, batches.size)
        assertEquals(100, batches[0].size)
        assertEquals(100, batches[1].size)
        assertEquals(50, batches[2].size)
        assertEquals(250, batches.sumOf { it.size })
    }

    @Test
    fun `空列表切出来是零批`() {
        assertTrue(ModUpdateChecker.batches(emptyList<Int>()).isEmpty())
    }

    @Test
    fun `版本号字符串相同才算最新`() {
        assertTrue(ModUpdateResult.compareVersions("0.5.11", "0.5.11"))
        assertTrue(ModUpdateResult.compareVersions(" 0.5.11 ", "0.5.11"))
        assertTrue(ModUpdateResult.compareVersions("1.0-BETA", "1.0-beta"))
        assertTrue(!ModUpdateResult.compareVersions("0.5.11", "0.5.12"))
        // 写法不同就当成不同版本：宁可多提示一次更新，也不静默漏掉
        assertTrue(!ModUpdateResult.compareVersions("1.2", "1.2.0"))
    }

    private fun lookup(version: String) = ModVersionLookup(
        sha1 = "a".repeat(40),
        projectId = "proj1",
        versionNumber = version,
        fileName = "sodium-1.0.jar",
    )

    private fun latest(version: String) = ModVersionFile(
        projectSlug = "sodium",
        versionNumber = version,
        fileName = "sodium-" + version + ".jar",
        url = "https://example.invalid/sodium.jar",
        sha1 = null,
        size = 1L,
    )

    @Test
    fun `Modrinth 不认识的文件归到 NOT_ON_MODRINTH`() {
        val result = ModUpdateResult("mymod.jar", "b".repeat(40))
        assertEquals(ModUpdateStatus.NOT_ON_MODRINTH, result.status)
        assertEquals("mymod.jar", result.title)
        assertEquals("", result.currentVersion)
        assertNull(result.latestVersion)
    }

    @Test
    fun `认得出但没有适配版本归到 NO_COMPATIBLE_VERSION`() {
        val result = ModUpdateResult("sodium.jar", "c".repeat(40), lookup = lookup("0.5.11"))
        assertEquals(ModUpdateStatus.NO_COMPATIBLE_VERSION, result.status)
        assertEquals("0.5.11", result.currentVersion)
        assertNull(result.latestVersion)
    }

    @Test
    fun `版本相同是 UP_TO_DATE`() {
        val result = ModUpdateResult(
            "sodium.jar", "d".repeat(40),
            lookup = lookup("0.5.11"),
            latest = latest("0.5.11"),
        )
        assertEquals(ModUpdateStatus.UP_TO_DATE, result.status)
    }

    @Test
    fun `版本更高是 OUTDATED 且带新旧两个号`() {
        val result = ModUpdateResult(
            "sodium.jar", "e".repeat(40),
            lookup = lookup("0.5.11"),
            latest = latest("0.6.0"),
            project = ModProject("sodium", "Sodium", "渲染优化", "jellysquid3", 250_000_000L, "proj1"),
        )
        assertEquals(ModUpdateStatus.OUTDATED, result.status)
        assertEquals("Sodium", result.title)
        assertEquals("0.5.11", result.currentVersion)
        assertEquals("0.6.0", result.latestVersion)
    }

    @Test
    fun `项目标题为空时退回文件名`() {
        val result = ModUpdateResult(
            "sodium.jar", "f".repeat(40),
            lookup = lookup("0.5.11"),
            latest = latest("0.5.11"),
            project = ModProject("sodium", "   ", "", null, 0L, "proj1"),
        )
        assertEquals("sodium.jar", result.title)
    }

    private fun jarWithSha(dir: File, name: String = "sodium-1.0.jar", text: String = "abc"): String =
        ModUpdateChecker.sha1Of(write(dir, name, text).toFsPath())

    private fun lookupBody(sha1: String, version: String = "0.5.11", projectId: String = "proj1"): String =
        "{\"$sha1\":{\"project_id\":\"$projectId\",\"version_number\":\"$version\"," +
            "\"files\":[{\"primary\":true,\"filename\":\"sodium-$version.jar\"}]}}"

    private class FakeModSource(
        private val versionsResult: suspend (String) -> Outcome<List<ModVersionFile>> = { Outcome.Ok(emptyList()) },
        private val projectsResult: suspend (List<String>) -> Outcome<Map<String, ModProject>> = { Outcome.Ok(emptyMap()) },
    ) : ModSource {
        val versionCalls: MutableList<String> = CopyOnWriteArrayList()
        val projectCalls: MutableList<List<String>> = CopyOnWriteArrayList()

        override suspend fun search(query: ModQuery): Outcome<List<ModProject>> = Outcome.Ok(emptyList())

        override suspend fun versionsOf(
            slug: String,
            gameVersion: String?,
            loader: LoaderKind,
        ): Outcome<List<ModVersionFile>> {
            versionCalls += slug
            return versionsResult(slug)
        }

        override suspend fun projects(ids: List<String>): Outcome<Map<String, ModProject>> {
            projectCalls += ids
            return projectsResult(ids)
        }
    }

    @Test
    fun `没有 jar 时不发请求且成功返回空列表`() = runBlocking {
        val dir = tempDir("check-empty")
        val done = ModUpdateChecker.check(
            dir.toFsPath(), "1.21", LoaderKind.FABRIC,
            postJson = { _, _, _ -> error("空目录不该发查找请求") },
        )
        assertEquals(Outcome.Ok(emptyList<ModUpdateResult>()), done)
    }

    @Test
    fun `查找请求失败返回失败而不是空列表`() = runBlocking {
        val dir = tempDir("check-lookup-io")
        jarWithSha(dir)
        val done = ModUpdateChecker.check(
            dir.toFsPath(), "1.21", LoaderKind.FABRIC,
            source = FakeModSource(),
            postJson = { _, _, _ -> throw IOException("网络断了") },
        )
        val failed = assertIs<Outcome.Failed>(done)
        assertEquals(ModUpdateChecker.STAGE_LOOKUP, failed.reason.stage)
        assertEquals("网络断了", failed.reason.message)
    }

    @Test
    fun `查找响应解析不了时返回失败`() = runBlocking {
        val dir = tempDir("check-lookup-parse")
        jarWithSha(dir)
        val done = ModUpdateChecker.check(
            dir.toFsPath(), "1.21", LoaderKind.FABRIC,
            source = FakeModSource(),
            postJson = { _, _, _ -> "不是 JSON" },
        )
        val failed = assertIs<Outcome.Failed>(done)
        assertEquals(ModUpdateChecker.STAGE_LOOKUP, failed.reason.stage)
        assertTrue(failed.reason.message.isNotBlank())
    }

    @Test
    fun `查找请求被取消时原样抛出而不是失败`() = runBlocking {
        val dir = tempDir("check-lookup-cancel")
        jarWithSha(dir)
        val thrown = assertFailsWith<CancellationException> {
            ModUpdateChecker.check(
                dir.toFsPath(), "1.21", LoaderKind.FABRIC,
                source = FakeModSource(),
                postJson = { _, _, _ -> throw CancellationException("查找被取消") },
            )
        }
        assertEquals("查找被取消", thrown.message)
    }

    @Test
    fun `版本查询失败返回失败而不是没有兼容版本`() = runBlocking {
        val dir = tempDir("check-versions-failed")
        val sha = jarWithSha(dir)
        val reason = FailureReason(stage = "versions", message = "版本接口暂时不可用", hint = "稍后重试")
        val done = ModUpdateChecker.check(
            dir.toFsPath(), "1.21", LoaderKind.FABRIC,
            source = FakeModSource(versionsResult = { Outcome.Failed(reason) }),
            postJson = { _, _, _ -> lookupBody(sha) },
        )
        val failed = assertIs<Outcome.Failed>(done)
        assertEquals(reason, failed.reason)
    }

    @Test
    fun `版本查询时取消原样抛出而不是变成失败或空结果`() = runBlocking {
        val dir = tempDir("check-versions-cancel")
        val sha = jarWithSha(dir)
        val thrown = assertFailsWith<CancellationException> {
            ModUpdateChecker.check(
                dir.toFsPath(), "1.21", LoaderKind.FABRIC,
                source = FakeModSource(versionsResult = { throw CancellationException("版本查询被取消") }),
                postJson = { _, _, _ -> lookupBody(sha) },
            )
        }
        assertEquals("版本查询被取消", thrown.message)
    }

    @Test
    fun `来源返回已取消时检查结果也原样透传`() = runBlocking {
        val dir = tempDir("check-versions-cancelled")
        val sha = jarWithSha(dir)
        val done = ModUpdateChecker.check(
            dir.toFsPath(), "1.21", LoaderKind.FABRIC,
            source = FakeModSource(versionsResult = { Outcome.Cancelled }),
            postJson = { _, _, _ -> lookupBody(sha) },
        )
        assertTrue(done === Outcome.Cancelled)
    }

    @Test
    fun `来源明确返回空列表时才算没有兼容版本`() = runBlocking {
        val dir = tempDir("check-no-compatible")
        val sha = jarWithSha(dir)
        val done = ModUpdateChecker.check(
            dir.toFsPath(), "1.21", LoaderKind.FABRIC,
            source = FakeModSource(versionsResult = { Outcome.Ok(emptyList()) }),
            postJson = { _, _, _ -> lookupBody(sha) },
        )
        val results = assertIs<Outcome.Ok<List<ModUpdateResult>>>(done).value
        assertEquals(1, results.size)
        assertEquals(ModUpdateStatus.NO_COMPATIBLE_VERSION, results[0].status)
    }

    @Test
    fun `正常路径仍给出可更新结论`() = runBlocking {
        val dir = tempDir("check-outdated")
        val sha = jarWithSha(dir)
        val project = ModProject("sodium", "Sodium", "渲染优化", "jellysquid3", 250_000_000L, "proj1")
        val done = ModUpdateChecker.check(
            dir.toFsPath(), "1.21", LoaderKind.FABRIC,
            source = FakeModSource(
                versionsResult = { Outcome.Ok(listOf(latest("0.6.0"))) },
                projectsResult = { Outcome.Ok(mapOf("proj1" to project)) },
            ),
            postJson = { _, _, _ -> lookupBody(sha) },
        )
        val results = assertIs<Outcome.Ok<List<ModUpdateResult>>>(done).value
        assertEquals(1, results.size)
        assertEquals(ModUpdateStatus.OUTDATED, results[0].status)
        assertEquals("Sodium", results[0].title)
        assertEquals("0.6.0", results[0].latestVersion)
    }

    @Test
    fun `项目名查询失败时退回文件名且不影响版本结论`() = runBlocking {
        val dir = tempDir("check-projects-failed")
        val sha = jarWithSha(dir)
        val done = ModUpdateChecker.check(
            dir.toFsPath(), "1.21", LoaderKind.FABRIC,
            source = FakeModSource(
                versionsResult = { Outcome.Ok(listOf(latest("0.6.0"))) },
                projectsResult = { Outcome.Failed(FailureReason("projects", "项目接口挂了")) },
            ),
            postJson = { _, _, _ -> lookupBody(sha) },
        )
        val results = assertIs<Outcome.Ok<List<ModUpdateResult>>>(done).value
        assertEquals(ModUpdateStatus.OUTDATED, results[0].status)
        assertEquals("sodium-1.0.jar", results[0].title)
    }

    @Test
    fun `一批 jar 只发一次哈希查询且同一模组的版本列表只查一次`() = runBlocking {
        val dir = tempDir("check-batch-concurrent")
        val shaA = jarWithSha(dir, "a-sodium.jar", "alpha")
        val shaB = jarWithSha(dir, "b-sodium.jar", "beta")
        val shaC = jarWithSha(dir, "c-lithium.jar", "gamma")
        val bodies = CopyOnWriteArrayList<String>()
        val source = FakeModSource(
            versionsResult = { slug ->
                Outcome.Ok(listOf(ModVersionFile(slug, "0.6.0", "$slug-0.6.0.jar", "https://example.invalid/$slug-0.6.0.jar")))
            },
            projectsResult = { ids ->
                Outcome.Ok(ids.associateWith { id ->
                    when (id) {
                        "proj1" -> ModProject("sodium", "Sodium", projectId = "proj1")
                        else -> ModProject("lithium", "Lithium", projectId = "proj2")
                    }
                })
            },
        )
        val done = ModUpdateChecker.check(
            dir.toFsPath(), "1.21", LoaderKind.FABRIC,
            source = source,
            concurrency = 2,
            postJson = { _, body, _ ->
                bodies += body
                "{" +
                    "\"$shaA\":{\"project_id\":\"proj1\",\"version_number\":\"0.5.11\",\"files\":[{\"primary\":true,\"filename\":\"a-sodium.jar\"}]}," +
                    "\"$shaB\":{\"project_id\":\"proj1\",\"version_number\":\"0.5.11\",\"files\":[{\"primary\":true,\"filename\":\"b-sodium.jar\"}]}," +
                    "\"$shaC\":{\"project_id\":\"proj2\",\"version_number\":\"0.3.0\",\"files\":[{\"primary\":true,\"filename\":\"c-lithium.jar\"}]}" +
                    "}"
            },
        )
        val results = assertIs<Outcome.Ok<List<ModUpdateResult>>>(done).value
        assertEquals(listOf("a-sodium.jar", "b-sodium.jar", "c-lithium.jar"), results.map { it.fileName })
        assertEquals(listOf("Sodium", "Sodium", "Lithium"), results.map { it.title })
        results.forEach { assertEquals(ModUpdateStatus.OUTDATED, it.status) }
        assertEquals(1, bodies.size, "三个 sha1 应合成一次 /version_files 请求")
        assertTrue(bodies.single().contains(shaA) && bodies.single().contains(shaB) && bodies.single().contains(shaC))
        assertEquals(setOf("sodium", "lithium"), source.versionCalls.toSet(), "同一模组的两份 jar 只查一次版本列表")
        assertEquals(2, source.versionCalls.size)
        assertEquals(listOf(listOf("proj1", "proj2")), source.projectCalls)
    }

    @Test
    fun `版本查询有界并发且结果全部正确`() = runBlocking {
        val dir = tempDir("check-bounded")
        val shas = (1..4).map { index ->
            jarWithSha(dir, "mod-$index.jar", "payload-$index") to "proj$index"
        }
        val active = AtomicInteger()
        val peak = AtomicInteger()
        val startedTwo = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val source = FakeModSource(
            versionsResult = { slug ->
                val now = active.incrementAndGet()
                peak.updateAndGet { maxOf(it, now) }
                if (active.get() >= 2) startedTwo.complete(Unit)
                try {
                    release.await()
                    Outcome.Ok(listOf(ModVersionFile(slug, "2.0.0", "$slug.jar", "https://example.invalid/$slug.jar")))
                } finally {
                    active.decrementAndGet()
                }
            },
            projectsResult = { ids ->
                Outcome.Ok(ids.associateWith { id -> ModProject("slug-$id", id, projectId = id) })
            },
        )
        val body = shas.joinToString(",", "{", "}") { (sha, projectId) ->
            "\"$sha\":{\"project_id\":\"$projectId\",\"version_number\":\"1.0.0\",\"files\":[{\"primary\":true,\"filename\":\"mod-$projectId.jar\"}]}"
        }
        val job = async(Dispatchers.Default) {
            ModUpdateChecker.check(
                dir.toFsPath(), "1.21", LoaderKind.FABRIC,
                source = source,
                concurrency = 2,
                postJson = { _, _, _ -> body },
            )
        }
        withTimeout(5_000) { startedTwo.await() }
        assertEquals(2, peak.get(), "同时进行的版本查询不能超过设定的并发数 2")
        release.complete(Unit)
        val results = assertIs<Outcome.Ok<List<ModUpdateResult>>>(job.await()).value
        assertEquals(4, results.size)
        assertEquals(listOf("mod-1.jar", "mod-2.jar", "mod-3.jar", "mod-4.jar"), results.map { it.fileName })
        results.forEach {
            assertEquals(ModUpdateStatus.OUTDATED, it.status)
            assertEquals("2.0.0", it.latestVersion)
        }
        assertTrue(peak.get() <= 2, "并发峰值应为 2，实际 " + peak.get())
        assertEquals(4, source.versionCalls.size)
    }

    @Test
    fun `取消后不再发起新的版本查询并原样抛出取消`() = runBlocking {
        val dir = tempDir("check-cancel-concurrent")
        val shas = (1..4).map { index ->
            jarWithSha(dir, "mod-$index.jar", "cancel-$index") to "proj$index"
        }
        val started = AtomicInteger()
        val startedTwo = CompletableDeferred<Unit>()
        val source = FakeModSource(
            versionsResult = {
                if (started.incrementAndGet() >= 2) startedTwo.complete(Unit)
                awaitCancellation()
            },
            projectsResult = { ids ->
                Outcome.Ok(ids.associateWith { id -> ModProject("slug-$id", id, projectId = id) })
            },
        )
        val body = shas.joinToString(",", "{", "}") { (sha, projectId) ->
            "\"$sha\":{\"project_id\":\"$projectId\",\"version_number\":\"1.0.0\",\"files\":[{\"primary\":true,\"filename\":\"mod-$projectId.jar\"}]}"
        }
        val job = launch(Dispatchers.Default) {
            ModUpdateChecker.check(
                dir.toFsPath(), "1.21", LoaderKind.FABRIC,
                source = source,
                concurrency = 2,
                postJson = { _, _, _ -> body },
            )
        }
        withTimeout(5_000) { startedTwo.await() }
        delay(80)
        assertEquals(2, started.get(), "并发封顶后取消前不应再发起新的版本查询")
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
        delay(50)
        assertEquals(2, started.get(), "取消后其余排队请求不能再发出去")
    }
}
