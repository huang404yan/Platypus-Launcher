package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.repair.RepairStage
import io.github.huang404yan.platypus.core.engine.saves.LevelDat
import io.github.huang404yan.platypus.core.engine.saves.Saves
import io.github.huang404yan.platypus.core.engine.saves.WorldEntry
import io.github.huang404yan.platypus.core.engine.saves.WorldRepairStatus
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.file.Files
import java.util.Random
import java.util.zip.GZIPOutputStream
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** 后台修复运行器：全部在临时目录里造最小世界/实例，不联网。 */
class RepairRunnerTest {
    private val strings: UiStrings = UiStringsZhCn
    private val root: File = Files.createTempDirectory("platypus-repair-runner-test").toFile()
    private val gameRoot: File = File(root, "game")
    private val savesDir: File get() = File(gameRoot, "saves")

    @BeforeTest
    fun setUp() {
        RepairRunner.clear()
    }

    @AfterTest
    fun tearDown() {
        RepairRunner.clear()
        runCatching { root.deleteRecursively() }
    }

    @Test
    fun `健康世界直接给结论_不备份也不写盘`() {
        val dir = worldDir("healthy")
        writeMinimalWorld(dir)
        val id = RepairRunner.startWorld(WorldEntry(dir.toFsPath(), dir.name), gameRoot.toFsPath(), strings)
        val job = awaitJob(id)
        assertEquals(RepairKind.WORLD, job.kind)
        assertEquals(strings.repairWorldTitle("healthy"), job.title)
        assertEquals(RepairStage.DONE, job.stage)
        assertEquals(1f, job.fraction)
        assertTrue(job.finished)
        assertEquals(strings[UiText.SAVES_REPAIR_HEALTHY], job.notice)
        assertFalse(job.noticeIsError)
        assertTrue(Saves.backups(gameRoot.toFsPath()).isEmpty(), "健康世界不该产生备份")
        assertTrue(job.matchesWorld(dir.toFsPath()))
    }

    @Test
    fun `可修世界在后台修完_结果进任务通知`() {
        val dir = worldDir("broken")
        writeMinimalWorld(dir)
        File(dir, LevelDat.FILE_NAME).writeBytes(byteArrayOf(10, 0, 0, 1, 2, 3, 4))
        val id = RepairRunner.startWorld(WorldEntry(dir.toFsPath(), dir.name), gameRoot.toFsPath(), strings)
        val job = awaitJob(id)
        assertTrue(job.finished)
        assertEquals(RepairStage.DONE, job.stage)
        assertEquals(1f, job.fraction)
        assertFalse(job.noticeIsError)
        assertEquals(strings.savesRepairResult(WorldRepairStatus.REPAIRED, 0), job.notice)
        assertNotNull(LevelDat.read(dir.toFsPath()), "后台修完 level.dat 应能读")
        assertTrue(Saves.backups(gameRoot.toFsPath()).isNotEmpty(), "修复前应自动备份")
    }

    @Test
    fun `不可自动修复的世界给错误结论且不动盘`() {
        val dir = worldDir("unrepairable")
        writeMinimalWorld(dir)
        File(dir, LevelDat.FILE_NAME).writeBytes(byteArrayOf(10, 0, 0, 1, 2, 3, 4))
        assertTrue(File(dir, "level.dat_old").delete())
        val id = RepairRunner.startWorld(WorldEntry(dir.toFsPath(), dir.name), gameRoot.toFsPath(), strings)
        val job = awaitJob(id)
        assertTrue(job.finished)
        assertTrue(job.noticeIsError)
        assertEquals(strings[UiText.SAVES_REPAIR_NOT_REPAIRABLE], job.notice)
        assertEquals(RepairStage.DONE, job.stage)
        assertTrue(Saves.backups(gameRoot.toFsPath()).isEmpty())
    }

