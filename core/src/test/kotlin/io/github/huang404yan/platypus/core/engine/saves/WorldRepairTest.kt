package io.github.huang404yan.platypus.core.engine.saves

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.repair.RepairProgress
import io.github.huang404yan.platypus.core.engine.repair.RepairStage
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import java.nio.file.Files
import java.util.Calendar
import java.util.zip.ZipFile
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 世界诊断与修复：全程离线，全部在临时目录里造最小世界。 */
class WorldRepairTest {
    private val root: File = Files.createTempDirectory("platypus-world-repair-test").toFile()
    private val gameRoot: File = File(root, "game")
    private val gameRootPath: FsPath get() = gameRoot.toFsPath()
    private val savesDir: File get() = File(File(gameRoot, "minecraft"), Saves.SAVES_DIR_NAME)

    @AfterTest
    fun tearDown() {
        runCatching { root.deleteRecursively() }
    }

    @Test
    fun `正常世界诊断无问题`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        val d = WorldRepair.diagnose(dir.toFsPath())
        assertTrue(d.issues.isEmpty(), d.issues.toString())
        assertTrue(d.healthy)
        assertTrue(d.levelDatUsable)
        assertTrue(d.levelDatOldUsable)
        assertFalse(d.canAutoRepair)
        assertTrue(d.suggestions.isEmpty())
    }

    @Test
    fun `空 region 头与正好填满文件的扇区算合法`() {
        val cases = listOf(
            "empty-header" to regionBytes(),
            "last-slot" to regionBytes(totalBytes = 3 * 4096, locations = mapOf(1023 to (2 to 1))),
            "ends-at-file-end" to regionBytes(totalBytes = 4 * 4096, locations = mapOf(0 to (2 to 2))),
            "two-contiguous-chunks" to regionBytes(totalBytes = 4 * 4096, locations = mapOf(0 to (2 to 1), 1 to (3 to 1))),
        )
        for ((label, bytes) in cases) {
            val dir = worldDir(label)
            writeMinimalWorld(dir)
            writeRegion(File(dir, "region/r.0.0.mca"), bytes)
            val d = WorldRepair.diagnose(dir.toFsPath())
            assertTrue(d.issues.none { it.kind == WorldIssueKind.REGION_FILE_CORRUPT }, label + ": " + d.issues)
            assertTrue(d.healthy, label + ": " + d.issues)
        }
    }

    @Test
    fun `损坏的 region 头被诊断出来`() {
        val cases = listOf(
            "0-bytes" to regionBytes(totalBytes = 0),
            "short-header" to regionBytes(totalBytes = 8191),
            "out-of-bounds" to regionBytes(totalBytes = 3 * 4096, locations = mapOf(0 to (2 to 2))),
            "points-into-header" to regionBytes(totalBytes = 3 * 4096, locations = mapOf(0 to (1 to 1))),
            "offset-zero-sectors-one" to regionBytes(totalBytes = 3 * 4096, locations = mapOf(0 to (0 to 1))),
            "offset-five-sectors-zero" to regionBytes(totalBytes = 3 * 4096, locations = mapOf(0 to (5 to 0))),
            "overlapping" to regionBytes(totalBytes = 4 * 4096, locations = mapOf(0 to (2 to 2), 1 to (3 to 1))),
        )
        cases.forEachIndexed { index, (label, bytes) ->
            val dir = worldDir("bad-region-" + index)
            writeMinimalWorld(dir)
            val region = File(dir, "region/r.0.0.mca")
            writeRegion(region, bytes)
            val d = WorldRepair.diagnose(dir.toFsPath())
            assertFalse(d.healthy, label)
            val issue = d.issues.singleOrNull { it.kind == WorldIssueKind.REGION_FILE_CORRUPT }
            assertNotNull(issue, label + ": " + d.issues)
            assertEquals(WorldIssueSeverity.ERROR, issue.severity, label)
            assertEquals("region/r.0.0.mca", issue.path, label)
            assertFalse(issue.autoRepairable, label)
            assertTrue(issue.suggestions.contains(WorldFixHint.RESTORE_WORLD_FROM_BACKUP), label)
            assertFalse(d.canAutoRepair, label)
            assertTrue(bytes.contentEquals(region.readBytes()), label + "：诊断不该改文件")
        }
    }

    @Test
    fun `region 目录缺失或没有 mca 时诊断 REGION_MISSING`() {
        val dirA = worldDir("no-region")
        writeMinimalWorld(dirA)
        assertTrue(File(dirA, "region/r.0.0.mca").delete())
        assertTrue(File(dirA, "region").delete())
        val a = WorldRepair.diagnose(dirA.toFsPath())
        val issueA = a.issues.single { it.kind == WorldIssueKind.REGION_MISSING }
        assertEquals(WorldIssueSeverity.ERROR, issueA.severity)
        assertEquals("region", issueA.path)
        assertFalse(issueA.autoRepairable)
        assertFalse(a.healthy)

        val dirB = worldDir("empty-region")
        writeMinimalWorld(dirB)
        assertTrue(File(dirB, "region/r.0.0.mca").delete())
        File(dirB, "region/notes.txt").writeText("不是区块文件")
        val b = WorldRepair.diagnose(dirB.toFsPath())
        val issueB = b.issues.single { it.kind == WorldIssueKind.REGION_MISSING }
        assertEquals("no_mca_files", issueB.detail)
        assertFalse(b.healthy)

        val report = WorldRepair.repair(dirB.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.NOT_REPAIRABLE, report.status)
        assertFalse(report.ok)
        assertFalse(report.changed)
        assertNull(report.backup)
        assertTrue(Saves.backups(gameRootPath).isEmpty())
        assertTrue(File(dirB, "region/notes.txt").exists())
    }

    @Test
    fun `level_dat 缺失而旧档有效时诊断可修且不写盘`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        val level = File(dir, LevelDat.FILE_NAME)
        assertTrue(level.delete())
        val d = WorldRepair.diagnose(dir.toFsPath())
        val missing = d.issues.single { it.kind == WorldIssueKind.LEVEL_DAT_MISSING }
        assertEquals(WorldIssueSeverity.ERROR, missing.severity)
        assertEquals("level.dat", missing.path)
        assertTrue(missing.autoRepairable)
        assertTrue(missing.suggestions.contains(WorldFixHint.RESTORE_LEVEL_DAT_FROM_OLD))
        val old = d.issues.single { it.kind == WorldIssueKind.LEVEL_DAT_OLD_USABLE }
        assertEquals(WorldIssueSeverity.INFO, old.severity)
        assertFalse(old.autoRepairable)
        assertTrue(d.canAutoRepair)
        assertFalse(d.healthy)
        assertFalse(d.levelDatUsable)
        assertTrue(d.levelDatOldUsable)
        assertFalse(level.exists(), "诊断不应该把 level.dat 造出来")
        assertFalse(File(dir, WorldRepair.BROKEN_LEVEL_NAME).exists())
        assertTrue(Saves.backups(gameRootPath).isEmpty())
    }

    @Test
    fun `level_dat 缺失时修复用旧档恢复且备份里没有 level_dat`() {
        val dir = worldDir()
        writeMinimalWorld(dir, levelName = "被修世界")
        val oldBytes = File(dir, WorldRepair.LEVEL_DAT_OLD_NAME).readBytes()
        assertTrue(File(dir, LevelDat.FILE_NAME).delete())
        val report = WorldRepair.repair(dir.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.REPAIRED, report.status)
        assertTrue(report.ok)
        assertTrue(report.fixed)
        assertTrue(report.changed)
        assertFalse(report.before.levelDatUsable)
        assertTrue(report.after.levelDatUsable)
        assertTrue(report.after.healthy)
        val action = report.actions.single()
        assertEquals(WorldRepairActionKind.RESTORE_LEVEL_DAT_FROM_OLD, action.kind)
        assertEquals("level.dat", action.path)
        assertEquals("level.dat_old", action.source)
        assertEquals("", action.keptOriginalAs)
        val backup = assertNotNull(report.backup)
        assertTrue(LocalFiles.isFile(backup.zip))
        assertEquals("world", backup.name)
        val names = zipEntryNames(File(backup.zip.text))
        assertFalse(names.contains("level.dat"), names.toString())
        assertTrue(names.contains("level.dat_old"), names.toString())
        assertTrue(oldBytes.contentEquals(File(dir, LevelDat.FILE_NAME).readBytes()))
        assertEquals("被修世界", LevelDat.read(dir.toFsPath())?.levelName)
        assertFalse(File(dir, WorldRepair.BROKEN_LEVEL_NAME).exists())
        val listed = Saves.backups(gameRootPath).single()
        assertEquals(backup.zip.text, listed.zip.text)
    }

    @Test
    fun `level_dat 损坏时修复用旧档恢复并保留坏档`() {
        val dir = worldDir()
        writeMinimalWorld(dir, levelName = "恢复后名字")
        val oldBytes = File(dir, WorldRepair.LEVEL_DAT_OLD_NAME).readBytes()
        val garbage = byteArrayOf(10, 0, 0, 1, 2, 3, 4)
        File(dir, LevelDat.FILE_NAME).writeBytes(garbage)
        val d = WorldRepair.diagnose(dir.toFsPath())
        val bad = d.issues.single { it.kind == WorldIssueKind.LEVEL_DAT_UNREADABLE }
        assertEquals(WorldIssueSeverity.ERROR, bad.severity)
        assertTrue(bad.autoRepairable)
        val report = WorldRepair.repair(dir.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.REPAIRED, report.status)
        assertTrue(report.ok)
        assertTrue(report.fixed)
        assertTrue(report.changed)
        assertTrue(report.before.issues.any { it.kind == WorldIssueKind.LEVEL_DAT_UNREADABLE })
        assertTrue(report.after.errors.isEmpty(), report.after.issues.toString())
        val action = report.actions.single()
        assertEquals(WorldRepairActionKind.RESTORE_LEVEL_DAT_FROM_OLD, action.kind)
        assertEquals("level.dat.broken", action.keptOriginalAs)
        assertTrue(oldBytes.contentEquals(File(dir, LevelDat.FILE_NAME).readBytes()))
        assertEquals("恢复后名字", LevelDat.read(dir.toFsPath())?.levelName)
        val broken = File(dir, WorldRepair.BROKEN_LEVEL_NAME)
        assertTrue(broken.isFile)
        assertTrue(garbage.contentEquals(broken.readBytes()), "坏档应原样保留在 level.dat.broken")
        val backup = assertNotNull(report.backup)
        assertTrue(garbage.contentEquals(zipEntryBytes(File(backup.zip.text), "level.dat")), "备份必须先于修复拍下坏档")
        assertFalse(zipEntryNames(File(backup.zip.text)).contains("level.dat.broken"))
    }

    @Test
    fun `level_dat 空文件时也能用旧档恢复`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        File(dir, LevelDat.FILE_NAME).writeBytes(ByteArray(0))
        val d = WorldRepair.diagnose(dir.toFsPath())
        assertTrue(d.issues.any { it.kind == WorldIssueKind.LEVEL_DAT_EMPTY && it.autoRepairable })
        val report = WorldRepair.repair(dir.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.REPAIRED, report.status)
        assertNotNull(LevelDat.read(dir.toFsPath()))
        val broken = File(dir, WorldRepair.BROKEN_LEVEL_NAME)
        assertTrue(broken.isFile)
        assertEquals(0L, broken.length())
        assertEquals("level.dat.broken", report.actions.single().keptOriginalAs)
    }

    @Test
    fun `level_dat 与旧档都坏时报告不可修且一个字节都不动`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        val garbage = byteArrayOf(10, 0, 0, 1, 2, 3, 4)
        val oldGarbage = byteArrayOf(9, 9, 9)
        File(dir, LevelDat.FILE_NAME).writeBytes(garbage)
        File(dir, WorldRepair.LEVEL_DAT_OLD_NAME).writeBytes(oldGarbage)
        val regionBefore = File(dir, "region/r.0.0.mca").readBytes()
        val d = WorldRepair.diagnose(dir.toFsPath())
        val bad = d.issues.single { it.kind == WorldIssueKind.LEVEL_DAT_UNREADABLE }
        assertFalse(bad.autoRepairable)
        assertTrue(bad.suggestions.contains(WorldFixHint.RESTORE_WORLD_FROM_BACKUP))
        assertTrue(bad.suggestions.contains(WorldFixHint.USE_EXTERNAL_TOOL))
        assertTrue(d.issues.any { it.kind == WorldIssueKind.LEVEL_DAT_OLD_UNUSABLE && it.severity == WorldIssueSeverity.WARNING })
        assertFalse(d.canAutoRepair)
        assertTrue(d.suggestions.contains(WorldFixHint.RESTORE_WORLD_FROM_BACKUP))
        assertTrue(d.suggestions.contains(WorldFixHint.USE_EXTERNAL_TOOL))
        val report = WorldRepair.repair(dir.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.NOT_REPAIRABLE, report.status)
        assertFalse(report.ok)
        assertFalse(report.fixed)
        assertFalse(report.changed)
        assertNull(report.backup)
        assertTrue(report.actions.isEmpty())
        assertFalse(report.before.healthy)
        assertFalse(report.after.healthy)
        assertTrue(report.remaining.any { it.kind == WorldIssueKind.LEVEL_DAT_UNREADABLE })
        assertTrue(garbage.contentEquals(File(dir, LevelDat.FILE_NAME).readBytes()))
        assertTrue(oldGarbage.contentEquals(File(dir, WorldRepair.LEVEL_DAT_OLD_NAME).readBytes()))
        assertTrue(regionBefore.contentEquals(File(dir, "region/r.0.0.mca").readBytes()))
        assertFalse(File(dir, WorldRepair.BROKEN_LEVEL_NAME).exists())
        assertTrue(Saves.backups(gameRootPath).isEmpty())
    }

    @Test
    fun `level_dat 与旧档都没有时不可修且不造文件`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        assertTrue(File(dir, LevelDat.FILE_NAME).delete())
        assertTrue(File(dir, WorldRepair.LEVEL_DAT_OLD_NAME).delete())
        val d = WorldRepair.diagnose(dir.toFsPath())
        val missing = d.issues.single { it.kind == WorldIssueKind.LEVEL_DAT_MISSING }
        assertFalse(missing.autoRepairable)
        assertFalse(d.levelDatOldUsable)
        assertTrue(d.issues.none { it.kind == WorldIssueKind.LEVEL_DAT_OLD_USABLE })
        val report = WorldRepair.repair(dir.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.NOT_REPAIRABLE, report.status)
        assertNull(report.backup)
        assertFalse(File(dir, LevelDat.FILE_NAME).exists())
        assertFalse(File(dir, WorldRepair.BROKEN_LEVEL_NAME).exists())
        assertTrue(Saves.backups(gameRootPath).isEmpty())
    }

    @Test
    fun `修复幂等且不重复备份也不覆盖已有 broken`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        val garbage = "不是 NBT".toByteArray()
        File(dir, LevelDat.FILE_NAME).writeBytes(garbage)
        val first = WorldRepair.repair(dir.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.REPAIRED, first.status)
        assertEquals(1, Saves.backups(gameRootPath).size)
        val levelAfterFirst = File(dir, LevelDat.FILE_NAME).readBytes()
        val brokenAfterFirst = File(dir, WorldRepair.BROKEN_LEVEL_NAME).readBytes()
        assertTrue(garbage.contentEquals(brokenAfterFirst))

        val second = WorldRepair.repair(dir.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.ALREADY_HEALTHY, second.status)
        assertTrue(second.ok)
        assertFalse(second.fixed)
        assertFalse(second.changed)
        assertNull(second.backup)
        assertTrue(second.actions.isEmpty())
        assertEquals(1, Saves.backups(gameRootPath).size)
        assertTrue(levelAfterFirst.contentEquals(File(dir, LevelDat.FILE_NAME).readBytes()))
        assertTrue(brokenAfterFirst.contentEquals(File(dir, WorldRepair.BROKEN_LEVEL_NAME).readBytes()))

        // 再坏一次：会重新备份并修好，但已有的 .broken 保留最初那一份，不被覆盖
        File(dir, LevelDat.FILE_NAME).writeBytes(byteArrayOf(7, 7, 7))
        val third = WorldRepair.repair(dir.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.REPAIRED, third.status)
        assertEquals(2, Saves.backups(gameRootPath).size)
        assertTrue(garbage.contentEquals(File(dir, WorldRepair.BROKEN_LEVEL_NAME).readBytes()))
        assertEquals("level.dat.broken", third.actions.single().keptOriginalAs)
        assertNotNull(LevelDat.read(dir.toFsPath()))
    }

    @Test
    fun `自动备份失败时中止不修复`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        val garbage = byteArrayOf(10, 0, 0, 1, 2, 3, 4)
        File(dir, LevelDat.FILE_NAME).writeBytes(garbage)
        val blocker = File(File(gameRoot, "platypus"), "saves-backup")
        blocker.parentFile.mkdirs()
        blocker.writeText("占住备份目录的位置")
        val reason = WorldRepair.repair(dir.toFsPath(), gameRootPath).failure()
        assertEquals("备份存档", reason.stage)
        assertTrue(garbage.contentEquals(File(dir, LevelDat.FILE_NAME).readBytes()))
        assertFalse(File(dir, WorldRepair.BROKEN_LEVEL_NAME).exists())
        assertTrue(File(dir, WorldRepair.LEVEL_DAT_OLD_NAME).isFile)
        assertTrue(blocker.isFile, "阻塞物不该被清掉")
        assertTrue(Saves.backups(gameRootPath).isEmpty())
        assertFalse(LocalFiles.isDirectory(Saves.backupDir(gameRootPath)))
    }

    @Test
    fun `level_dat 可修但 region 损坏时只修 level 并保留 region 问题`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        File(dir, LevelDat.FILE_NAME).writeBytes(byteArrayOf(10, 0, 0, 1, 2, 3, 4))
        val badRegion = regionBytes(totalBytes = 3 * 4096, locations = mapOf(0 to (2 to 2)))
        writeRegion(File(dir, "region/r.0.0.mca"), badRegion)
        val report = WorldRepair.repair(dir.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.PARTIALLY_REPAIRED, report.status)
        assertFalse(report.ok)
        assertFalse(report.fixed)
        assertTrue(report.changed)
        assertNotNull(report.backup)
        assertEquals(1, report.actions.size)
        assertNotNull(LevelDat.read(dir.toFsPath()))
        val remaining = report.remaining.single { it.kind == WorldIssueKind.REGION_FILE_CORRUPT }
        assertEquals("region/r.0.0.mca", remaining.path)
        assertTrue(report.after.issues.any { it.kind == WorldIssueKind.REGION_FILE_CORRUPT })
        assertTrue(badRegion.contentEquals(File(dir, "region/r.0.0.mca").readBytes()), "region 文件不许被改")
        assertTrue(File(dir, "region/r.0.0.mca").isFile)
    }

    @Test
    fun `健康世界修复不改盘也不备份`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        val levelBytes = File(dir, LevelDat.FILE_NAME).readBytes()
        val oldBytes = File(dir, WorldRepair.LEVEL_DAT_OLD_NAME).readBytes()
        val report = WorldRepair.repair(dir.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.ALREADY_HEALTHY, report.status)
        assertTrue(report.ok)
        assertFalse(report.fixed)
        assertFalse(report.changed)
        assertNull(report.backup)
        assertTrue(report.actions.isEmpty())
        assertTrue(levelBytes.contentEquals(File(dir, LevelDat.FILE_NAME).readBytes()))
        assertTrue(oldBytes.contentEquals(File(dir, WorldRepair.LEVEL_DAT_OLD_NAME).readBytes()))
        assertTrue(Saves.backups(gameRootPath).isEmpty())
    }

    @Test
    fun `备份列表带界面要的时间名字与大小`() {
        val backupDir = File(Saves.backupDir(gameRootPath).text)
        backupDir.mkdirs()
        val named = File(backupDir, "我的世界-20261115-143012.zip")
        named.writeBytes(ByteArray(37))
        val expectedTime = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.NOVEMBER, 15, 14, 30, 12)
        }.timeInMillis
        val listed = Saves.backups(gameRootPath).single()
        assertEquals("我的世界", listed.name)
        assertEquals(37L, listed.sizeBytes)
        assertEquals(expectedTime, listed.createdAt)
        assertEquals(named.toFsPath(), listed.zip)

        val world = worldDir()
        writeMinimalWorld(world, "真备份世界")
        val entry = Saves.scan(File(gameRoot, "minecraft").toFsPath()).worlds.single { it.name == "world" }
        val made = when (val b = Saves.backup(entry, gameRootPath)) {
            is Outcome.Ok -> b.value
            is Outcome.Failed -> throw AssertionError(b.reason.message)
            Outcome.Cancelled -> throw AssertionError("被取消")
        }
        val all = Saves.backups(gameRootPath)
        assertEquals(2, all.size)
        val fromList = all.first { it.zip.text == made.zip.text }
        assertEquals(made.name, fromList.name)
        assertEquals(made.sizeBytes, fromList.sizeBytes)
        assertTrue(fromList.createdAt in (made.createdAt - 1000)..made.createdAt, "文件名里的时间应落在真实备份前 1 秒内")
        assertEquals(File(made.zip.text).length(), fromList.sizeBytes)
        assertTrue(made.sizeBytes > 0L)
    }

    @Test
    fun `维度 level_dat 缺失或损坏只记警告`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        val nether = File(dir, "DIM-1")
        nether.mkdirs()
        File(nether, LevelDat.FILE_NAME).writeBytes(byteArrayOf(1, 2, 3))
        writeRegion(File(nether, "region/r.0.0.mca"), regionBytes(totalBytes = 100))
        File(dir, "DIM1").mkdirs()
        val d = WorldRepair.diagnose(dir.toFsPath())
        assertTrue(d.healthy, "维度问题只是 warning：" + d.issues)
        val unreadable = d.issues.single { it.kind == WorldIssueKind.DIMENSION_LEVEL_DAT_UNREADABLE }
        assertEquals(WorldIssueSeverity.WARNING, unreadable.severity)
        assertEquals("DIM-1/level.dat", unreadable.path)
        val missing = d.issues.single { it.kind == WorldIssueKind.DIMENSION_LEVEL_DAT_MISSING }
        assertEquals(WorldIssueSeverity.WARNING, missing.severity)
        assertEquals("DIM1/level.dat", missing.path)
        val corrupt = d.issues.single { it.kind == WorldIssueKind.DIMENSION_REGION_FILE_CORRUPT }
        assertEquals(WorldIssueSeverity.WARNING, corrupt.severity)
        assertEquals("DIM-1/region/r.0.0.mca", corrupt.path)
        assertFalse(d.canAutoRepair)
        val report = WorldRepair.repair(dir.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.ALREADY_HEALTHY, report.status)
        assertNull(report.backup)
    }

    @Test
    fun `主档有效而旧档损坏只是警告`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        File(dir, WorldRepair.LEVEL_DAT_OLD_NAME).writeBytes(byteArrayOf(1, 2, 3))
        val d = WorldRepair.diagnose(dir.toFsPath())
        assertTrue(d.healthy)
        assertFalse(d.levelDatOldUsable)
        val warning = d.issues.single()
        assertEquals(WorldIssueKind.LEVEL_DAT_OLD_UNUSABLE, warning.kind)
        assertEquals(WorldIssueSeverity.WARNING, warning.severity)
        val report = WorldRepair.repair(dir.toFsPath(), gameRootPath).reportOrFail()
        assertEquals(WorldRepairStatus.ALREADY_HEALTHY, report.status)
        assertNull(report.backup)
        assertFalse(File(dir, WorldRepair.BROKEN_LEVEL_NAME).exists())
    }

    @Test
    fun `世界目录不存在时诊断指出且修复失败`() {
        val missing = File(savesDir, "does-not-exist")
        val d = WorldRepair.diagnose(missing.toFsPath())
        assertFalse(d.healthy)
        assertEquals(WorldIssueKind.WORLD_DIR_MISSING, d.issues.single().kind)
        assertFalse(d.canAutoRepair)
        assertFalse(d.levelDatUsable)
        val reason = WorldRepair.repair(missing.toFsPath(), gameRootPath).failure()
        assertEquals("还原存档", reason.stage)
        assertFalse(missing.exists())
        assertTrue(Saves.backups(gameRootPath).isEmpty())
    }

    @Test
    fun `修复按阶段汇报进度并以 DONE 1 收尾`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        File(dir, LevelDat.FILE_NAME).writeBytes(byteArrayOf(10, 0, 0, 1, 2, 3, 4))
        val events = mutableListOf<RepairProgress>()
        val report = WorldRepair.repair(dir.toFsPath(), gameRootPath, onProgress = { events += it }).reportOrFail()
        assertEquals(WorldRepairStatus.REPAIRED, report.status)
        assertEquals(
            listOf(
                RepairStage.DIAGNOSING,
                RepairStage.BACKING_UP,
                RepairStage.FIXING,
                RepairStage.VERIFYING,
                RepairStage.DONE,
            ),
            events.map { it.stage },
        )
        assertNull(events.first().fraction)
        assertNull(events.first { it.stage == RepairStage.BACKING_UP }.fraction)
        assertNull(events.first { it.stage == RepairStage.FIXING }.fraction)
        assertNull(events.first { it.stage == RepairStage.VERIFYING }.fraction)
        assertEquals(1f, events.last().fraction)
    }

    @Test
    fun `无需修复与失败路径也以 DONE 1 收尾`() {
        val healthyDir = worldDir("healthy-progress")
        writeMinimalWorld(healthyDir)
        val healthyEvents = mutableListOf<RepairProgress>()
        val healthy = WorldRepair.repair(healthyDir.toFsPath(), gameRootPath, onProgress = { healthyEvents += it }).reportOrFail()
        assertEquals(WorldRepairStatus.ALREADY_HEALTHY, healthy.status)
        assertEquals(listOf(RepairStage.DIAGNOSING, RepairStage.DONE), healthyEvents.map { it.stage })
        assertEquals(1f, healthyEvents.last().fraction)

        val missing = File(savesDir, "progress-missing")
        val failedEvents = mutableListOf<RepairProgress>()
        val failed = WorldRepair.repair(missing.toFsPath(), gameRootPath, onProgress = { failedEvents += it })
        assertTrue(failed is Outcome.Failed)
        assertEquals(listOf(RepairStage.DIAGNOSING, RepairStage.DONE), failedEvents.map { it.stage })
        assertEquals(1f, failedEvents.last().fraction)
    }

    @Test
    fun `进度回调抛异常不影响存档修复`() {
        val dir = worldDir()
        writeMinimalWorld(dir)
        File(dir, LevelDat.FILE_NAME).writeBytes(byteArrayOf(10, 0, 0, 1, 2, 3, 4))
        var calls = 0
        val report = WorldRepair.repair(dir.toFsPath(), gameRootPath, onProgress = {
            calls += 1
            throw IllegalStateException("progress boom")
        }).reportOrFail()
        assertEquals(WorldRepairStatus.REPAIRED, report.status)
        assertEquals(5, calls)
        assertNotNull(LevelDat.read(dir.toFsPath()))
    }

    // ---- 造数据 ----

    private fun worldDir(name: String = "world"): File {
        val dir = File(savesDir, name)
        dir.mkdirs()
        return dir
    }

    /** 最小可加载世界：有效 level.dat、一份有效的旧档、合法 region 头。 */
    private fun writeMinimalWorld(dir: File, levelName: String = "测试世界") {
        dir.mkdirs()
        LevelDatWriter.write(File(dir, LevelDat.FILE_NAME), levelName, 1_000L)
        File(dir, LevelDat.FILE_NAME).copyTo(File(dir, WorldRepair.LEVEL_DAT_OLD_NAME), overwrite = true)
        writeRegion(File(dir, "region/r.0.0.mca"), regionBytes(totalBytes = 3 * 4096, locations = mapOf(0 to (2 to 1))))
    }

    private fun writeRegion(file: File, bytes: ByteArray) {
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
    }

    /** 8KB 头 + 若干 4KB 扇区；locations 的 key 是区块下标，value 是（起始扇区, 扇区数）。 */
    private fun regionBytes(totalBytes: Int = 8192, locations: Map<Int, Pair<Int, Int>> = emptyMap()): ByteArray {
        val bytes = ByteArray(totalBytes)
        for ((index, value) in locations) {
            val location = (value.first shl 8) or (value.second and 0xFF)
            val at = index * 4
            bytes[at] = (location ushr 24).toByte()
            bytes[at + 1] = (location ushr 16).toByte()
            bytes[at + 2] = (location ushr 8).toByte()
            bytes[at + 3] = location.toByte()
        }
        return bytes
    }

    private fun zipEntryNames(zip: File): List<String> =
        ZipFile(zip).use { archive -> archive.entries().asSequence().map { it.name }.toList() }

    private fun zipEntryBytes(zip: File, name: String): ByteArray? =
        ZipFile(zip).use { archive ->
            archive.getEntry(name)?.let { entry -> archive.getInputStream(entry).use { it.readBytes() } }
        }

    private fun Outcome<WorldRepairReport>.reportOrFail(): WorldRepairReport = when (this) {
        is Outcome.Ok -> value
        is Outcome.Failed -> throw AssertionError("修复失败：" + reason.stage + "：" + reason.message)
        Outcome.Cancelled -> throw AssertionError("被取消了")
    }

    private fun Outcome<WorldRepairReport>.failure(): FailureReason = when (this) {
        is Outcome.Ok -> throw AssertionError("本来该失败却成功：" + value.status)
        is Outcome.Failed -> reason
        Outcome.Cancelled -> throw AssertionError("被取消了，不是失败")
    }
}
