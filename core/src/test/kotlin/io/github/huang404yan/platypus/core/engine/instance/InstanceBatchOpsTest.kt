package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.mods.ModUpdateResult
import io.github.huang404yan.platypus.core.engine.mods.ModVersionLookup
import io.github.huang404yan.platypus.core.contract.mod.ModVersionFile
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFile
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * 多实例批量操作的分账（docs/73 B13）。
 *
 * 核心承诺只有三条，每条都要有测试盯着：逐实例执行、一条失败不中断其余、
 * 失败不回滚已成功的。检查更新与更新模组用注入的假 check / install，
 * 导出备份用真目录真文件（InstanceArchive 本身已有单测）。
 */
class InstanceBatchOpsTest {

    private val zh = UiStringsZhCn

    private fun instance(id: String, locked: Boolean = false) = Instance(
        id = id,
        name = "实例 " + id,
        gameVersion = "1.20.1",
        directory = "C:/mc/versions/" + id,
        locked = locked,
    )

    /** 查得到、也有新版的一条结果（status = OUTDATED）。 */
    private fun outdated(fileName: String) = ModUpdateResult(
        fileName = fileName,
        sha1 = "a".repeat(40),
        lookup = ModVersionLookup(sha1 = "a".repeat(40), projectId = "p", versionNumber = "1.0.0", fileName = fileName),
        latest = ModVersionFile(
            projectSlug = "p",
            versionNumber = "2.0.0",
            fileName = fileName.removeSuffix(".jar") + "-2.0.0.jar",
            url = "https://example.com/" + fileName,
        ),
    )

    /** 已是最新的一条结果（status = UP_TO_DATE，不该被装）。 */
    private fun upToDate(fileName: String) = ModUpdateResult(
        fileName = fileName,
        sha1 = "b".repeat(40),
        lookup = ModVersionLookup(sha1 = "b".repeat(40), projectId = "p", versionNumber = "2.0.0", fileName = fileName),
        latest = ModVersionFile(projectSlug = "p", versionNumber = "2.0.0", fileName = fileName, url = "https://example.com/" + fileName),
    )

    private fun tempDir(): FsPath = Files.createTempDirectory("platypus-batch-test").toFile().toFsPath()

    /** 造一个带版本壳与一点数据的实例（与 InstanceArchiveTest 同样的夹具形状）。 */
    private fun makeInstance(root: FsPath, id: String): Instance {
        val dir = root.child("versions").child(id)
        LocalFiles.makeDirs(dir.child("mods"))
        LocalFiles.writeBytes(dir.child(id + ".jar"), ByteArray(64) { 1 })
        LocalFiles.writeBytes(dir.child("mods/example.jar"), ByteArray(16) { 2 })
        return Instance(
            id = id,
            name = "实例 " + id,
            gameVersion = "1.20.1",
            directory = dir.text,
            memoryMb = 4096,
        )
    }

    @Test
    fun `逐实例执行，一条失败不中断其余`() = runBlocking<Unit> {
        val instances = listOf(instance("a"), instance("b"), instance("c"))
        val report = InstanceBatchOps.runEach(instances, zh) { inst ->
            if (inst.id == "b") Outcome.Failed(FailureReason("stage-test", "坏了")) else Outcome.Ok("好了 " + inst.id)
        }
        assertEquals(listOf("a", "c"), report.succeeded.map { it.id })
        assertEquals(listOf("b"), report.failed.map { it.id })
        assertEquals("坏了", report.failed.single().message)
        // 汇总句把成败与原因都交代了，不是只给一句「有失败」。
        val summary = report.summarize(zh)
        assertTrue(summary.contains(zh.batchSummary(2, 1)), summary)
        assertTrue(summary.contains(zh.batchItemFailed("实例 b", "坏了")), summary)
    }

    @Test
    fun `动作抛出的普通异常折成该实例的失败原因`() = runBlocking<Unit> {
        val report = InstanceBatchOps.runEach(listOf(instance("a"), instance("b")), zh) { inst ->
            if (inst.id == "a") throw IllegalStateException("boom") else Outcome.Ok("ok")
        }
        assertEquals(listOf("b"), report.succeeded.map { it.id })
        assertEquals("boom", report.failed.single().message)
    }

    @Test
    fun `取消时停在当前条，跑完的照记账，剩下的不再跑`() = runBlocking<Unit> {
        val processed = mutableListOf<String>()
        val report = InstanceBatchOps.runEach(listOf(instance("a"), instance("b"), instance("c")), zh) { inst ->
            processed += inst.id
            if (inst.id == "b") Outcome.Cancelled else Outcome.Ok("ok")
        }
        assertEquals(listOf("a", "b"), processed)
        assertEquals(1, report.succeeded.size)
        assertEquals(0, report.failed.size)
    }

    @Test
    fun `批量改设置走 InstanceEdits，锁定的按失败记账且不落盘`() = runBlocking<Unit> {
        val a = instance("a")
        val locked = instance("b", locked = true)
        val committed = mutableListOf<Instance>()
        val report = InstanceBatchOps.applyEdits(
            instances = listOf(a, locked),
            memoryText = "8192",
            jvmArgsText = "-XX:+UseG1GC",
            javaPath = "C:/java/bin/java.exe",
            strings = zh,
        ) { inst ->
            committed += inst
            Outcome.Ok(Unit)
        }
        assertEquals(listOf("a"), report.succeeded.map { it.id })
        assertEquals(listOf("b"), report.failed.map { it.id })
        assertEquals(zh.instanceLocked, report.failed.single().message)
        // 失败不落盘：锁定的那一条没有进 commit，也没有被「先改再说」。
        assertEquals(1, committed.size)
        val saved = committed.single()
        assertEquals(8192, saved.memoryMb)
        assertEquals("C:/java/bin/java.exe", saved.javaPath)
        assertEquals(listOf("-XX:+UseG1GC"), saved.extraJvmArgs)
        // 成功一条的话术就是单实例保存的那句。
        assertEquals(zh.instanceSavedLine(8192, 1, 0), report.succeeded.single().message)
    }

