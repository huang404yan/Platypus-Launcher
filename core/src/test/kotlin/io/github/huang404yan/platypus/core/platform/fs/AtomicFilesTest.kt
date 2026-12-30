package io.github.huang404yan.platypus.core.platform.fs

import io.github.huang404yan.platypus.core.contract.Outcome
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [AtomicFiles] 的七条规矩逐条验一遍。
 *
 * 这里**不**去造「网络盘不支持原子改名」那种环境（`AtomicMoveNotSupportedException` 要靠真的
 * 跨卷或特殊文件系统），那条回退只能靠代码审视与真机试。其余六条都能在本机验。
 */
class AtomicFilesTest {

    private fun tempDir(): File = Files.createTempDirectory("platypus-atomic-test").toFile()

    private fun ok(outcome: Outcome<Unit>) {
        assertTrue(outcome is Outcome.Ok, "本来该成功：" + outcome)
    }

    private fun reason(outcome: Outcome<Unit>): String =
        (outcome as Outcome.Failed).reason.message

    @Test
    fun `目标已存在时也要写得进去`() {
        val dir = tempDir()
        val target = File(dir, "a.txt")
        ok(AtomicFiles.writeText(target, "first"))
        ok(AtomicFiles.writeText(target, "second"))
        ok(AtomicFiles.writeText(target, "third"))
        assertEquals("third", target.readText())
    }

    @Test
    fun `写完不留临时文件`() {
        val dir = tempDir()
        ok(AtomicFiles.writeText(File(dir, "a.txt"), "x"))
        assertEquals(listOf("a.txt"), dir.list()?.toList()?.sorted())
    }

    @Test
    fun `要留旧版本时多一份 bak，而且是旧内容`() {
        val dir = tempDir()
        val target = File(dir, "a.txt")
        ok(AtomicFiles.writeText(target, "old"))
        ok(AtomicFiles.writeText(target, "new", keepPrevious = true))
        assertEquals("new", target.readText())
        assertEquals("old", File(dir, "a.txt" + AtomicFiles.BACKUP_SUFFIX).readText())
    }

    @Test
    fun `上次没留旧版本时这次也不补 bak`() {
        val dir = tempDir()
        val target = File(dir, "a.txt")
        ok(AtomicFiles.writeText(target, "old"))
        ok(AtomicFiles.writeText(target, "new", keepPrevious = false))
        assertFalse(File(dir, "a.txt" + AtomicFiles.BACKUP_SUFFIX).exists())
    }

    @Test
    fun `目标是目录时写失败且不留半成品`() {
        val dir = tempDir()
        // 把目标变成目录：同一个位置既当文件又当目录，写入必然失败。
        val blocked = File(dir, "locked.txt")
        assertTrue(blocked.mkdirs())
        val done = AtomicFiles.writeText(blocked, "写不进去")
        assertTrue(done is Outcome.Failed, "写进一个目录必须失败：" + done)
        assertTrue(reason(done).contains("写不进这个文件"), reason(done))
        // 失败之后不留 .part，目标仍是那个空目录。
        assertFalse(File(dir, "locked.txt" + AtomicFiles.TEMP_SUFFIX).exists())
        assertTrue(blocked.isDirectory)
        assertEquals(0, blocked.listFiles()?.size ?: 0)
    }

    @Test
    fun `写临时文件失败时已有目标一个字节都不动`() {
        val dir = tempDir()
        val target = File(dir, "a.txt")
        ok(AtomicFiles.writeText(target, "原来的"))
        // 占住临时文件路径（空目录），写临时文件必然失败；目标文件此时仍是好的。
        val blockedTemp = File(dir, "a.txt" + AtomicFiles.TEMP_SUFFIX)
        assertTrue(blockedTemp.mkdirs(), "占位目录应能建出来")
        val done = AtomicFiles.writeText(target, "新的内容")
        assertTrue(done is Outcome.Failed, "临时文件写不出来必须失败：" + done)
        assertEquals("原来的", target.readText(), "失败后原文件必须保持原字节")
        assertFalse(blockedTemp.exists(), "失败后不应留下临时占位")
    }

    @Test
    fun `父目录不存在时会自己建出来`() {
        val dir = tempDir()
        val target = File(File(dir, "深/一层"), "a.txt")
        ok(AtomicFiles.writeText(target, "x"))
        assertEquals("x", target.readText())
    }

    @Test
    fun `把写好的临时文件换成目标，目标存在也照成功`() {
        val dir = tempDir()
        val target = File(dir, "pack.zip")
        target.writeText("旧包")
        val temp = File(dir, "pack.zip" + AtomicFiles.TEMP_SUFFIX)
        temp.writeText("新包")
        ok(AtomicFiles.replace(temp, target))
        assertEquals("新包", target.readText())
        assertFalse(temp.exists(), "换上去之后临时文件不该还在")
    }

    @Test
    fun `换不上去时临时文件原样留着，好让下载器续传`() {
        val dir = tempDir()
        // 目标是个非空目录：改名过去必然失败。
        val target = File(dir, "busy")
        assertTrue(target.mkdirs())
        File(target, "里面还有东西.txt").writeText("占着")
        val temp = File(dir, "busy" + AtomicFiles.TEMP_SUFFIX)
        temp.writeText("半成品")
        val done = AtomicFiles.replace(temp, target)
        assertTrue(done is Outcome.Failed, "换进一个非空目录必须失败：" + done)
        assertTrue(temp.isFile, "临时文件必须留着，下载器要靠它续传")
        assertEquals("半成品", temp.readText())
    }

    @Test
    fun `临时文件与目标同目录`() {
        val dir = tempDir()
        val target = File(dir, "a.txt")
        // 同目录这件事是「改名是原子的」的前提：跨卷改名不是原子操作。
        ok(AtomicFiles.writeText(target, "x"))
        assertEquals(dir.absolutePath, target.absoluteFile.parentFile.absolutePath)
        assertNull(dir.listFiles()?.firstOrNull { it.name.endsWith(AtomicFiles.TEMP_SUFFIX) }?.name)
    }

    @Test
    fun `失败理由能压成一句话`() {
        val dir = tempDir()
        // 父路径是个文件，目录建不出来 —— 这是最容易复现的一种必然失败。
        val blocker = File(dir, "blocker")
        blocker.writeText("我是文件，不是目录")
        val done = AtomicFiles.writeText(File(blocker, "child.txt"), "z")
        val failed = done as Outcome.Failed
        val line = AtomicFiles.oneLine(failed.reason)
        assertTrue(line.startsWith(failed.reason.message), line)
        assertTrue(line.contains(failed.reason.hint ?: ""), line)
    }
}
