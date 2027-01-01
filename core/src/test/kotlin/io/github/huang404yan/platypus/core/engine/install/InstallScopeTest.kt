package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertTrue

class InstallScopeTest {

    @Test
    fun `failed creator does not delete shared vanilla dir needed by successful loader install`() = runBlocking {
        val root = Files.createTempDirectory("platypus-install-scope-").toFile()
        try {
            val gameDir = root.toFsPath()
            val vanillaDir = gameDir.child("versions").child("26.4.1")
            val loaderDir = gameDir.child("versions").child("26.4.1-forge")
            val first = InstallScope()
            val second = InstallScope()
            // 第一个任务建了原版目录，第二个任务也登记使用它并新建加载器目录。
            first.claimOrUse(vanillaDir)
            LocalFiles.makeDirs(vanillaDir)
            LocalFiles.writeText(vanillaDir.child("26.4.1.json"), "{}")
            second.claimOrUse(vanillaDir)
            second.claimOrUse(loaderDir)
            LocalFiles.makeDirs(loaderDir)
            LocalFiles.writeText(loaderDir.child("26.4.1-forge.json"), "{}")
            // 创建者先失败：原版目录还有第二个任务在用，不能删。
            first.finish(success = false)
            assertTrue(LocalFiles.isDirectory(vanillaDir), "还有活动任务在用的目录不能删")
            // 第二个任务成功但登记的是加载器目录，它用到的原版继承目录也必须保留。
            second.finish(success = true, keepDirs = listOf(loaderDir, vanillaDir))
            assertTrue(LocalFiles.isDirectory(vanillaDir), "成功安装用到的原版继承目录不能被清掉")
            assertTrue(LocalFiles.isFile(vanillaDir.child("26.4.1.json")))
            assertTrue(LocalFiles.isDirectory(loaderDir), "成功安装登记的新建加载器目录应保留")
        } finally {
            root.deleteRecursively()
        }
    }
}
