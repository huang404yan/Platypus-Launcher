package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceArchiveResult
import io.github.huang404yan.platypus.core.engine.instance.InstanceRestoreResult
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 备份 / 还原完成后那两句提示的措辞。
 *
 * 备份那句要把「包在哪」写进去：用户紧接着的动作通常是把这个 zip 拷到 U 盘或者网盘，
 * 只说「备份好了」等于让他自己去翻文件管理器。
 *
 * 还原那句要把「还没登记」说出来：文件确实躺进 versions/ 了，但内存、Java、隔离
 * 这些都还没记，卡片上的「登记」按钮才是下一步。漏掉这句，用户会以为还原没生效。
 */
class InstanceArchiveActionsTest {

    private fun tempFile(name: String): io.github.huang404yan.platypus.core.contract.fs.FsPath =
        Files.createTempDirectory("platypus-archive-text").toFile().toFsPath().child(name)

    private fun archiveResult(
        zipName: String = "1.20.1-fabric.zip",
        files: Int = 12,
        bytes: Long = 4096L,
        skipped: Int = 0,
    ): InstanceArchiveResult {
        val dir = Files.createTempDirectory("platypus-archive-text").toFile().toFsPath()
        return InstanceArchiveResult(
            zip = dir.child(zipName),
            instance = Instance(id = "1.20.1-fabric", name = "我的实例", gameVersion = "1.20.1", directory = dir.text),
            files = files,
            bytes = bytes,
            skipped = skipped,
        )
    }

    private fun restoreResult(
        versionId: String = "1.20.1-fabric",
        name: String = "我的实例",
        files: Int = 12,
        bytes: Long = 4096L,
    ): InstanceRestoreResult {
        val dir = Files.createTempDirectory("platypus-archive-text").toFile().toFsPath()
        return InstanceRestoreResult(
            versionId = versionId,
            dir = dir,
            instance = Instance(id = versionId, name = name, gameVersion = "1.20.1", directory = dir.text),
            files = files,
            bytes = bytes,
            exportedAt = 0L,
        )
    }

    @Test
    fun 备份完成要说清包名与文件数() {
        val text = backupResultText(archiveResult())
        assertTrue(text.startsWith("备份好了：1.20.1-fabric.zip（12 个文件，"), text)
    }

    @Test
    fun 备份没有跳过的文件时不提跳过() {
        val text = backupResultText(archiveResult())
        assertFalse(text.contains("没进包"), text)
    }

    @Test
    fun 备份有跳过的文件时要报数() {
        val text = backupResultText(archiveResult(skipped = 3))
        assertTrue(text.contains("有 3 个文件没进包"), text)
    }

    @Test
    fun 空实例备份也要把数写出来() {
        assertEquals(
            "备份好了：1.20.1-fabric.zip（0 个文件，0 B）。",
            backupResultText(archiveResult(files = 0, bytes = 0L)),
        )
    }

    @Test
    fun 还原完成要说清新版本名() {
        val text = restoreResultText(restoreResult())
        assertTrue(text.startsWith("还原好了：1.20.1-fabric（12 个文件，"), text)
    }

    @Test
    fun 还原后一定要提登记这一步() {
        // 文件已经在了但没登记，用户看不到「启动」，这句是唯一的路标。
        assertTrue(restoreResultText(restoreResult()).contains("登记"), restoreResultText(restoreResult()))
    }

    @Test
    fun 撞名换了编号时把列表里那个名字说出来() {
        val text = restoreResultText(restoreResult(versionId = "1.20.1-fabric_2", name = "1.20.1-fabric_2"))
        assertTrue(text.contains("1.20.1-fabric_2"), text)
    }

    @Test
    fun 名字与版本名不同时把名字念出来() {
        val text = restoreResultText(restoreResult(versionId = "还原出来的", name = "我的存档实例"))
        assertTrue(text.contains("「我的存档实例」"), text)
    }
}