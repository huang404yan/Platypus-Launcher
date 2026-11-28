package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.Outcome
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JunkCleanerTest {

    private fun tempRoot(): File = Files.createTempDirectory("platypus-junk-test").toFile()

    private fun instanceIn(root: File, id: String, isolated: Boolean = true): Instance {
        val versionDir = File(File(root, "versions"), id)
        versionDir.mkdirs()
        return Instance(
            id = id,
            name = "测试 " + id,
            gameVersion = id,
            directory = versionDir.absolutePath,
            isolated = isolated,
            isolatedFollowsDefault = false,
        )
    }

    private fun <T> Outcome<T>.okOrFail(): T = when (this) {
        is Outcome.Ok -> value
        is Outcome.Failed -> throw AssertionError(reason.stage + "：" + reason.message)
        Outcome.Cancelled -> throw AssertionError("被取消了")
    }

    private fun <T> Outcome<T>.failMessage(): String = when (this) {
        is Outcome.Ok -> throw AssertionError("本来该失败，却成功了：" + value)
        is Outcome.Failed -> reason.message
        Outcome.Cancelled -> throw AssertionError("被取消了，不是失败")
    }

    private fun write(dir: File, name: String, bytes: Int): File {
        val file = File(dir, name)
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(bytes) { 1 })
        return file
    }

    @Test
    fun `隔离时日志长在版本目录里，扫得到`() {
        val root = tempRoot()
        try {
            val instance = instanceIn(root, "1.21.1")
            val versionDir = File(instance.directory)
            write(File(versionDir, "logs"), "latest.log", 100)
            write(File(versionDir, "logs"), "debug.log", 50)
            write(File(versionDir, "crash-reports"), "crash-1.txt", 20)

            val report = JunkCleaner.scan(instance)
            assertEquals(3, report.totalFiles)
            assertEquals(170L, report.totalBytes)
            assertFalse(report.isEmpty)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `不隔离时日志长在游戏根目录，也扫得到`() {
        val root = tempRoot()
        try {
            val instance = instanceIn(root, "1.21.1", isolated = false)
            write(File(root, "logs"), "latest.log", 100)

            val report = JunkCleaner.scan(instance)
            assertEquals(1, report.totalFiles)
            assertEquals(100L, report.totalBytes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `隔离时同一批文件不会被算两遍`() {
        val root = tempRoot()
        try {
            // gameDir 与 versionDir 是同一个目录（默认隔离），只该统计一次。
            val instance = instanceIn(root, "1.21.1")
            write(File(instance.directory, "logs"), "latest.log", 100)

            val report = JunkCleaner.scan(instance)
            assertEquals(1, report.totalFiles)
            assertEquals(100L, report.totalBytes)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `clean 删掉文件但保留 logs 目录本身`() {
        val root = tempRoot()
        try {
            val instance = instanceIn(root, "1.21.1")
            val versionDir = File(instance.directory)
            val logs = File(versionDir, "logs")
            write(logs, "latest.log", 100)
            write(File(logs, "2024"), "old.log", 30)
            // 非垃圾文件必须留着
            write(File(versionDir, "saves"), "level.dat", 40)
            write(File(versionDir, "mods"), "a.jar", 70)

            val report = JunkCleaner.scan(instance)
            val outcome = JunkCleaner.clean(report).okOrFail()

            assertEquals(2, outcome.deletedFiles)
            assertEquals(130L, outcome.freedBytes)
            assertEquals(0, outcome.failedFiles)
            assertTrue(logs.isDirectory, "logs 目录本身要留着")
            assertFalse(File(logs, "latest.log").exists())
            assertTrue(File(File(versionDir, "saves"), "level.dat").exists())
            assertTrue(File(File(versionDir, "mods"), "a.jar").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `mixout 是文件时直接删掉`() {
        val root = tempRoot()
        try {
            val instance = instanceIn(root, "1.21.1")
            val versionDir = File(instance.directory)
            write(versionDir, ".mixin.out", 12)

            val report = JunkCleaner.scan(instance)
            assertEquals(1, report.totalFiles)
            val outcome = JunkCleaner.clean(report).okOrFail()
            assertEquals(1, outcome.deletedFiles)
            assertEquals(12L, outcome.freedBytes)
            assertFalse(File(versionDir, ".mixin.out").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `没有垃圾时扫描是空的，清理什么都不做`() {
        val root = tempRoot()
        try {
            val instance = instanceIn(root, "1.21.1")
            write(File(instance.directory, "mods"), "a.jar", 10)

            val report = JunkCleaner.scan(instance)
            assertTrue(report.isEmpty)
            assertEquals(0L, report.totalBytes)

            val outcome = JunkCleaner.clean(report).okOrFail()
            assertEquals(0, outcome.deletedFiles)
            assertEquals(0L, outcome.freedBytes)
            assertEquals(0, outcome.failedFiles)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `扫两次结果一样，清理之后变成空的`() {
        val root = tempRoot()
        try {
            val instance = instanceIn(root, "1.21.1")
            write(File(instance.directory, "crash-reports"), "crash-1.txt", 8)

            val first = JunkCleaner.scan(instance)
            val second = JunkCleaner.scan(instance)
            assertEquals(first.totalFiles, second.totalFiles)

            first.let { JunkCleaner.clean(it).okOrFail() }
            assertTrue(JunkCleaner.scan(instance).isEmpty)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `一个都没删成算失败，不是做成了零个`() {
        val root = tempRoot()
        try {
            val instance = instanceIn(root, "1.21.1")
            val versionDir = File(instance.directory)
            val locked = write(File(versionDir, "logs"), "latest.log", 40)
            // Windows 上只读文件删不掉，和「游戏还开着占着日志」是同一种结果。
            // 别的平台只读文件照样能删，那时走 Ok 分支 —— 这条用例在两边都不红。
            assertTrue(locked.setReadOnly())
            val report = JunkCleaner.scan(instance)
            assertEquals(1, report.totalFiles)

            val done = JunkCleaner.clean(report)
            if (done is Outcome.Ok) {
                assertEquals(1, done.value.deletedFiles)
            } else {
                val message = done.failMessage()
                assertTrue(message.contains("一个文件都没删成"), message)
                assertTrue(locked.exists(), "删不掉的文件要留着")
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `不存在的目录也留在清单里，只是 0 个文件`() {
        val root = tempRoot()
        try {
            val instance = instanceIn(root, "1.21.1")
            val report = JunkCleaner.scan(instance)
            assertTrue(report.targets.isNotEmpty())
            assertTrue(report.targets.none { it.exists })
            assertTrue(report.isEmpty)
        } finally {
            root.deleteRecursively()
        }
    }
}
