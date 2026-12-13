package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpaceAnalyzerTest {

    private fun tempRoot(): FsPath = Files.createTempDirectory("platypus-space-test").toFile().toFsPath()

    private fun write(dir: FsPath, name: String, bytes: Int) {
        val file = dir.child(name)
        LocalFiles.makeDirs(file.parent ?: dir)
        LocalFiles.writeBytes(file, ByteArray(bytes) { 1 })
    }

    @Test
    fun `按大小降序列出前几项`() {
        val root = tempRoot()
        try {
            write(root.child("assets"), "a.bin", 300)
            write(root.child("libraries"), "b.jar", 500)
            write(root.child("versions"), "c.jar", 100)

            val report = SpaceAnalyzer.analyze(root)
            assertEquals(listOf("libraries", "assets", "versions"), report.items.map { it.label })
            assertEquals(900L, report.totalBytes)
            assertEquals(0, report.hiddenCount)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun `只列前 N 项，其余记在 hiddenCount 里但计入合计`() {
        val root = tempRoot()
        try {
            write(root.child("a"), "x", 10)
            write(root.child("b"), "x", 20)
            write(root.child("c"), "x", 30)

            val report = SpaceAnalyzer.analyze(root, top = 2)
            assertEquals(listOf("c", "b"), report.items.map { it.label })
            assertEquals(1, report.hiddenCount)
            assertEquals(60L, report.totalBytes)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun `根目录里的散装文件单独算一行`() {
        val root = tempRoot()
        try {
            write(root.child("versions"), "a.jar", 100)
            write(root, "loose.zip", 250)
            write(root, "readme.txt", 50)

            val report = SpaceAnalyzer.analyze(root)
            val loose = report.items.first { it.label == UiStringsZhCn.spaceLooseFiles }
            assertEquals(2, loose.files)
            assertEquals(300L, loose.bytes)
            assertEquals(400L, report.totalBytes)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun `启动器数据目录在根目录之外时单独列一行`() {
        val root = tempRoot()
        val data = Files.createTempDirectory("platypus-space-data").toFile().toFsPath()
        try {
            write(root.child("versions"), "a.jar", 100)
            write(data.child("saves-backup"), "b.zip", 700)

            val report = SpaceAnalyzer.analyze(root, dataDir = data)
            val line = report.items.first { it.label == UiStringsZhCn.spaceLauncherData }
            assertEquals(700L, line.bytes)
            assertEquals(800L, report.totalBytes)
        } finally {
            LocalFiles.deleteTree(root)
            LocalFiles.deleteTree(data)
        }
    }

    @Test
    fun `启动器数据目录就在根目录里时不重复算`() {
        val root = tempRoot()
        try {
            val data = root.child("platypus")
            write(data, "instances.json", 40)

            val report = SpaceAnalyzer.analyze(root, dataDir = data)
            assertTrue(report.items.none { it.label == UiStringsZhCn.spaceLauncherData })
            assertEquals(40L, report.totalBytes)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun `空目录不算一项`() {
        val root = tempRoot()
        try {
            LocalFiles.makeDirs(root.child("empty"))
            assertTrue(SpaceAnalyzer.analyze(root).isEmpty)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun `目录不存在时返回空报告，不抛异常`() {
        val report = SpaceAnalyzer.analyze(FsPath("this-path-should-not-exist-platypus"))
        assertTrue(report.isEmpty)
        assertEquals(0L, report.totalBytes)
        assertFalse(report.truncated)
    }

    @Test
    fun `文件数也一起统计`() {
        val root = tempRoot()
        try {
            write(root.child("mods"), "a.jar", 10)
            write(root.child("mods"), "b.jar", 10)
            val report = SpaceAnalyzer.analyze(root)
            assertEquals(2, report.items.first().files)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }
}