    @Test
    fun `批量改设置输入不合法时每条都按失败记账，commit 一次都不调`() = runBlocking<Unit> {
        var commits = 0
        val report = InstanceBatchOps.applyEdits(
            instances = listOf(instance("a"), instance("b")),
            memoryText = "八G",
            jvmArgsText = "",
            javaPath = "",
            strings = zh,
        ) { _ ->
            commits++
            Outcome.Ok(Unit)
        }
        assertEquals(0, commits)
        assertEquals(0, report.succeeded.size)
        assertEquals(listOf("a", "b"), report.failed.map { it.id })
        report.failed.forEach { assertEquals(zh.instanceBadMemory, it.message) }
    }

    @Test
    fun `批量检查更新逐实例汇总可更新数`() = runBlocking<Unit> {
        val report = InstanceBatchOps.checkUpdates(
            instances = listOf(instance("a"), instance("b")),
            strings = zh,
            check = { inst ->
                if (inst.id == "a") {
                    Outcome.Ok(listOf(outdated("m1.jar"), upToDate("m2.jar"), upToDate("m3.jar")))
                } else {
                    Outcome.Failed(FailureReason("stage-net", "网络不通"))
                }
            },
        )
        assertEquals(1, report.succeeded.size)
        assertEquals(zh.batchCheckUpdatesDone(1), report.succeeded.single().message)
        assertEquals("网络不通", report.failed.single().message)
    }

    @Test
    fun `批量更新模组一条失败不中断同一实例的其余模组，已成功的不回滚`() = runBlocking<Unit> {
        val calls = mutableListOf<String>()
        val report = InstanceBatchOps.updateMods(
            instances = listOf(instance("a")),
            flow = io.github.huang404yan.platypus.core.engine.mods.ModInstallFlow(),
            historyFile = null,
            strings = zh,
            check = { Outcome.Ok(listOf(outdated("m1.jar"), outdated("m2.jar"), outdated("m3.jar"))) },
            install = { _, result ->
                calls += result.fileName
                if (result.fileName == "m2.jar") Outcome.Failed(FailureReason("stage-dl", "下载失败")) else Outcome.Ok(Unit)
            },
        )
        // m2 失败后 m3 照装：与单实例 updateMany 的分账同一规矩。
        assertEquals(listOf("m1.jar", "m2.jar", "m3.jar"), calls)
        assertEquals(0, report.succeeded.size)
        assertEquals(1, report.failed.size)
        val message = report.failed.single().message
        assertTrue(message.contains(zh.batchUpdateModsPartial(2, 1)), message)
        assertTrue(message.contains("下载失败"), message)
    }

    @Test
    fun `批量更新模组全部成功给结论，无可更新时一次都不装`() = runBlocking<Unit> {
        val report = InstanceBatchOps.updateMods(
            instances = listOf(instance("a"), instance("b")),
            flow = io.github.huang404yan.platypus.core.engine.mods.ModInstallFlow(),
            historyFile = null,
            strings = zh,
            check = { inst ->
                if (inst.id == "a") Outcome.Ok(listOf(outdated("m1.jar"), outdated("m2.jar")))
                else Outcome.Ok(listOf(upToDate("m4.jar")))
            },
            install = { _, _ -> Outcome.Ok(Unit) },
        )
        assertEquals(2, report.succeeded.size)
        assertEquals(zh.batchUpdateModsDone(2), report.succeeded[0].message)
        assertEquals(zh.batchCheckUpdatesDone(0), report.succeeded[1].message)
        assertEquals(0, report.failed.size)
    }

    @Test
    fun `批量导出备份撞名往后编号，部分失败逐条分账`() = runBlocking<Unit> {
        val root = tempDir()
        try {
            val good = makeInstance(root, "a")
            val missing = instance("missing").copy(directory = root.child("versions").child("missing").text)
            val target = root.child("backup")
            LocalFiles.makeDirs(target)
            // 预先占掉 good 的默认名：批量导出不能悄悄覆盖上次的备份。
            LocalFiles.writeBytes(target.child("a.zip"), ByteArray(1))
            val report = InstanceBatchOps.exportBackups(listOf(good, missing), target, zh)
            assertEquals(1, report.succeeded.size)
            assertEquals(1, report.failed.size)
            assertEquals(1L, LocalFiles.sizeOrZero(target.child("a.zip")))
            assertTrue(LocalFiles.exists(target.child("a-2.zip")), "被占用的名字应让位给 a-2.zip")
            assertEquals(zh.batchBackupDone("a-2.zip"), report.succeeded.single().message)
            assertTrue(report.failed.single().message.isNotBlank())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun `批量导出备份同一批里没有重名文件`() = runBlocking<Unit> {
        val root = tempDir()
        try {
            val a = makeInstance(root, "a")
            val b = makeInstance(root, "b")
            val target = root.child("backup")
            LocalFiles.makeDirs(target)
            val report = InstanceBatchOps.exportBackups(listOf(a, b), target, zh)
            assertEquals(2, report.succeeded.size)
            assertTrue(LocalFiles.exists(target.child("a.zip")))
            assertTrue(LocalFiles.exists(target.child("b.zip")))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

}