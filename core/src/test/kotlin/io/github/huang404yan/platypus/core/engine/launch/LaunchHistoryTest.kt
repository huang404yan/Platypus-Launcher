package io.github.huang404yan.platypus.core.engine.launch

import io.github.huang404yan.platypus.core.contract.Outcome
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LaunchHistoryTest {

    private fun tempDir(): File = Files.createTempDirectory("platypus-launch-history-test").toFile()

    private fun record(
        instance: String = "i1",
        at: Long = 1000L,
        menuMs: Long? = 10_000L,
        reached: Boolean = true,
        memoryMb: Int = 4096,
        modCount: Int = 10,
    ) = LaunchRecord(
        instanceKey = instance,
        startedAtMillis = at,
        memoryMb = memoryMb,
        modCount = modCount,
        menuMs = menuMs,
        reachedMenu = reached,
    )

    @Test
    fun `append keeps last per instance and other instances`() {
        val dir = tempDir()
        val store = FileLaunchHistoryStore(File(dir, "launch-history.json"), maxPerInstance = 2)
        assertTrue(store.append(record("i1", at = 1)).let { it is Outcome.Ok })
        assertTrue(store.append(record("i1", at = 2)).let { it is Outcome.Ok })
        assertTrue(store.append(record("i2", at = 3)).let { it is Outcome.Ok })
        assertTrue(store.append(record("i1", at = 4)).let { it is Outcome.Ok })
        val loaded = store.load()
        assertEquals(listOf("i1" to 2L, "i2" to 3L, "i1" to 4L), loaded.map { it.instanceKey to it.startedAtMillis })
    }

    @Test
    fun `corrupt file loads empty and append rewrites`() {
        val dir = tempDir()
        val file = File(dir, "launch-history.json")
        file.writeText("{not json")
        val store = FileLaunchHistoryStore(file)
        assertTrue(store.load().isEmpty())
        assertTrue(store.append(record(at = 5)) is Outcome.Ok)
        assertEquals(listOf(5L), store.load().map { it.startedAtMillis })
    }

    @Test
    fun `append failure keeps existing records and returns Failed`() {
        val dir = tempDir()
        val file = File(dir, "launch-history.json")
        val store = FileLaunchHistoryStore(file)
        assertTrue(store.append(record(at = 1)) is Outcome.Ok)
        // 用空目录占住临时文件路径，下一次写临时文件必然失败
        val blocker = File(dir, "launch-history.json.part")
        assertTrue(blocker.mkdirs())
        val result = store.append(record(at = 2))
        assertTrue(result is Outcome.Failed, "写不进去必须返回 Failed：$result")
        assertEquals(listOf(1L), store.load().map { it.startedAtMillis }, "失败后原记录不能丢")
    }

    @Test
    fun `record roundtrips all fields through the file`() {
        val dir = tempDir()
        val file = File(dir, "launch-history.json")
        val store = FileLaunchHistoryStore(file)
        val full = LaunchRecord(
            platform = "desktop",
            instanceKey = "i-full",
            instanceName = "测试实例",
            gameVersion = "1.20.1",
            loader = "FABRIC",
            loaderVersion = "0.16.0",
            javaMajor = 17,
            javaVendor = "Eclipse Adoptium",
            javaArch = "amd64",
            memoryMb = 8192,
            modCount = 33,
            startedAtMillis = 1_000_000L,
            prepareMs = 500L,
            menuMs = 12_000L,
            menuAtMillis = 1_012_500L,
            exitedAtMillis = 1_600_000L,
            totalMs = 600_000L,
            reachedMenu = true,
            exitCode = 0,
        )
        assertTrue(store.append(full) is Outcome.Ok)
        assertEquals(listOf(full), store.load())
    }

    @Test
    fun `baseline needs at least three comparable samples`() {
        val current = record(at = 5000, menuMs = 20_000)
        assertNull(evaluateLaunchBaseline(listOf(record(at = 1), record(at = 2)), current))
        val verdict = evaluateLaunchBaseline(listOf(record(at = 1), record(at = 2), record(at = 3)), current)
        assertNotNull(verdict)
        assertEquals(3, verdict.sampleCount)
        assertEquals(10_000L, verdict.medianMs)
    }

    @Test
    fun `baseline flags slower than median factor plus extra`() {
        val history = listOf(record(at = 1, menuMs = 10_000), record(at = 2, menuMs = 12_000), record(at = 3, menuMs = 14_000))
        // 中位 12000，阈值 12000*1.2+1000 = 15400
        val slow = evaluateLaunchBaseline(history, record(at = 4, menuMs = 15_401))
        assertNotNull(slow)
        assertEquals(12_000L, slow.medianMs)
        assertTrue(slow.slower)
        val normal = evaluateLaunchBaseline(history, record(at = 4, menuMs = 15_400))
        assertNotNull(normal)
        assertFalse(normal.slower, "等于阈值不算变慢")
    }

    @Test
    fun `baseline ignores other config groups and unreached launches`() {
        val history = listOf(
            record(at = 1, menuMs = 10_000, memoryMb = 4096),
            record(at = 2, menuMs = 10_000, memoryMb = 4096),
            record(at = 3, menuMs = 10_000, memoryMb = 4096),
        )
        assertNull(evaluateLaunchBaseline(history, record(at = 4, menuMs = 50_000, memoryMb = 8192)), "内存不同不比较")
        assertNull(evaluateLaunchBaseline(history, record(at = 4, menuMs = 50_000, modCount = 11)), "模组数不同不比较")
        assertNull(evaluateLaunchBaseline(history, record(at = 4, menuMs = null, reached = false)), "没到主菜单不比较")
        val mixed = history + record(at = 4, menuMs = null, reached = false)
        val verdict = evaluateLaunchBaseline(mixed, record(at = 5, menuMs = 12_000))
        assertNotNull(verdict)
        assertEquals(3, verdict.sampleCount, "未到主菜单的历史记录不入样")
    }
}
