package io.github.huang404yan.platypus.core.engine.server

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 「目录是否已有服务端内容」的判定：重装覆盖确认就靠它。
 *
 * 在跑的服务不归这里管：任务槽占用与同版本 jar 复用走 ServerRunner / ServerInstaller
 * 的既有路径，本文件的判定只看目录里有没有现成的服务端内容。
 */
class ServerFilesContentTest {

    @Test
    fun `空目录不算已有服务端内容`() {
        val dir = FsPath(tempDir())
        assertFalse(ServerFiles.hasServerContent(dir))
        assertEquals(emptyList(), ServerFiles.existingServerEvidence(dir))
    }

    @Test
    fun `不存在的目录也算没有内容 - 建目录是安装自己的事`() {
        val missing = (System.getProperty("java.io.tmpdir") ?: ".").replace('\\', '/').trimEnd('/') +
            "/platypus-server-content-missing-" + System.nanoTime()
        val dir = FsPath(missing)
        assertFalse(ServerFiles.hasServerContent(dir))
    }

    @Test
    fun `有核心 jar 就要确认`() {
        val dir = FsPath(tempDir())
        Files.write(Path.of(dir.text, "server.jar"), byteArrayOf(1))
        assertTrue(ServerFiles.hasServerContent(dir))
        assertEquals(listOf("server.jar"), ServerFiles.existingServerEvidence(dir))
    }

    @Test
    fun `只有同意书也算已有`() {
        val dir = FsPath(tempDir())
        Files.write(Path.of(dir.text, "eula.txt"), "eula=true".toByteArray())
        assertTrue(ServerFiles.hasServerContent(dir))
        assertEquals(listOf("eula.txt"), ServerFiles.existingServerEvidence(dir))
    }

    @Test
    fun `只有 libraries 目录也算已有`() {
        val dir = FsPath(tempDir())
        Files.createDirectories(Path.of(dir.text, "libraries"))
        assertTrue(ServerFiles.hasServerContent(dir))
        assertEquals(listOf("libraries"), ServerFiles.existingServerEvidence(dir))
    }

    @Test
    fun `只有开服脚本也算已有`() {
        val dir = FsPath(tempDir())
        Files.write(Path.of(dir.text, "start.bat"), "pause".toByteArray())
        assertTrue(ServerFiles.hasServerContent(dir))
        assertEquals(listOf("start.bat"), ServerFiles.existingServerEvidence(dir))
    }

    @Test
    fun `证据按说服力排 - jar 在最前`() {
        val dir = FsPath(tempDir())
        Files.write(Path.of(dir.text, "server.jar"), byteArrayOf(1))
        Files.write(Path.of(dir.text, "eula.txt"), "eula=true".toByteArray())
        val evidence = ServerFiles.existingServerEvidence(dir)
        assertEquals("server.jar", evidence.first())
        assertEquals(2, evidence.size)
    }

    private fun tempDir(): String {
        val dir = (System.getProperty("java.io.tmpdir") ?: ".").replace('\\', '/').trimEnd('/') +
            "/platypus-server-content-" + System.nanoTime()
        Files.createDirectories(Path.of(dir))
        return dir
    }
}
