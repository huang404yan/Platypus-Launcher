package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AndroidGraphicsTest {

    private val root: FsPath = Files.createTempDirectory("platypus-android-gfx").toFile().toFsPath()

    @AfterTest
    fun cleanup() {
        LocalFiles.deleteTree(root)
    }

    @Test
    fun `arm64 上 GL4ES 那套包含渲染库与公共件`() {
        val bundle = assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, "arm64-v8a"))
        assertEquals("arm64-v8a", bundle.abi)
        assertTrue(bundle.files.any { it.name == "libgl4es_114.so" })
        assertTrue(bundle.files.any { it.name == "liblwjgl.so" })
        assertTrue(bundle.files.any { it.name == "libopenal.so" })
        assertTrue(bundle.totalBytes > 0L)
    }

    @Test
    fun `Zink 会多带上一个 Vulkan 时间线层`() {
        val bundle = assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.ZINK, "arm64-v8a"))
        assertTrue(bundle.files.any { it.name == "libOSMesa.so" })
        assertTrue(bundle.files.any { it.name == "libVkLayer_khronos_timeline_semaphore.so" })
    }

    @Test
    fun `三十二位 x86 上没有 Zink`() {
        assertNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.ZINK, "x86"))
        assertFalse(AndroidRenderer.ZINK in AndroidGraphicsCatalog.renderersOn("x86"))
        assertTrue(AndroidRenderer.GL4ES in AndroidGraphicsCatalog.renderersOn("x86"))
    }

    @Test
    fun `LTW 没有预编译库，任何时候都返回空`() {
        assertNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.LTW, "arm64-v8a"))
        assertFalse(AndroidRenderer.LTW in AndroidGraphicsCatalog.renderersOn("arm64-v8a"))
    }

    @Test
    fun `认不出的架构返回空而不是猜一个`() {
        assertNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, "riscv64"))
        assertNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, ""))
        assertEquals(emptyList(), AndroidGraphicsCatalog.renderersOn("riscv64"))
    }

    @Test
    fun `Linux 惯用名也能认出来`() {
        assertEquals("arm64-v8a", assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, "aarch64")).abi)
        assertEquals("x86_64", assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, "amd64")).abi)
        assertEquals("armeabi-v7a", assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, "arm")).abi)
    }

    @Test
    fun `下载地址先走镜像再退回原生域`() {
        val bundle = assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, "arm64-v8a"))
        val file = bundle.files.first { it.name == "liblwjgl.so" }
        val urls = bundle.urlsOf(file)
        assertEquals(3, urls.size)
        assertTrue(urls[0].startsWith("https://gh-proxy.com/"))
        assertTrue(urls[1].startsWith("https://ghfast.top/"))
        assertTrue(urls[2].startsWith(AndroidGraphicsCatalog.RAW_BASE))
        assertTrue(urls.all { it.endsWith("arm64-v8a/liblwjgl.so") })
    }

    @Test
    fun `已经在盘上的文件不再下一次`() {
        val bundle = assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, "arm64-v8a"))
        val dir = root.child("natives").also { LocalFiles.makeDirs(it) }
        val one = bundle.files.first { !it.optional }
        LocalFiles.writeBytes(dir.child(one.name), ByteArray(4))
        val items = bundle.downloadItems(dir)
        assertEquals(bundle.files.size - 1, items.size)
        assertFalse(items.any { it.target.endsWith(one.name) })
    }

    @Test
    fun `装齐了才算装好，缺一个必需件就不算`() {
        val bundle = assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, "arm64-v8a"))
        val dir = root.child("natives").also { LocalFiles.makeDirs(it) }
        assertFalse(bundle.isInstalled(dir))
        for (file in bundle.files.filter { !it.optional }) {
            LocalFiles.writeBytes(dir.child(file.name), ByteArray(4))
        }
        assertTrue(bundle.isInstalled(dir))
        assertTrue(bundle.missingIn(dir).isEmpty())
    }

    @Test
    fun `缺件清单只报必需的那几个`() {
        val bundle = assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.ZINK, "arm64-v8a"))
        val dir = root.child("natives").also { LocalFiles.makeDirs(it) }
        val missing = bundle.missingIn(dir)
        assertEquals(bundle.files.count { !it.optional }, missing.size)
        assertFalse(missing.any { it.optional })
    }

    @Test
    fun `摘要里带后端名与体积`() {
        val bundle = assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, "arm64-v8a"))
        assertTrue(bundle.summary().contains("arm64-v8a"))
        assertTrue(bundle.summary().contains("MB"))
    }

    @Test
    fun `体积文案不带负数`() {
        assertEquals("未知", megabytes(-1L))
        assertEquals("未知", megabytes(0L))
        assertEquals("1.0 MB", megabytes(1024L * 1024L))
    }

    @Test
    fun `copyTo 只复制源里真有的那几个，缺的跳过不算失败`() {
        val bundle = assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, "arm64-v8a"))
        val from = root.child("natives/default").also { LocalFiles.makeDirs(it) }
        val only = bundle.files.take(2)
        for (file in only) LocalFiles.writeBytes(from.child(file.name), ByteArray(8))
        val target = root.child("natives/instance")

        val copied = AndroidGraphicsInstaller.copyTo(target, from, bundle)

        assertEquals(2, copied)
        for (file in only) assertTrue(LocalFiles.isFile(target.child(file.name)), file.name)
        assertFalse(LocalFiles.isFile(target.child(bundle.files.last().name)))
    }

    @Test
    fun `copyTo 不覆盖目标里已有的文件，用户手换的库要留住`() {
        val bundle = assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, "arm64-v8a"))
        val from = root.child("natives/default").also { LocalFiles.makeDirs(it) }
        val name = bundle.files.first().name
        LocalFiles.writeBytes(from.child(name), ByteArray(8) { 1 })

        val target = root.child("natives/instance").also { LocalFiles.makeDirs(it) }
        LocalFiles.writeBytes(target.child(name), ByteArray(8) { 7 })

        assertEquals(0, AndroidGraphicsInstaller.copyTo(target, from, bundle))
        val kept = LocalFiles.readBytes(target.child(name)) as? Outcome.Ok ?: error("应该读得回来")
        assertEquals(7.toByte(), kept.value.first())
    }

    @Test
    fun `copyTo 源和目标是同一个目录时什么都不做`() {
        val bundle = assertNotNull(AndroidGraphicsCatalog.bundleOf(AndroidRenderer.GL4ES, "arm64-v8a"))
        val dir = root.child("natives/default").also { LocalFiles.makeDirs(it) }
        for (file in bundle.files) LocalFiles.writeBytes(dir.child(file.name), ByteArray(4))
        assertEquals(0, AndroidGraphicsInstaller.copyTo(dir, dir, bundle))
    }

    @Test
    fun `saveLibrary 写成功时返回字节数`() {
        val target = root.child("natives/instance/libuser.so")
        val done = AndroidGraphicsInstaller.saveLibrary(target, ByteArray(12) { 3 }.inputStream())
        val ok = done as? Outcome.Ok ?: error("应该是成功，实际是 " + done)
        assertEquals(12L, ok.value)
        assertEquals(12L, LocalFiles.sizeOrZero(target))
    }

    @Test
    fun `saveLibrary 读到一半失败时目标不残留半截文件`() {
        val target = root.child("natives/instance/libuser.so")
        val boom = object : java.io.InputStream() {
            private var served = 0
            override fun read(): Int = throw java.io.IOException("读到一半断了")
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (served >= 4) throw java.io.IOException("读到一半断了")
                served++
                b[off] = 1
                return 1
            }
        }
        val done = AndroidGraphicsInstaller.saveLibrary(target, boom)
        val failed = done as? Outcome.Failed ?: error("应该是失败，实际是 " + done)
        assertEquals("写入文件", failed.reason.stage)
        assertFalse(LocalFiles.exists(target), "失败后不该留下半截文件")
    }

    @Test
    fun `saveLibrary 允许覆盖，这是用户点名要换的那个文件`() {
        val target = root.child("natives/instance/libuser.so")
        assertTrue(AndroidGraphicsInstaller.saveLibrary(target, ByteArray(4) { 1 }.inputStream()) is Outcome.Ok)
        val second = AndroidGraphicsInstaller.saveLibrary(target, ByteArray(9) { 2 }.inputStream())
        assertTrue(second is Outcome.Ok)
        assertEquals(9L, LocalFiles.sizeOrZero(target))
    }
}
