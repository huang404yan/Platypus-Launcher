package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 游戏目录整棵复制：只有「加法」是安全的，所以这些用例全在验它不会毁东西。 */
class GameRootCopierTest {

    private fun tempDir(tag: String): FsPath =
        File(System.getProperty("java.io.tmpdir"), "platypus-copiertest-" + tag + "-" + System.nanoTime()).toFsPath().also {
            LocalFiles.makeDirs(it)
        }

    @Test
    fun `整棵树复制过去，目录层级不变`() {
        val root = tempDir("tree")
        val from = root.child("from").also { LocalFiles.makeDirs(it) }
        val to = root.child("to")
        LocalFiles.makeDirs(from.child("versions/1.20.1"))
        LocalFiles.writeText(from.child("versions/1.20.1/1.20.1.json"), "{}")
        LocalFiles.writeText(from.child("saves/world/level.dat"), "x".repeat(100))

        val result = GameRootCopier.copy(from, to)

        assertTrue(result.ok, result.failures.joinToString())
        assertEquals(2, result.files)
        // '{}' 两个字节 + 100 字节的 level.dat
        assertEquals(102L, result.bytes)
        assertEquals("{}", textOf(to.child("versions/1.20.1/1.20.1.json")))
        assertEquals(100, LocalFiles.sizeOrZero(to.child("saves/world/level.dat")).toInt())
        // 原件必须还在：复制是加法，不是搬家。
        assertTrue(LocalFiles.isFile(from.child("versions/1.20.1/1.20.1.json")))
    }

    @Test
    fun `目标里已有同名文件时跳过，不覆盖`() {
        val root = tempDir("skip")
        val from = root.child("from").also { LocalFiles.makeDirs(it) }
        val to = root.child("to").also { LocalFiles.makeDirs(it) }
        LocalFiles.writeText(from.child("settings.json"), "新")
        LocalFiles.writeText(to.child("settings.json"), "旧")

        val result = GameRootCopier.copy(from, to)

        assertEquals(0, result.files)
        assertEquals(1, result.skipped)
        assertEquals("旧", textOf(to.child("settings.json")))
    }

    @Test
    fun `源不是目录时直接报错，不会静默成功`() {
        val root = tempDir("notdir")
        val file = root.child("a.txt").also { LocalFiles.writeText(it, "x") }
        val result = GameRootCopier.copy(file, root.child("to"))
        assertFalse(result.ok)
        assertTrue(result.failures.single().contains("不是目录"))
    }

    @Test
    fun `源目标相同时拒绝，避免把目录复制进自己`() {
        val root = tempDir("same")
        val result = GameRootCopier.copy(root, root)
        assertFalse(result.ok)
        assertEquals(1, result.failures.size)
    }

    @Test
    fun `目标在源里面时拒绝，否则会无限套娃`() {
        val root = tempDir("nested")
        val result = GameRootCopier.copy(root, root.child("inner"))
        assertFalse(result.ok)
        assertTrue(result.failures.single().contains("里面"))
    }

    @Test
    fun `空目录也能复制，不算失败`() {
        val root = tempDir("empty")
        val from = root.child("from").also { LocalFiles.makeDirs(it) }
        val to = root.child("to")
        val result = GameRootCopier.copy(from, to)
        assertTrue(result.ok)
        assertEquals(0, result.files)
        assertTrue(LocalFiles.isDirectory(to))
    }


    @Test
    fun `早就复制过的目标不会把新文件盖掉，也不重复计数`() {
        val root = tempDir("twice")
        val from = root.child("from").also { LocalFiles.makeDirs(it) }
        val to = root.child("to")
        LocalFiles.writeText(from.child("a.txt"), "1")
        val first = GameRootCopier.copy(from, to)
        LocalFiles.writeText(from.child("b.txt"), "22")
        val second = GameRootCopier.copy(from, to)

        assertEquals(1, first.files)
        assertEquals(1, second.files)
        assertEquals(1, second.skipped)
        // 第二次只复制新增的 b.txt（2 字节），a.txt 那 1 字节不再算一遍。
        assertEquals(2L, second.bytes)
        assertEquals("1", textOf(to.child("a.txt")))
        assertEquals("22", textOf(to.child("b.txt")))
    }

    @Test
    fun `源里的符号链接不会被跟着复制过去`() {
        val root = tempDir("link")
        val outside = root.child("outside").also { LocalFiles.makeDirs(it) }
        LocalFiles.writeText(outside.child("secret.txt"), "x")
        val from = root.child("from").also { LocalFiles.makeDirs(it) }
        LocalFiles.writeText(from.child("real.txt"), "r")
        val link = from.child("linked")
        val created = runCatching {
            java.nio.file.Files.createSymbolicLink(File(link.text).toPath(), File(outside.text).toPath())
        }.isSuccess
        // Windows 上建符号链接要特权（开发者模式也算）。没有特权就跳过这个用例，
        // 而不是让它红着 —— 这里验的是复制逻辑，不是当前账户的权限。
        if (!created) return

        val result = GameRootCopier.copy(from, root.child("to"))

        assertTrue(result.ok, result.failures.joinToString())
        assertEquals(1, result.files)
        assertFalse(LocalFiles.isFile(root.child("to/linked")))
        assertEquals(0, LocalFiles.childrenOrEmpty(root.child("to")).count { it.name == "linked" })
    }


    private fun textOf(path: FsPath): String =
        (LocalFiles.readText(path) as? Outcome.Ok)?.value.orEmpty()
}
