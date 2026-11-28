package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.GameDir
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.mod.ModInstallProgress as ContractProgress
import io.github.huang404yan.platypus.core.contract.mod.ModInstallRequest
import io.github.huang404yan.platypus.core.contract.mod.ModInstallResult as ContractResult
import io.github.huang404yan.platypus.core.contract.mod.ModInstallStage
import io.github.huang404yan.platypus.core.contract.mod.ModVersionFile
import io.github.huang404yan.platypus.core.engine.download.DownloadFailure
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadProgress
import io.github.huang404yan.platypus.core.engine.download.DownloadReport
import io.github.huang404yan.platypus.core.engine.download.Downloader
import kotlinx.coroutines.CancellationException
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * [ModInstallEngine] 的单测。
 *
 * 下载器与哈希都是注入的，所以这里**一次网络都不发**。要验证的分支恰好是
 * 最不需要真连网络的那些：已存在就跳过、不是 jar 就拒、一个失败不牵连其它、取消要冒出去。
 */
class ModInstallEngineTest {

    private lateinit var root: File
    private lateinit var instanceDir: File

    @BeforeTest
    fun setUp() {
        root = createTempDirectory("platypus-mod-install-").toFile()
        instanceDir = File(root, "instance").apply { mkdirs() }
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    /** 把内容写进目标路径的假下载器，顺便记下被请求的地址。 */
    private class FakeDownloader(
        private val body: String = "jar-bytes",
        private val failure: String? = null,
        private val progressTick: Boolean = false,
    ) : Downloader {
        val requested = mutableListOf<DownloadItem>()

        override suspend fun download(
            items: List<DownloadItem>,
            onProgress: (DownloadProgress) -> Unit,
        ): DownloadReport {
            requested += items
            if (progressTick) {
                onProgress(DownloadProgress(completedFiles = 0, totalFiles = items.size, completedBytes = 3, totalBytes = 9))
            }
            if (failure != null) {
                return DownloadReport(succeeded = 0, failures = items.map { DownloadFailure(it, failure) })
            }
            for (item in items) {
                File(item.target).apply { parentFile?.mkdirs() }.writeText(body)
            }
            return DownloadReport(succeeded = items.size, failures = emptyList())
        }
    }

    /** 永远抛取消的下载器：用来验「取消必须原样冒出去」。 */
    private class CancellingDownloader : Downloader {
        override suspend fun download(
            items: List<DownloadItem>,
            onProgress: (DownloadProgress) -> Unit,
        ): DownloadReport = throw CancellationException("用户点了取消")
    }

    private fun file(
        slug: String = "sodium",
        fileName: String = "sodium-1.0.jar",
        sha1: String? = null,
        size: Long = -1L,
    ) = ModVersionFile(
        projectSlug = slug,
        versionNumber = "1.0",
        fileName = fileName,
        url = "https://example.invalid/" + fileName,
        sha1 = sha1,
        size = size,
    )

    private fun engine(downloader: Downloader, hash: (FsPath) -> String = { "deadbeef" }) =
        ModInstallEngine(downloader = downloader, hashOf = hash, dirOf = { dir -> fsPathOf(dir.path) })

    private fun ok(result: Outcome<ContractResult>): ContractResult {
        val value = (result as? Outcome.Ok<*>)?.value
        assertNotNull(value, "期望 Ok，实际是 " + result)
        return value as ContractResult
    }

    @Test
    fun `装一个文件会落到 mods 目录并报回结果`() = runBlocking<Unit> {
        val downloader = FakeDownloader()
        val result = engine(downloader).install(
            ModInstallRequest(GameDir(instanceDir.path), listOf(file())),
        )

        val installed = ok(result).installed
        assertEquals(1, installed.size)
        assertEquals("sodium-1.0.jar", installed[0].fileName)
        val target = File(instanceDir, "mods/sodium-1.0.jar")
        assertTrue(target.isFile, "文件应该真落到 mods/ 下")
        assertEquals(target.absolutePath.replace('\\', '/'), installed[0].path)
        assertEquals(1, downloader.requested.size)
    }

    @Test
    fun `已经在且 sha1 对得上就跳过不重下`() = runBlocking<Unit> {
        val mods = File(instanceDir, "mods").apply { mkdirs() }
        File(mods, "sodium-1.0.jar").writeText("已存在的")
        val downloader = FakeDownloader()

        val result = engine(downloader, hash = { "abc123" }).install(
            ModInstallRequest(GameDir(instanceDir.path), listOf(file(sha1 = "abc123"))),
        )

        val value = ok(result)
        assertEquals(1, value.skipped.size)
        assertEquals(0, value.installed.size)
        assertTrue(value.complete, "跳过不算失败")
        assertTrue(downloader.requested.isEmpty(), "对得上就不该发请求")
    }

    @Test
    fun `sha1 对不上就重下`() = runBlocking<Unit> {
        val mods = File(instanceDir, "mods").apply { mkdirs() }
        File(mods, "sodium-1.0.jar").writeText("旧内容")
        val downloader = FakeDownloader(body = "新内容")

        val result = engine(downloader, hash = { "abc123" }).install(
            ModInstallRequest(GameDir(instanceDir.path), listOf(file(sha1 = "ff0000"))),
        )

        assertEquals(1, ok(result).installed.size)
        assertEquals(1, downloader.requested.size, "对不上必须重下")
        assertEquals("新内容", File(instanceDir, "mods/sodium-1.0.jar").readText())
    }

    @Test
    fun `overwrite 打开时对得上也重下`() = runBlocking<Unit> {
        val mods = File(instanceDir, "mods").apply { mkdirs() }
        File(mods, "sodium-1.0.jar").writeText("旧内容")
        val downloader = FakeDownloader(body = "新内容")

        val result = engine(downloader, hash = { "abc123" }).install(
            ModInstallRequest(GameDir(instanceDir.path), listOf(file(sha1 = "abc123")), overwrite = true),
        )

        assertEquals(1, ok(result).installed.size)
        assertEquals(1, downloader.requested.size)
    }

    @Test
    fun `不是 jar 的文件直接拒掉且不发请求`() = runBlocking<Unit> {
        val downloader = FakeDownloader()
        val result = engine(downloader).install(
            ModInstallRequest(GameDir(instanceDir.path), listOf(file(fileName = "readme.txt"))),
        )

        val value = ok(result)
        assertEquals(1, value.failed.size)
        assertTrue(value.failed[0].reason.contains("jar"), "原因里要说清是 jar 的事")
        assertTrue(downloader.requested.isEmpty())
    }

    @Test
    fun `文件名带目录时只取最后一段`() = runBlocking<Unit> {
        val result = engine(FakeDownloader()).install(
            ModInstallRequest(GameDir(instanceDir.path), listOf(file(fileName = "sub/dir/deep-2.0.jar"))),
        )

        assertEquals("deep-2.0.jar", ok(result).installed.single().fileName)
        assertTrue(File(instanceDir, "mods/deep-2.0.jar").isFile)
        assertTrue(!File(instanceDir, "mods/sub").exists(), "不该在 mods/ 下造子目录")
    }

    @Test
    fun `一个下载失败不影响同批的其它文件`() = runBlocking<Unit> {
        // 第一件走失败下载器、第二件走正常下载器：靠「按文件名分流」的假下载器模拟
        val downloader = object : Downloader {
            override suspend fun download(
                items: List<DownloadItem>,
                onProgress: (DownloadProgress) -> Unit,
            ): DownloadReport {
                return items.map {
                    if (it.target.contains("bad")) {
                        DownloadFailure(it, "连接被重置")
                    } else {
                        File(it.target).writeText("ok")
                        null
                    }
                }.filterNotNull().let { DownloadReport(succeeded = items.size - it.size, failures = it) }
            }
        }

        val result = engine(downloader).install(
            ModInstallRequest(
                GameDir(instanceDir.path),
                listOf(file(slug = "bad", fileName = "bad-1.0.jar"), file(slug = "good", fileName = "good-1.0.jar")),
            ),
        )

        val value = ok(result)
        assertEquals(1, value.installed.size, "好的那个要装进去")
        assertEquals(1, value.failed.size)
        assertEquals("bad-1.0.jar", value.failed[0].fileName)
        assertTrue(value.failed[0].reason.contains("连接被重置"), "失败原因要原样带上")
        assertTrue(!value.complete, "有失败时 complete 必须是 false")
    }

    @Test
    fun `进度回调先报下载再报落盘`() = runBlocking<Unit> {
        val seen = mutableListOf<ModInstallStage>()
        engine(FakeDownloader(progressTick = true)).install(
            ModInstallRequest(GameDir(instanceDir.path), listOf(file())),
        ) { p: ContractProgress -> seen += p.stage }

        assertTrue(seen.contains(ModInstallStage.DOWNLOAD), "要报下载阶段，实际：" + seen)
        assertTrue(seen.contains(ModInstallStage.PLACE), "要报落盘阶段，实际：" + seen)
        assertTrue(seen.indexOf(ModInstallStage.DOWNLOAD) < seen.indexOf(ModInstallStage.PLACE), "顺序不能反")
    }

    @Test
    fun `下载报成功但文件不在时算失败`() = runBlocking<Unit> {
        val liar = object : Downloader {
            override suspend fun download(
                items: List<DownloadItem>,
                onProgress: (DownloadProgress) -> Unit,
            ): DownloadReport = DownloadReport(succeeded = items.size, failures = emptyList())
        }

        val value = ok(engine(liar).install(ModInstallRequest(GameDir(instanceDir.path), listOf(file()))))
        assertEquals(1, value.failed.size)
        assertEquals(0, value.installed.size)
        assertTrue(value.failed[0].reason.contains("文件不在"), "要说清是文件没落地")
    }

    @Test
    fun `取消要原样抛出去而不是收成结果`() = runBlocking<Unit> {
        try {
            engine(CancellingDownloader()).install(
                ModInstallRequest(GameDir(instanceDir.path), listOf(file())),
            )
            fail("取消必须冒出来，不能返回 Outcome")
        } catch (e: CancellationException) {
            assertEquals("用户点了取消", e.message)
        }
    }

    @Test
    fun `空批次返回空结果不算失败`() = runBlocking<Unit> {
        val value = ok(engine(FakeDownloader()).install(ModInstallRequest(GameDir(instanceDir.path), emptyList())))
        assertTrue(value.installed.isEmpty())
        assertTrue(value.failed.isEmpty())
        assertTrue(value.complete)
        assertNull(value.installed.firstOrNull())
    }
}
