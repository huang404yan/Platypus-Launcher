package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.fsPathOf
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 图标缓存的行为测试。全部在临时目录里跑，不联网 —— 网络那条路（[ModIcons.fetch] 的下载分支）
 * 只在缓存未命中时才走，这里刻意先写缓存文件，验的就是「命中就不再发请求」。
 */
class ModIconsTest {

    private val work: FsPath = fsPathOf(
        File(
            File(System.getProperty("java.io.tmpdir") ?: "."),
            "platypus-modicons-test-" + System.nanoTime(),
        ).absolutePath,
    )

    private val cache: FsPath get() = work.child("cache")

    @AfterTest
    fun cleanUp() {
        File(work.text).deleteRecursively()
    }

    /** 造一个只有 icon.png 的最小 jar；[iconPath] 为 null 表示这个 jar 里一张图都没有。 */
    private fun jarWith(name: String, iconPath: String?, modId: String? = "demo"): File {
        val jar = File(work.text, name)
        jar.parentFile.mkdirs()
        ZipOutputStream(jar.outputStream()).use { zip ->
            if (modId != null) {
                val meta = """{"schemaVersion":1,"id":"demo","version":"1.0"}"""
                zip.putNextEntry(ZipEntry("fabric.mod.json"))
                zip.write(meta.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            if (iconPath != null) {
                zip.putNextEntry(ZipEntry(iconPath))
                zip.write(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
                zip.closeEntry()
            }
        }
        return jar
    }

    @Test
    fun `按 modId 找到 assets 下的 icon`() = runBlocking<Unit> {
        val jar = jarWith("a.jar", "assets/demo/icon.png")
        val icon = ModIcons.fromJar(fsPathOf(jar.absolutePath), "demo", cache)
        assertNotNull(icon)
        assertTrue(LocalFiles.isFile(icon))
        assertEquals(4L, LocalFiles.lengthOrZero(icon))
    }

    @Test
    fun `根目录下的 icon 也能认出来`() = runBlocking<Unit> {
        val jar = jarWith("b.jar", "icon.png", modId = null)
        assertNotNull(ModIcons.fromJar(fsPathOf(jar.absolutePath), null, cache))
    }

    @Test
    fun `一张图都没有时返回 null 而不是抛异常`() = runBlocking<Unit> {
        val jar = jarWith("c.jar", iconPath = null, modId = "demo")
        assertNull(ModIcons.fromJar(fsPathOf(jar.absolutePath), "demo", cache))
    }

    @Test
    fun `不存在路径名里的 icon 会兜底扫到`() = runBlocking<Unit> {
        // 有些模组把图放在 assets/<命名空间>/textures/gui/ 这种更深的位置
        val jar = jarWith("d.jar", "assets/other/textures/gui/icon.png")
        assertNotNull(ModIcons.fromJar(fsPathOf(jar.absolutePath), "demo", cache))
    }

    @Test
    fun `第二次取同一个 jar 命中磁盘缓存不再解压`() = runBlocking<Unit> {
        val jar = jarWith("e.jar", "assets/demo/icon.png")
        val path = fsPathOf(jar.absolutePath)
        val first = assertNotNull(ModIcons.fromJar(path, "demo", cache))
        val stamp = LocalFiles.lastModifiedOrZero(first)
        val second = assertNotNull(ModIcons.fromJar(path, "demo", cache))
        assertEquals(first.text, second.text)
        assertEquals(stamp, LocalFiles.lastModifiedOrZero(second))
    }

    @Test
    fun `网络图标命中缓存时不会真的去联网`() = runBlocking<Unit> {
        // 地址是假的：只要走了下载分支就一定失败，返回 null。
        // 先按 URL 把缓存文件摆好，fetch 应该直接返回它 —— 这就是「命中不联网」的证明。
        val url = "https://example.invalid/icon.png"
        val cached = ModIcons.cachedFileForUrl(cache, url)
        File(cached.text).parentFile.mkdirs()
        File(cached.text).writeBytes(byteArrayOf(1, 2, 3))
        val hit = ModIcons.fetch(url, cache)
        assertNotNull(hit)
        assertEquals(cached.text, hit.text)
    }

    @Test
    fun `空地址直接返回 null`() = runBlocking<Unit> {
        assertNull(ModIcons.fetch("", cache))
    }

    @Test
    fun `缓存目录不存在时会自己建出来`() = runBlocking<Unit> {
        val target = work.child("nested/deep/icons")
        assertTrue(!LocalFiles.isDirectory(target))
        val jar = jarWith("f.jar", "assets/demo/icon.png")
        assertNotNull(ModIcons.fromJar(fsPathOf(jar.absolutePath), "demo", target))
        assertTrue(LocalFiles.isDirectory(target))
    }
}
