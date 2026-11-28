package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.PathCompare
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InstanceMigrationTest {

    private val root: FsPath = Files.createTempDirectory("platypus-migrate-test").toFile().toFsPath()
    private val versionDir: FsPath = root.child("versions").child("1.21.1")

    @AfterTest
    fun tearDown() {
        runCatching { LocalFiles.deleteTree(root) }
    }

    private fun file(relative: String, text: String = "x") {
        val target = (if (relative.startsWith("versions/")) root else versionDir).child(relative)
        LocalFiles.makeDirs(target.parent ?: root)
        LocalFiles.writeText(target, text)
    }

    private fun rootFile(relative: String, text: String = "x") {
        val target = root.child(relative)
        LocalFiles.makeDirs(target.parent ?: root)
        LocalFiles.writeText(target, text)
    }

    @Test
    fun `只报告有内容的每实例目录`() {
        LocalFiles.makeDirs(versionDir.child("saves")) // 空目录不算
        file("mods/a.jar")
        file("saves/world/level.dat")
        val pending = InstanceMigration.pending(versionDir)
        assertTrue(pending.contains("mods"), pending.toString())
        assertTrue(pending.contains("saves"), pending.toString())
        assertFalse(pending.contains("config"), "空目录不该出现在清单里：" + pending)
    }

    @Test
    fun `合并把文件复制到游戏根目录并且原件还在`() {
        file("mods/a.jar", "A")
        file("saves/world/level.dat", "L")
        val result = InstanceMigration.merge(versionDir)
        assertEquals(2, result.entries.size, result.entries.toString())
        assertEquals("A", textOf(root.child("mods/a.jar")))
        assertEquals("L", textOf(root.child("saves/world/level.dat")))
        // 复制不移动：原件必须还在，否则用户想开回隔离就没东西了
        assertTrue(versionDir.child("mods/a.jar").let { LocalFiles.isFile(it) }, "原件被搬走了")
        assertTrue(versionDir.child("saves/world/level.dat").let { LocalFiles.isFile(it) }, "原件被搬走了")
    }

    @Test
    fun `同名文件默认不覆盖只记跳过`() {
        file("mods/a.jar", "新的")
        rootFile("mods/a.jar", "旧的")
        val result = InstanceMigration.merge(versionDir)
        assertEquals(0, result.copied, result.entries.toString())
        assertEquals(1, result.skipped, result.entries.toString())
        assertEquals("旧的", textOf(root.child("mods/a.jar")), "根目录里的同名文件被覆盖了")
    }

    @Test
    fun `开了覆盖才替换同名文件`() {
        file("mods/a.jar", "新的")
        rootFile("mods/a.jar", "旧的")
        val result = InstanceMigration.merge(versionDir, overwrite = true)
        assertEquals(1, result.copied, result.entries.toString())
        assertEquals("新的", textOf(root.child("mods/a.jar")))
    }

    @Test
    fun `目录里混着同名与不同名时两样都数对`() {
        file("mods/a.jar", "A")
        file("mods/b.jar", "B")
        rootFile("mods/a.jar", "旧 A")
        val result = InstanceMigration.merge(versionDir)
        assertEquals(1, result.copied, result.entries.toString())
        assertEquals(1, result.skipped, result.entries.toString())
        assertTrue(root.child("mods/b.jar").let { LocalFiles.isFile(it) }, "不同名的那个没复制过去")
    }

    @Test
    fun `没有任何东西可合并时结果为空`() {
        LocalFiles.makeDirs(versionDir.child("mods"))
        val result = InstanceMigration.merge(versionDir)
        assertFalse(result.hasWork, "空目录不该产生合并条目：" + result.entries)
        assertEquals(0, result.total)
    }

    @Test
    fun `不是 versions 下的目录时拒绝合并并说清原因`() {
        val odd = root.child("instances/xx")
        LocalFiles.makeDirs(odd.child("mods"))
        LocalFiles.writeText(odd.child("mods/a.jar"), "A")
        val error = assertFailsWith<java.io.IOException> { InstanceMigration.merge(odd) }
        assertTrue(error.message.orEmpty().contains("versions"), error.message.orEmpty())
    }

    @Test
    fun `合并结果里的目标目录是游戏根目录`() {
        file("mods/a.jar")
        val result = InstanceMigration.merge(versionDir)
        assertEquals(PathCompare.resolve(root), PathCompare.resolve(result.toDir))
        assertEquals(PathCompare.resolve(versionDir), PathCompare.resolve(result.fromDir))
    }
}

    private fun textOf(path: FsPath): String = (LocalFiles.readText(path) as? Outcome.Ok)?.value.orEmpty()
