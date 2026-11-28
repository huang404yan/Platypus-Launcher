package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 导入步骤名与失败原因 stage 的对应关系，以及「预览失败时说清楚了是哪一步」。
 *
 * [ModpackImporter] 失败时把 [ModpackStep.label] 原样写进 FailureReason.stage，
 * 界面再用 [ModpackStep.fromLabel] 反查回那一格去打红勾。这条往返一旦断了，
 * 界面上就会出现「失败了，但不知道卡在哪一步」—— 所以单独钉住。
 */
class ModpackStepTest {

    @Test
    fun 每个步骤名都能反查回它自己() {
        for (step in ModpackStep.entries) {
            assertEquals(step, ModpackStep.fromLabel(step.label), "反查不到：" + step.label)
        }
    }

    @Test
    fun 步骤名互不重复() {
        val labels = ModpackStep.entries.map { it.label }
        assertEquals(labels.size, labels.distinct().size, "有重名步骤：" + labels)
    }

    @Test
    fun 除完成之外的步骤名不与一键安装的撞车() {
        // 两套枚举刻意分开，但如果 label 撞了，界面用 fromLabel 反查就会画出别人的红勾。
        // DONE 两边都叫「完成」是有意的：它只是终点标记，失败永远不会记在它上面。
        val mine = ModpackStep.entries.filter { it != ModpackStep.DONE }.map { it.label }.toSet()
        val theirs = InstallStep.entries.filter { it != InstallStep.DONE }.map { it.label }.toSet()
        val both = mine.intersect(theirs)
        assertEquals(emptySet<String>(), both, "两套步骤名有重复：" + both)
    }

    @Test
    fun 认不出来的步骤名返回空而不是猜一个() {
        // 外层更早的失败（例如参数校验）不属于任何一步，硬猜一格会在界面上打错红勾。
        assertNull(ModpackStep.fromLabel(""))
        assertNull(ModpackStep.fromLabel("STEP_03"))
        assertNull(ModpackStep.fromLabel("解析整合包 "))
    }

    @Test
    fun 文件不存在时说的是解析整合包这一步() = runBlocking {
        val dir = FsPath((System.getProperty("java.io.tmpdir") ?: ".").replace('\\', '/').trimEnd('/') +
            "/platypus-modpack-step-" + System.nanoTime()).also { LocalFiles.makeDirs(it) }
        try {
            val done = ModpackImporter.inspect(dir.child("不存在.zip"))
            assertTrue(done is Outcome.Failed, "文件不存在应当返回失败，实际 " + done)
            val reason = done.reason
            assertEquals(ModpackStep.PARSING.label, reason.stage, "失败该记在「解析整合包」这一步")
            assertTrue(reason.message.isNotBlank(), "失败原因不能是空话")
            // 这一步是用户手误（选错文件），不是网络或磁盘问题，所以不给下一步建议。
            assertNull(reason.hint, "选错文件不需要 hint，别硬编一句")
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }

    @Test
    fun 空文件时也说的是解析整合包这一步() = runBlocking {
        val dir = FsPath((System.getProperty("java.io.tmpdir") ?: ".").replace('\\', '/').trimEnd('/') +
            "/platypus-modpack-step-" + System.nanoTime()).also { LocalFiles.makeDirs(it) }
        try {
            val archive = dir.child("空的.zip")
            LocalFiles.writeText(archive, "")
            val done = ModpackImporter.inspect(archive)
            assertTrue(done is Outcome.Failed, "空文件应当返回失败，实际 " + done)
            val reason = done.reason
            assertEquals(ModpackStep.PARSING.label, reason.stage)
            assertTrue(reason.message.contains("空的"), "要说清楚是文件是空的：" + reason.message)
        } finally {
            LocalFiles.deleteTree(dir)
        }
    }
}