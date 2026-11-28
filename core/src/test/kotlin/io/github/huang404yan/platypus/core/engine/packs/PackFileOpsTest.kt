package io.github.huang404yan.platypus.core.engine.packs

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PackFileOpsTest {

    private fun tempDir(prefix: String): FsPath =
        Files.createTempDirectory(prefix).toFile().also { it.deleteOnExit() }.toFsPath()

    private fun file(dir: FsPath, name: String): File = File(dir.child(name).text)

    private fun pack(dir: FsPath, name: String): File = file(dir, name).also {
        it.writeText("PK zip payload", Charsets.UTF_8)
    }

    private fun renamed(done: Outcome<FsPath>): FsPath {
        assertTrue(done is Outcome.Ok, "应当改成功，实际是 " + done)
        return (done as Outcome.Ok).value
    }

    private fun removed(done: Outcome<Boolean>): Boolean {
        assertTrue(done is Outcome.Ok, "删除本身应当没出错，实际是 " + done)
        return (done as Outcome.Ok).value
    }

    private fun failure(done: Outcome<*>): FailureReason {
        assertTrue(done is Outcome.Failed, "应当返失败，实际是 " + done)
        return (done as Outcome.Failed).reason
    }

    @Test
    fun `停用会加 zip 与 disabled 后缀`() {
        val dir = tempDir("packops-off")
        pack(dir, "Complementary.zip")

        val target = renamed(PackFileOps.setEnabled(dir, "Complementary.zip", enabled = false))
        assertEquals("Complementary.zip.disabled", target.name)
        assertFalse(file(dir, "Complementary.zip").exists())
        assertTrue(PackFileOps.isDisabledName(target.name))
    }

    @Test
    fun `启用会剥掉后缀恢复成 zip`() {
        val dir = tempDir("packops-on")
        pack(dir, "Pack.zip.disabled")

        val target = renamed(PackFileOps.setEnabled(dir, "Pack.zip.disabled", enabled = true))
        assertEquals("Pack.zip", target.name)
        assertFalse(PackFileOps.isDisabledName(target.name))
    }

    @Test
    fun `disabled 尾巴也能还原成 zip`() {
        // 有些用户手改成了 x.disabled，日志里没见过但在磁盘上很常见
        assertEquals("Pack.zip", PackFileOps.enabledName("Pack.zip.disabled"))
        assertEquals("Pack.zip", PackFileOps.enabledName("Pack.disabled"))
        assertEquals("Pack.zip", PackFileOps.enabledName("Pack.zip"))
        assertEquals("Pack.zip.disabled", PackFileOps.disabledName("Pack.zip"))
        assertEquals("Pack.zip", PackFileOps.enabledName("Pack.zip.bak"))
    }

    @Test
    fun `文件夹形态的包拒绝停用并说明原因`() {
        val dir = tempDir("packops-dir")
        file(dir, "MyPack").mkdirs()

        val reason = failure(PackFileOps.setEnabled(dir, "MyPack", enabled = false))
        assertTrue(reason.message.contains("文件夹形态"))
        assertTrue(reason.hint!!.contains("压缩成 .zip"), "hint 要说清下一步，实际是 " + reason.hint)
        // 目录必须原样还在，不能因为拒绝而丢东西
        assertTrue(file(dir, "MyPack").isDirectory)
    }

    @Test
    fun `目标已存在时不覆盖`() {
        val dir = tempDir("packops-dup")
        pack(dir, "Pack.zip")
        pack(dir, "Pack.zip.disabled")

        val reason = failure(PackFileOps.setEnabled(dir, "Pack.zip", enabled = false))
        assertTrue(reason.message.contains("不覆盖"))
        assertTrue(file(dir, "Pack.zip.disabled").exists())
    }

    @Test
    fun `文件不在了要说实话`() {
        val dir = tempDir("packops-missing")
        val reason = failure(PackFileOps.setEnabled(dir, "ghost.zip", enabled = false))
        assertTrue(reason.message.contains("不在了"))
    }

    @Test
    fun `删除真的把文件删掉`() {
        val dir = tempDir("packops-del")
        pack(dir, "gone.zip")

        assertTrue(removed(PackFileOps.delete(dir, "gone.zip")))
        assertFalse(file(dir, "gone.zip").exists())
    }

    @Test
    fun `删除不存在的文件返回 false 而不是抛错`() {
        val dir = tempDir("packops-del2")
        assertFalse(removed(PackFileOps.delete(dir, "ghost.zip")))
    }
}