package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.download.DownloadFailure
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.download.DownloadProgress
import io.github.huang404yan.platypus.core.engine.download.DownloadReport
import io.github.huang404yan.platypus.core.engine.download.Downloader
import io.github.huang404yan.platypus.core.engine.modpack.ModpackFile
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 补「没装齐的那几个文件」。
 *
 * 这组用例守的是三句用户能看到的话必须与磁盘事实一致：补齐了才说齐了、没补齐要说出
 * 是哪几个、清单条目没带下载信息时不许假装成功。
 */
class ModpackRepairTest {

    private lateinit var root: File

    @BeforeTest
    fun setUp() {
        root = createTempDirectory("platypus-repair-").toFile()
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    /** 把每个下载项按填好的内容写到它的目标路径上，模拟「下成功了」。 */
    private fun downloaderWriting(bodies: Map<String, ByteArray>): Downloader =
        object : Downloader {
            override suspend fun download(
                items: List<DownloadItem>,
                onProgress: (DownloadProgress) -> Unit,
            ): DownloadReport {
                var succeeded = 0
                for (item in items) {
                    val body = bodies[item.url] ?: continue
                    val target = File(item.target)
                    target.parentFile?.mkdirs()
                    target.writeBytes(body)
                    succeeded++
                }
                return DownloadReport(succeeded = succeeded, failures = emptyList())
            }
        }

    private fun issueOf(path: String, body: String) =
        ModpackFileIssue(
            path = path,
            reason = "文件不存在",
            file = ModpackFile(path = path, url = "https://example.invalid/" + path, size = body.toByteArray().size.toLong()),
        )

    @Test
    fun 补齐之后核得干净且不再报问题() = runBlocking {
        val issues = listOf(issueOf("mods/a.jar", "alpha"), issueOf("mods/b.jar", "beta-beta"))

        val done = ModpackRepair.repair(
            root.toFsPath(),
            issues,
            downloader = downloaderWriting(
                mapOf(
                    "https://example.invalid/mods/a.jar" to "alpha".toByteArray(),
                    "https://example.invalid/mods/b.jar" to "beta-beta".toByteArray(),
                ),
            ),
        )

        val result = (done as? Outcome.Ok)?.value
        assertTrue(result != null, "应补成功：" + done)
        assertEquals(2, result.planned, "两个文件都该在计划里")
        assertTrue(result.ok, "剩余问题应为空：" + result.remaining)
        assertEquals("", ModpackRepair.describe(result), "补齐了就不该再说问题")
        assertEquals("alpha", File(root, "mods/a.jar").readText(), "落点必须是实例目录下的同一个相对路径")
    }

    @Test
    fun 下载器报失败时如实说哪几个没下来() = runBlocking {
        val issues = listOf(issueOf("mods/a.jar", "alpha"))
        val failing = object : Downloader {
            override suspend fun download(
                items: List<DownloadItem>,
                onProgress: (DownloadProgress) -> Unit,
            ): DownloadReport = DownloadReport(
                succeeded = 0,
                failures = items.map { DownloadFailure(it, "连不上") },
            )
        }

        val done = ModpackRepair.repair(root.toFsPath(), issues, downloader = failing)

        val result = (done as? Outcome.Ok)?.value
        assertTrue(result != null, "下载失败不抛异常，折进结果：" + done)
        assertTrue(!result.ok, "文件没落盘就不该说齐了")
        val text = ModpackRepair.describe(result)
        assertTrue(text.contains("还是没下下来"), "应指出没下来：" + text)
        assertTrue(text.contains("a.jar"), "应带文件名：" + text)
    }

    @Test
    fun 下载说成功但内容不对时指向核对结果() = runBlocking {
        // 写进去的内容与清单体积不符：下载器说成功，磁盘上却是错的，这正是要再核一遍的理由。
        val issues = listOf(issueOf("mods/a.jar", "alpha"))

        val done = ModpackRepair.repair(
            root.toFsPath(),
            issues,
            downloader = downloaderWriting(mapOf("https://example.invalid/mods/a.jar" to "x".toByteArray())),
        )

        val result = (done as? Outcome.Ok)?.value
        assertTrue(result != null, "应返回结果：" + done)
        assertTrue(!result.ok, "内容对不上就不该说齐了")
        val text = ModpackRepair.describe(result)
        assertTrue(text.contains("和清单还是对不上"), "应指向核对结果：" + text)
    }

    @Test
    fun 清单条目没带下载信息时明说补不了() = runBlocking {
        val bare = listOf(ModpackFileIssue("mods/a.jar", "文件不存在"))

        val done = ModpackRepair.repair(root.toFsPath(), bare, downloader = downloaderWriting(emptyMap()))

        val failed = done as? Outcome.Failed
        assertTrue(failed != null, "不该假装成功：" + done)
        assertTrue(failed.reason.message.contains("补不了"), "要说明补不了：" + failed.reason.message)
        assertTrue(failed.reason.hint != null && failed.reason.hint.isNotBlank(), "要给出路：" + failed.reason.hint)
    }
}
