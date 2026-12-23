package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModUpdateHistoryTest {

    private lateinit var tempDir: File
    private var historyFile: FsPath = File("unused").toFsPath()

    @BeforeTest
    fun setUp() {
        tempDir = Files.createTempDirectory("platypus-update-history-test").toFile().also { it.deleteOnExit() }
        historyFile = File(tempDir, "mod-update-history.json").toFsPath()
    }

    @AfterTest
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    private fun record(
        id: String,
        instanceDir: String = "instance-a",
        updatedAtMillis: Long = 1000L,
        fromVersion: String = "0.5.13",
        toVersion: String = "0.6.0",
    ) = ModUpdateRecord(
        id = id,
        instanceDir = instanceDir,
        modId = "sodium",
        modName = "Sodium",
        fromVersion = fromVersion,
        toVersion = toVersion,
        fromFile = "sodium-$fromVersion.jar",
        toFile = "sodium-$toVersion.jar",
        oldDisabledFile = "sodium-$fromVersion.jar.disabled",
        updatedAtMillis = updatedAtMillis,
    )

    private suspend fun appendOk(record: ModUpdateRecord) {
        val saved = ModUpdateHistory.append(historyFile, record)
        assertTrue(saved is Outcome.Ok, "应写成功，实际是 $saved")
    }

    @Test
    fun `append 写入并可重新读取同一记录且 rolledBack 默认未回滚`() = runBlocking<Unit> {
        val r = record(id = "u1", updatedAtMillis = 1700000000000L)
        appendOk(r)
        assertTrue(File(historyFile.text).isFile, "历史文件应落盘")
        val loaded = ModUpdateHistory.load(historyFile)
        assertEquals(listOf(r), loaded)
        val persisted = loaded.single()
        assertFalse(persisted.rolledBack)
        assertNull(persisted.rolledBackAtMillis)
        assertEquals("sodium-0.5.13.jar", persisted.fromFile)
        assertEquals("sodium-0.6.0.jar", persisted.toFile)
        assertEquals("sodium-0.5.13.jar.disabled", persisted.oldDisabledFile)
        assertEquals(1700000000000L, persisted.updatedAtMillis)
        val raw = File(historyFile.text).readText(Charsets.UTF_8)
        assertTrue(raw.contains("\"u1\""), "文件内容应带记录 id：" + raw)
        assertTrue(raw.contains("\"rolledBack\""), "文件内容应带 rolledBack 字段：" + raw)
    }

    @Test
    fun `load 按 instanceDir 过滤并按更新时间从新到旧`() = runBlocking<Unit> {
        appendOk(record(id = "a-old", instanceDir = "inst-a", updatedAtMillis = 100L))
        appendOk(record(id = "b-new", instanceDir = "inst-b", updatedAtMillis = 200L))
        appendOk(record(id = "a-new", instanceDir = "inst-a", updatedAtMillis = 300L))
        assertEquals(listOf("a-new", "a-old"), ModUpdateHistory.load(historyFile, "inst-a").map { it.id })
        assertEquals(listOf("b-new"), ModUpdateHistory.load(historyFile, "inst-b").map { it.id })
        assertEquals(listOf("a-new", "b-new", "a-old"), ModUpdateHistory.load(historyFile).map { it.id })
        assertTrue(ModUpdateHistory.load(historyFile, "inst-none").isEmpty())
        assertEquals(listOf("a-new"), ModUpdateHistory.load(historyFile, limit = 1).map { it.id })
        assertEquals(listOf("a-new", "b-new"), ModUpdateHistory.load(historyFile, limit = 2).map { it.id })
        assertTrue(ModUpdateHistory.load(historyFile, limit = 0).isEmpty())
        assertTrue(ModUpdateHistory.load(historyFile, limit = -5).isEmpty())
        assertEquals("a-old", ModUpdateHistory.load(historyFile, "inst-a", limit = 2).last().id)
    }

    @Test
    fun `同一 id 再次 append 只保留最新一条`() = runBlocking<Unit> {
        val first = record(id = "same", updatedAtMillis = 100L, toVersion = "0.6.0")
        appendOk(first)
        appendOk(first.copy(updatedAtMillis = 200L, toVersion = "0.6.1"))
        val records = ModUpdateHistory.load(historyFile)
        assertEquals(1, records.size)
        assertEquals("0.6.1", records.single().toVersion)
        assertEquals(200L, records.single().updatedAtMillis)
        assertEquals("same", records.single().id)
    }

    @Test
    fun `超过 50 条时每个实例只保留最新 50 条`() = runBlocking<Unit> {
        assertEquals(50, ModUpdateHistory.MAX_RECORDS)
        for (i in 1..55) {
            appendOk(
                record(
                    id = "u-$i",
                    instanceDir = "inst-a",
                    updatedAtMillis = i.toLong(),
                    fromVersion = "1.0.$i",
                    toVersion = "2.0.$i",
                ),
            )
        }
        val allA = ModUpdateHistory.load(historyFile, "inst-a")
        assertEquals(50, allA.size)
        assertEquals((55 downTo 6).map { "u-$it" }, allA.map { it.id })
        assertTrue(allA.none { it.id in setOf("u-1", "u-2", "u-3", "u-4", "u-5") })

        appendOk(record(id = "b-1", instanceDir = "inst-b", updatedAtMillis = 1L))
        assertEquals(listOf("b-1"), ModUpdateHistory.load(historyFile, "inst-b").map { it.id })
        assertEquals(50, ModUpdateHistory.load(historyFile, "inst-a").size)
        val everything = ModUpdateHistory.load(historyFile)
        assertEquals(51, everything.size)
        assertEquals("u-55", everything.first().id)
        assertEquals("b-1", everything.last().id)
        assertEquals(listOf("u-55"), ModUpdateHistory.load(historyFile, "inst-a", limit = 1).map { it.id })
    }

    @Test
    fun `损坏历史会报读取失败且 append 与回滚都不覆盖原文件`() = runBlocking<Unit> {
        val missing = File(tempDir, "no-such-history.json").toFsPath()
        assertTrue(ModUpdateHistory.loadOutcome(missing) is Outcome.Ok)
        assertTrue(ModUpdateHistory.load(historyFile).isEmpty())
        val r = record(id = "recovered")
        for (bad in listOf("{ not json", """{"records":"oops"}""", """{"records":[{"id":1}]}""")) {
            File(historyFile.text).writeText(bad, Charsets.UTF_8)
            assertTrue(ModUpdateHistory.load(historyFile).isEmpty())
            assertTrue(ModUpdateHistory.loadOutcome(historyFile) is Outcome.Failed, "损坏历史应返回 Failed：$bad")
            val failed = ModUpdateHistory.append(historyFile, r)
            assertTrue(failed is Outcome.Failed, "损坏历史不得被空列表覆盖：$bad")
            assertEquals("history", (failed as Outcome.Failed).reason.stage)
            assertEquals(bad, File(historyFile.text).readText(Charsets.UTF_8))
            val rolled = ModUpdateHistory.markRolledBack(historyFile, "recovered", 2000L)
            assertTrue(rolled is Outcome.Failed)
            assertEquals(bad, File(historyFile.text).readText(Charsets.UTF_8))
        }
        val dirAsHistory = File(tempDir, "dir-history").apply { mkdirs() }.toFsPath()
        assertTrue(ModUpdateHistory.load(dirAsHistory).isEmpty())
        assertTrue(ModUpdateHistory.loadOutcome(dirAsHistory) is Outcome.Failed)
        assertTrue(ModUpdateHistory.append(dirAsHistory, r) is Outcome.Failed)
        assertTrue(dirAsHistory.text.let { File(it).isDirectory })

        assertTrue(File(historyFile.text).delete(), "测试收尾：移除最后一份损坏文件")
        appendOk(r)
        assertEquals(listOf(r), ModUpdateHistory.load(historyFile))
    }

    @Test
    fun `append 写入失败返回 Failed 且 scratch 不残留`() = runBlocking<Unit> {
        val blockerDir = File(tempDir, "history-is-a-directory").apply { mkdirs() }
        val outcome = ModUpdateHistory.append(blockerDir.toFsPath(), record(id = "u1"))
        assertTrue(outcome is Outcome.Failed, "目标路径是目录时应当写失败，实际是 $outcome")
        assertTrue(blockerDir.isDirectory, "失败不应删掉原有的目录")
        assertTrue(blockerDir.listFiles().isNullOrEmpty(), "目录里不应被写进任何东西")
        assertFalse(File(tempDir, "history-is-a-directory.part").exists(), "scratch 应清理")

        val blockingParent = File(tempDir, "blocking-parent").apply { writeText("x") }
        val underFile = File(blockingParent, "history.json").toFsPath()
        val second = ModUpdateHistory.append(underFile, record(id = "u2"))
        assertTrue(second is Outcome.Failed, "父路径是文件时应当写失败，实际是 $second")
        assertEquals("x", blockingParent.readText())
        assertFalse(File(blockingParent, "history.json").exists())
    }

    @Test
    fun `markRolledBack 持久化 rolledBack 与时间且不动其它记录`() = runBlocking<Unit> {
        val r1 = record(id = "u1", updatedAtMillis = 100L)
        val r2 = record(id = "u2", updatedAtMillis = 200L, instanceDir = "inst-b")
        appendOk(r1)
        appendOk(r2)
        val result = ModUpdateHistory.markRolledBack(historyFile, "u1", 900L)
        assertTrue(result is Outcome.Ok, "应标记成功，实际是 $result")
        val marked = (result as Outcome.Ok).value
        assertEquals("u1", marked.id)
        assertTrue(marked.rolledBack)
        assertEquals(900L, marked.rolledBackAtMillis)

        val loaded = ModUpdateHistory.load(historyFile)
        assertEquals(listOf("u2", "u1"), loaded.map { it.id })
        val persisted = loaded.first { it.id == "u1" }
        assertEquals(marked, persisted)
        assertTrue(persisted.rolledBack)
        assertEquals(900L, persisted.rolledBackAtMillis)
        val untouched = loaded.first { it.id == "u2" }
        assertEquals(r2, untouched)
        assertFalse(untouched.rolledBack)
        assertNull(untouched.rolledBackAtMillis)
        val raw = File(historyFile.text).readText(Charsets.UTF_8)
        assertTrue(raw.contains("\"rolledBack\": true"), "落盘文本应写出 rolledBack=true：" + raw)
        assertTrue(raw.contains("900"), "落盘文本应写出回滚时间：" + raw)

        val again = ModUpdateHistory.markRolledBack(historyFile, "u1", 1000L)
        assertTrue(again is Outcome.Ok, "再次标记应成功，实际是 $again")
        val reloaded = ModUpdateHistory.load(historyFile).first { it.id == "u1" }
        assertEquals(1000L, reloaded.rolledBackAtMillis)
        assertTrue(reloaded.rolledBack)
    }

    @Test
    fun `markRolledBack 找不到 id 或写入失败时返回 Failed 且不改历史`() = runBlocking<Unit> {
        val r1 = record(id = "u1", updatedAtMillis = 100L)
        appendOk(r1)
        val before = File(historyFile.text).readText(Charsets.UTF_8)

        val missing = ModUpdateHistory.markRolledBack(historyFile, "missing-id", 500L)
        assertTrue(missing is Outcome.Failed, "找不到 id 应失败，实际是 $missing")
        val reason = (missing as Outcome.Failed).reason
        assertEquals("history", reason.stage)
        assertTrue(reason.message.contains("missing-id"), "报错应带上 id：" + reason.message)
        assertEquals(before, File(historyFile.text).readText(Charsets.UTF_8))
        assertEquals(listOf(r1), ModUpdateHistory.load(historyFile))

        // 占住 <历史文件>.part 这个 scratch 路径，让原子写第一步失败。
        val scratchBlocker = File(tempDir, "mod-update-history.json.part").apply { mkdirs() }
        val failed = ModUpdateHistory.markRolledBack(historyFile, "u1", 700L)
        assertTrue(failed is Outcome.Failed, "persist 失败应返回 Failed，实际是 $failed")
        val after = ModUpdateHistory.load(historyFile)
        assertEquals(listOf(r1), after)
        assertFalse(after.single().rolledBack)
        assertNull(after.single().rolledBackAtMillis)
        assertEquals(before, File(historyFile.text).readText(Charsets.UTF_8))
        assertFalse(scratchBlocker.exists(), "空 scratch 目录应被清理")
    }

    @Test
    fun `Windows 路径写法不同仍按同一实例过滤和分组`() = runBlocking<Unit> {
        val first = "C:\\Games\\Versions\\Pack"
        val same = "c:/games/versions/pack/"
        val other = "D:\\Games\\Versions\\Pack"
        assertEquals(true, ModUpdateHistory.sameInstance(first, same))
        assertEquals(false, ModUpdateHistory.sameInstance(first, other))
        appendOk(record(id = "mine", instanceDir = first, updatedAtMillis = 100L))
        appendOk(record(id = "other", instanceDir = other, updatedAtMillis = 200L))
        assertEquals(listOf("mine"), ModUpdateHistory.load(historyFile, same).map { it.id })
        assertEquals(listOf("other"), ModUpdateHistory.load(historyFile, other).map { it.id })

        val missingOther = ModUpdateHistory.markRolledBack(historyFile, "mine", 300L, other)
        assertTrue(missingOther is Outcome.Failed)
        assertFalse(ModUpdateHistory.load(historyFile, same).single().rolledBack)
        val marked = ModUpdateHistory.markRolledBack(historyFile, "mine", 400L, same)
        assertTrue(marked is Outcome.Ok, "同一目录的另一种写法应能标记：" + marked)
        assertEquals(400L, marked.value.rolledBackAtMillis)
    }
}
