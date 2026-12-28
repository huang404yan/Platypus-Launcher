package io.github.huang404yan.platypus.desktop

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.DosFileAttributes
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PackagedDirsTest {
    private val windows = System.getProperty("os.name")?.contains("Windows", ignoreCase = true) == true

    private fun hidden(path: Path): Boolean =
        Files.readAttributes(path, DosFileAttributes::class.java).isHidden

    @Test
    fun 隐藏属性只加在app和runtime上() {
        if (!windows) return
        val root = Files.createTempDirectory("platypus-hide-").toFile()
        try {
            val app = File(root, "app").apply { mkdirs() }
            val runtime = File(root, "runtime").apply { mkdirs() }
            val game = File(root, "game").apply { mkdirs() }
            assertFalse(hidden(app.toPath()), "初始状态不该隐藏")
            assertTrue(hidePackagedDirs(root, isWindows = true), "app/runtime 都在时要报告改了属性")
            assertTrue(hidden(app.toPath()), "app 要变隐藏")
            assertTrue(hidden(runtime.toPath()), "runtime 要变隐藏")
            assertFalse(hidden(game.toPath()), "game 不能动")
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun 非Windows或没有包目录时不动手() {
        val root = Files.createTempDirectory("platypus-hide-").toFile()
        try {
            val app = File(root, "app").apply { mkdirs() }
            assertFalse(hidePackagedDirs(root, isWindows = false), "非 Windows 不设 dos 属性")
            if (windows) assertFalse(hidden(app.toPath()), "非 Windows 调用不该改属性")
            assertFalse(hidePackagedDirs(null, isWindows = true), "拿不到安装目录就跳过")
            val empty = File(root, "empty").apply { mkdirs() }
            assertFalse(hidePackagedDirs(empty, isWindows = true), "没有 app/runtime 的开发目录不碰")
        } finally {
            root.deleteRecursively()
        }
    }
}
