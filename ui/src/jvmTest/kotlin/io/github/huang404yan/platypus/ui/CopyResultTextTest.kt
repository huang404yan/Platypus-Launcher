package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceCopyResult
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 复制实例完成后那句提示的措辞。
 *
 * 抽成 [copyResultText] 的理由和存档页那几个一样：这句话里同时压着三件事 ——
 * 复制了几份、带走了哪些目录、有没有没拷成的。任何一件写漏，用户就得自己去
 * 版本目录里数文件。这里逐条钉住，改文案时至少知道动了哪一句。
 */
class CopyResultTextTest {

    private fun result(
        versionId: String = "1.21.4_2",
        files: Int = 3,
        bytes: Long = 2048L,
        skipped: Int = 0,
        failed: Int = 0,
        extras: List<String> = emptyList(),
    ): InstanceCopyResult {
        val dir = Files.createTempDirectory("platypus-copy-text").toFile().toFsPath()
        return InstanceCopyResult(
            versionId = versionId,
            dir = dir,
            instance = Instance(id = versionId, name = versionId, gameVersion = "1.21.4", directory = dir.text),
            files = files,
            bytes = bytes,
            skipped = skipped,
            failed = failed,
            extras = extras,
        )
    }

    @Test
    fun 只复制版本文件时明说只带了版本文件() {
        val text = copyResultText(result())
        assertTrue(text.startsWith("复制好了：1.21.4_2（3 个文件，"), text)
        assertTrue(text.contains("只带了版本文件"), text)
        assertFalse(text.contains("带上了"), text)
    }

    @Test
    fun 带上存档时把目录名念出来() {
        val text = copyResultText(result(extras = listOf("saves")))
        assertTrue(text.contains("带上了 saves"), text)
        assertFalse(text.contains("只带了版本文件"), text)
    }

    @Test
    fun 带多个目录时用顿号连起来() {
        val text = copyResultText(result(extras = listOf("saves", "mods", "config")))
        assertTrue(text.contains("带上了 saves、mods、config"), text)
    }

    @Test
    fun 有没拷成的文件时要报数() {
        val text = copyResultText(result(failed = 2))
        assertTrue(text.contains("有 2 个文件没拷成"), text)
    }

    @Test
    fun 目标里已有的文件要说没覆盖() {
        val text = copyResultText(result(skipped = 5))
        assertTrue(text.contains("有 5 个文件目标里已经有了"), text)
    }

    @Test
    fun 没拷成与没覆盖同时出现时两句都在() {
        val text = copyResultText(result(failed = 1, skipped = 4))
        assertTrue(text.contains("有 1 个文件没拷成"), text)
        assertTrue(text.contains("有 4 个文件目标里已经有了"), text)
    }

    @Test
    fun 一切顺利时不留多余的尾句() {
        val text = copyResultText(result())
        assertFalse(text.contains("没拷成"), text)
        assertFalse(text.contains("没覆盖"), text)
    }

    @Test
    fun 空文件也照样说清楚() {
        assertEquals("复制好了：1.21.4_2（0 个文件，0 B）。只带了版本文件。", copyResultText(result(files = 0, bytes = 0L)))
    }
}