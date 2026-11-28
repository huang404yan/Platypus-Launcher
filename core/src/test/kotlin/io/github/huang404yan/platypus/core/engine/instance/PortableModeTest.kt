package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 便携模式的四条判定：标记文件、环境变量、拿不到启动器目录、目录建不出来。
 *
 * 全都是纯函数 + 临时目录，不碰用户真实目录 —— 这类「数据放哪儿」的代码一旦写错，
 * 用户看到的是「设置保存了但下次打开又回默认值」，比崩溃更难查。
 */
class PortableModeTest {

    private fun tempDir(): FsPath = Files.createTempDirectory("platypus-portable").toFile().toFsPath()

    @Test
    fun `没有标记文件也没环境变量时不算便携`() {
        val launcher = tempDir()
        try {
            assertFalse(PortableMode.isEnabled(launcher, env = null))
            assertNull(PortableMode.dataDir(launcher, env = null), "没开就不该给出数据目录")
        } finally {
            LocalFiles.deleteTree(launcher)
        }
    }

    @Test
    fun `有 portable txt 就算便携并把 data 建出来`() {
        val launcher = tempDir()
        try {
            LocalFiles.writeText(PortableMode.markerIn(launcher), "")
            assertTrue(PortableMode.isEnabled(launcher, env = null))
            val data = PortableMode.dataDir(launcher, env = null)
            assertEquals(launcher.child("data").text, data?.text)
            assertTrue(LocalFiles.isDirectory(data!!), "数据目录要真的建出来，否则设置写不下去")
        } finally {
            LocalFiles.deleteTree(launcher)
        }
    }

    @Test
    fun `环境变量的四种真值写法都算打开`() {
        listOf("1", "true", "TRUE", " yes ", "On").forEach {
            assertTrue(PortableMode.isTruthy(it), "「" + it + "」应当算打开")
        }
    }

    @Test
    fun `环境变量的关闭写法与空值都不算`() {
        listOf(null, "", "  ", "0", "false", "no", "off", "随便什么").forEach {
            assertFalse(PortableMode.isTruthy(it), "「" + it + "」不该算打开")
        }
    }

    @Test
    fun `只有环境变量也能开便携`() {
        val launcher = tempDir()
        try {
            assertTrue(PortableMode.isEnabled(launcher, env = "1"))
            assertEquals(launcher.child("data").text, PortableMode.dataDir(launcher, env = "1")?.text)
        } finally {
            LocalFiles.deleteTree(launcher)
        }
    }

    @Test
    fun `拿不到启动器目录时一律不算便携`() {
        // 环境变量开着也不行：没有启动器目录就没有地方放 data/，此时说「已便携」
        // 等于骗用户，设置最后还是会写回用户目录。
        assertFalse(PortableMode.isEnabled(null, env = "1"))
        assertNull(PortableMode.dataDir(null, env = "1"))
    }

    @Test
    fun `data 目录建不出来时退回常规位置`() {
        val launcher = tempDir()
        try {
            // 用一个普通文件冒充启动器目录：File(文件, "data").mkdirs() 必然失败。
            val fake = launcher.child("not-a-dir")
            LocalFiles.writeText(fake, "x")
            assertTrue(PortableMode.isEnabled(fake, env = "1"), "环境变量照样说明用户想开")
            assertNull(PortableMode.dataDir(fake, env = "1"), "建不出来就得返回 null 让调用方退回")
        } finally {
            LocalFiles.deleteTree(launcher)
        }
    }

    @Test
    fun `数据目录名固定是 data 且标记文件名固定`() {
        assertEquals("portable.txt", PortableMode.MARKER_FILE)
        assertEquals("PLATYPUS_PORTABLE", PortableMode.ENV_NAME)
        assertEquals("data", PortableMode.DATA_DIR_NAME)
        val launcher = FsPath("C:/mc")
        assertEquals("C:/mc/portable.txt", PortableMode.markerIn(launcher).text)
        assertEquals("C:/mc/data", PortableMode.dataDirIn(launcher).text)
    }
}