    @Test
    fun `调用立即返回_同一世界在跑时重复点返回同一个任务`() {
        val dir = slowRepairableWorld("slow-world")
        val world = WorldEntry(dir.toFsPath(), dir.name)
        val started = System.nanoTime()
        val first = RepairRunner.startWorld(world, gameRoot.toFsPath(), strings)
        val elapsedMs = (System.nanoTime() - started) / 1_000_000L
        // 世界里有 32MB 不可压缩文件，同步做备份绝不止这点时间：startWorld 必须只是派发任务。
        assertTrue(elapsedMs < 300L, "startWorld 不该等修复完成：耗时 " + elapsedMs + "ms")
        val second = RepairRunner.startWorld(world, gameRoot.toFsPath(), strings)
        assertEquals(first, second, "同一世界在跑时不该重复开 job")
        assertEquals(1, RepairRunner.jobs.value.count { it.kind == RepairKind.WORLD && it.target == dir.toFsPath().text })
        val runningNow = RepairRunner.jobs.value.firstOrNull { it.id == first }
        assertNotNull(runningNow, "任务开跑后应立刻出现在任务表里")
        assertFalse(runningNow.finished, "32MB 备份还没做完，这一刻应是进行中")
        assertEquals(RepairKind.WORLD, runningNow.kind)
        val job = awaitJob(first)
        assertTrue(job.finished)
        assertEquals(strings.savesRepairResult(WorldRepairStatus.REPAIRED, 0), job.notice)
    }

    @Test
    fun `dismiss 只关已完成的卡_clear 清空后新开任务用新 id`() {
        val dir = slowRepairableWorld("dismiss-world")
        val world = WorldEntry(dir.toFsPath(), dir.name)
        val id = RepairRunner.startWorld(world, gameRoot.toFsPath(), strings)
        // 还在跑：关不掉。
        RepairRunner.dismiss(id)
        assertNotNull(RepairRunner.jobs.value.firstOrNull { it.id == id })
        val job = awaitJob(id)
        assertTrue(job.finished)
        RepairRunner.dismiss(id)
        assertTrue(RepairRunner.jobs.value.none { it.id == id })
        RepairRunner.dismiss(id)
        RepairRunner.clear()
        assertTrue(RepairRunner.jobs.value.isEmpty())
        val dir2 = worldDir("next-world")
        writeMinimalWorld(dir2)
        val again = RepairRunner.startWorld(WorldEntry(dir2.toFsPath(), dir2.name), gameRoot.toFsPath(), strings)
        assertNotEquals(id, again)
        awaitJob(again)
    }

    @Test
    fun `健康实例后台诊断后直接给无问题结论_不联网`() {
        val game = File(root, "instance-game").apply { mkdirs() }
        val versionId = "26.4"
        val versionDir = File(game, "versions/" + versionId).apply { mkdirs() }
        File(game, "libraries/probe/lib/1.0").mkdirs()
        File(game, "assets/indexes").mkdirs()
        File(versionDir, versionId + ".json").writeText(healthyVersionJson(versionId))
        File(versionDir, versionId + ".jar").writeBytes(ByteArray(2))
        File(game, "libraries/probe/lib/1.0/lib-1.0.jar").writeBytes(ByteArray(2))
        File(game, "assets/indexes/empty.json").writeText("{}")
        val instance = Instance(
            id = versionId,
            name = "测试实例",
            gameVersion = versionId,
            directory = versionDir.path,
        )
        val id = RepairRunner.startInstance(
            instance = instance,
            gameDir = game.toFsPath(),
            strings = strings,
            manifestCacheFile = null,
            javaPath = null,
        )
        val job = awaitJob(id)
        assertEquals(RepairKind.INSTANCE, job.kind)
        assertEquals(strings.repairInstanceTitle("测试实例"), job.title)
        assertTrue(job.matchesInstance(instance))
        assertEquals(RepairStage.DONE, job.stage)
        assertEquals(1f, job.fraction)
        assertTrue(job.finished)
        assertEquals(strings[UiText.LAUNCH_REPAIR_NO_ISSUES], job.notice)
        assertFalse(job.noticeIsError)
    }

    @Test
    fun `修复完成提示约3秒后自动关闭`() {
        val dir = worldDir("auto-close")
        writeMinimalWorld(dir)
        val id = RepairRunner.startWorld(WorldEntry(dir.toFsPath(), dir.name), gameRoot.toFsPath(), strings)
        val job = awaitJob(id)
        assertTrue(job.finished)
        assertTrue(job.finishedAtMillis > 0L, "完成时应记下完成时刻")
        val deadline = System.currentTimeMillis() + 6_000L
        while (System.currentTimeMillis() < deadline && RepairRunner.jobs.value.any { it.id == id }) {
            Thread.sleep(20)
        }
        assertTrue(RepairRunner.jobs.value.none { it.id == id }, "完成提示应在约 3 秒内自动关闭")
        val elapsed = System.currentTimeMillis() - job.finishedAtMillis
        assertTrue(elapsed >= 2_500L, "不该立刻关闭：" + elapsed + "ms")
        assertTrue(elapsed <= 6_000L, "自动关闭太迟：" + elapsed + "ms")
    }

