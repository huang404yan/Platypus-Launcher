package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameRootRelocationTest {

    private fun tempDir(): FsPath =
        Files.createTempDirectory("platypus-relocate-test").toFile().toFsPath()

    /** 造一棵像样的游戏目录：versions/ 下两个实例、共享的 libraries/、根上的 options.txt。 */
    private fun makeGameRoot(parent: FsPath): FsPath {
        val root = parent.child("mc")
        LocalFiles.makeDirs(root.child("versions/1.20.1"))
        LocalFiles.makeDirs(root.child("versions/1.20.1-forge"))
        LocalFiles.makeDirs(root.child("libraries/net/minecraft"))
        LocalFiles.makeDirs(root.child("assets").child("indexes"))
        LocalFiles.writeText(root.child("versions/1.20.1/1.20.1.json"), "{}")
        LocalFiles.writeText(root.child("versions/1.20.1/1.20.1.jar"), "jar")
        LocalFiles.writeText(root.child("versions/1.20.1-forge/1.20.1-forge.json"), "{}")
        LocalFiles.writeText(root.child("libraries/net/minecraft/x.jar"), "lib")
        LocalFiles.writeText(root.child("assets/indexes/17.json"), "{}")
        LocalFiles.writeText(root.child("options.txt"), "lang:zh_cn")
        return root
    }

    @Test
    fun planAcceptsAFreshEmptyTarget() {
        val base = tempDir()
        try {
            val root = makeGameRoot(base)
            val plan = GameRootRelocation.plan(root, base.child("newhome"))
            assertTrue(plan.ok, plan.blockers.joinToString("；"))
            assertEquals(6, plan.files)
            assertTrue(plan.bytes > 0)
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun planRejectsTheSameDirectory() {
        val base = tempDir()
        try {
            val root = makeGameRoot(base)
            val plan = GameRootRelocation.plan(root, root)
            assertFalse(plan.ok)
            assertTrue(plan.blockers.any { it.contains("同一个目录") }, plan.blockers.toString())
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun planRejectsTargetInsideSource() {
        val base = tempDir()
        try {
            val root = makeGameRoot(base)
            val plan = GameRootRelocation.plan(root, root.child("moved"))
            assertFalse(plan.ok)
            assertTrue(plan.blockers.any { it.contains("新位置在旧目录里面") }, plan.blockers.toString())
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun planRejectsSourceInsideTarget() {
        val base = tempDir()
        try {
            val root = makeGameRoot(base)
            // 目标取 base，源是 base/mc —— 搬完会在 newhome/mc 里再出现一份 mc。
            val plan = GameRootRelocation.plan(root, base)
            assertFalse(plan.ok)
            assertTrue(plan.blockers.any { it.contains("旧目录在新位置里面") }, plan.blockers.toString())
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun planRejectsANonEmptyTarget() {
        val base = tempDir()
        try {
            val root = makeGameRoot(base)
            val occupied = base.child("occupied")
            LocalFiles.makeDirs(occupied)
            LocalFiles.writeText(occupied.child("someone-elses.txt"), "别覆盖我")
            val plan = GameRootRelocation.plan(root, occupied)
            assertFalse(plan.ok)
            assertTrue(plan.blockers.any { it.contains("不是空目录") }, plan.blockers.toString())
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun planRejectsAMissingSource() {
        val base = tempDir()
        try {
            val plan = GameRootRelocation.plan(base.child("nope"), base.child("newhome"))
            assertFalse(plan.ok)
            assertTrue(plan.blockers.any { it.contains("找不到要搬的目录") }, plan.blockers.toString())
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun relocateCopiesEverythingAndVerifies() {
        val base = tempDir()
        try {
            val root = makeGameRoot(base)
            val target = base.child("newhome")
            val done = GameRootRelocation.relocate(root, target)
            val ok = (done as? Outcome.Ok)?.value ?: error("应该成功：" + done)
            assertTrue(ok.verified)
            assertEquals(6, ok.files)
            assertEquals(0, ok.failures.size)
            // 源目录一个文件都不许少：搬家是加法。
            assertTrue(LocalFiles.isFile(root.child("options.txt")))
            assertTrue(LocalFiles.isFile(target.child("options.txt")))
            assertTrue(LocalFiles.isFile(target.child("versions/1.20.1/1.20.1.jar")))
            assertTrue(GameRootRelocation.verify(root, target))
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun relocateRefusesAndLeavesTheSourceAlone() {
        val base = tempDir()
        try {
            val root = makeGameRoot(base)
            val occupied = base.child("occupied")
            LocalFiles.makeDirs(occupied)
            LocalFiles.writeText(occupied.child("keep.txt"), "原有内容")
            val done = GameRootRelocation.relocate(root, occupied)
            val reason = (done as? Outcome.Failed)?.reason ?: error("应该失败：" + done)
            assertEquals(UiStringsZhCn.relocateStagePlan, reason.stage)
            assertTrue(reason.message.contains("不是空目录"), reason.message)
            // 原有内容没被动，源也没被动了。
            assertEquals("原有内容", (LocalFiles.readText(occupied.child("keep.txt")) as Outcome.Ok).value)
            assertTrue(LocalFiles.isFile(root.child("options.txt")))
        } finally {
            LocalFiles.deleteTree(base)
        }
    }

    @Test
    fun relocatePathRewritesOnlyPathsUnderTheOldRoot() {
        val moved = GameRootRelocation.relocatePathText("D:/mc", "E:/mc", "D:/mc/versions/1.20.1")
        assertEquals("E:/mc/versions/1.20.1", moved)
        // 不在旧根里的原样返回 null —— 它们本来在别的盘，不该被改。
        assertNull(GameRootRelocation.relocatePathText("D:/mc", "E:/mc", "F:/other/versions/1.20.1"))
        // 反斜杠也要认。
        assertEquals("E:/mc/versions/x", GameRootRelocation.relocatePathText("D:\\mc", "E:/mc", "D:\\mc\\versions\\x"))
    }

    @Test
    fun relocatePathIsIdempotentOnTheNewRoot() {
        // 迁移之后再调一次不该把路径越拼越长。
        val once = GameRootRelocation.relocatePathText("D:/mc", "E:/mc", "D:/mc/versions/a")
        assertEquals("E:/mc/versions/a", once)
        assertNull(GameRootRelocation.relocatePathText("D:/mc", "E:/mc", once!!))
    }

    @Test
    fun relocateInstancesOnlyTouchesTheOnesInside() {
        val instances = listOf(
            Instance(id = "a", name = "a", gameVersion = "1.20.1", directory = "D:/mc/versions/a"),
            Instance(id = "b", name = "b", gameVersion = "1.20.1", directory = "F:/other/versions/b"),
        )
        val moved = GameRootRelocation.relocateInstances("D:/mc", "E:/mc", instances)
        assertEquals("E:/mc/versions/a", moved[0].directory)
        assertEquals("F:/other/versions/b", moved[1].directory)
    }

    @Test
    fun mbTextSwitchesToGigabytesAboveOne() {
        assertTrue(GameRootRelocation.mbText(0).contains("0 MB"))
        assertTrue(GameRootRelocation.mbText(512L * 1024 * 1024).contains("MB"))
        assertTrue(GameRootRelocation.mbText(3L * 1024 * 1024 * 1024).contains("GB"))
    }

    @Test
    fun planReportsEnoughFreeSpaceOnARealVolume() {
        val base = tempDir()
        try {
            val root = makeGameRoot(base)
            val plan = GameRootRelocation.plan(root, base.child("newhome"))
            // 临时目录所在盘一般都有空间，读得到就应当是正数。
            assertTrue(plan.targetFreeBytes > 0, "读不到可用空间" + plan.targetFreeBytes)
            assertNotNull(LocalFiles.usableSpaceAt(base))
        } finally {
            LocalFiles.deleteTree(base)
        }
    }
}