    // ---- 造数据 ----

    private fun awaitJob(id: Long, timeoutMs: Long = 30_000L): RepairJob {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val job = RepairRunner.jobs.value.firstOrNull { it.id == id }
            if (job != null && job.finished) return job
            Thread.sleep(10)
        }
        throw AssertionError("修复任务超时：" + id)
    }

    private fun worldDir(name: String): File {
        val dir = File(savesDir, name)
        dir.mkdirs()
        return dir
    }

    /** 最小可加载世界：有效 level.dat、一份有效的旧档、合法 region 头。 */
    private fun writeMinimalWorld(dir: File, levelName: String = "测试世界") {
        dir.mkdirs()
        writeLevelDat(File(dir, LevelDat.FILE_NAME), levelName)
        File(dir, LevelDat.FILE_NAME).copyTo(File(dir, "level.dat_old"), overwrite = true)
        File(dir, "region").mkdirs()
        File(dir, "region/r.0.0.mca").writeBytes(ByteArray(8192))
    }

    /** 可修（level.dat 坏、旧档有效）且带一块 32MB 不可压缩数据的慢世界，让任务真的在后台跑一会儿。 */
    private fun slowRepairableWorld(name: String): File {
        val dir = worldDir(name)
        writeMinimalWorld(dir)
        File(dir, LevelDat.FILE_NAME).writeBytes(byteArrayOf(10, 0, 0, 1, 2, 3, 4))
        val bloat = File(dir, "bloat.bin")
        val bytes = ByteArray(32 * 1024 * 1024)
        Random(7L).nextBytes(bytes)
        bloat.writeBytes(bytes)
        return dir
    }

    private fun writeLevelDat(file: File, levelName: String) {
        val out = ByteArrayOutputStream()
        val data = DataOutputStream(out)
        data.writeByte(10)
        data.writeUTF("")
        data.writeByte(10)
        data.writeUTF("Data")
        putString(data, "LevelName", levelName)
        putLong(data, "LastPlayed", 1_000L)
        putInt(data, "GameType", 0)
        putByte(data, "hardcore", 0)
        putByte(data, "allowCommands", 0)
        data.writeByte(0)
        data.writeByte(0)
        data.flush()
        file.parentFile?.mkdirs()
        GZIPOutputStream(file.outputStream()).use { it.write(out.toByteArray()) }
    }

    private fun putString(data: DataOutputStream, name: String, value: String) {
        data.writeByte(8)
        data.writeUTF(name)
        data.writeUTF(value)
    }

    private fun putLong(data: DataOutputStream, name: String, value: Long) {
        data.writeByte(4)
        data.writeUTF(name)
        data.writeLong(value)
    }

    private fun putInt(data: DataOutputStream, name: String, value: Int) {
        data.writeByte(3)
        data.writeUTF(name)
        data.writeInt(value)
    }

    private fun putByte(data: DataOutputStream, name: String, value: Int) {
        data.writeByte(1)
        data.writeUTF(name)
        data.writeByte(value)
    }

    private fun healthyVersionJson(id: String): String =
        "{" +
            "\"id\":\"$id\",\"type\":\"release\",\"mainClass\":\"net.minecraft.client.main.Main\",\"assets\":\"\"," +
            "\"assetIndex\":{\"id\":\"empty\",\"sha1\":\"00\",\"size\":2,\"url\":\"http://127.0.0.1:1/assets/empty.json\"}," +
            "\"downloads\":{\"client\":{\"sha1\":\"00\",\"size\":2,\"url\":\"http://127.0.0.1:1/client.jar\"}}," +
            "\"libraries\":[{\"name\":\"probe:lib:1.0\",\"downloads\":{\"artifact\":{\"sha1\":\"00\",\"size\":2," +
            "\"url\":\"http://127.0.0.1:1/lib.jar\",\"path\":\"probe/lib/1.0/lib-1.0.jar\"}}}]," +
            "\"javaVersion\":{\"component\":\"jre17\",\"majorVersion\":17}" +
            "}"
}
