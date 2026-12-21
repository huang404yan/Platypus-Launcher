package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Quilt 安装器的离线部分：登记实例、进度换算、步骤文案与安装失败。
 *
 * 联网那半（拉 loader 列表、拉 profile、下库）没有单测 —— 它和 Fabric 走的是同一批
 * HTTP 与下载代码，为一个新加载器再造一套假服务器换不来多少保障，真实链路在发版前的
 * 无头冒烟里跑。这里只测「不联网也该对」的那几件事。
 */
class QuiltInstallerTest {

    private fun tempDir(): FsPath = Files.createTempDirectory("platypus-quilt-test").toFile().toFsPath()

    @Test
    fun `登记实例时 loader 标成 QUILT、游戏版本仍是原版号`() = runBlocking {
        val root = tempDir()
        try {
            val repo: InstanceRepository = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            val instance = QuiltInstaller.register(
                instances = repo,
                gameRoot = root,
                versionId = "1.20.1-quilt-0.24.0",
                loaderVersion = "0.24.0",
                gameVersion = "1.20.1",
                javaPath = null,
                memoryMb = 2048,
            )
            assertEquals(LoaderKind.QUILT, instance.loader)
            assertEquals("0.24.0", instance.loaderVersion)
            assertEquals("1.20.1", instance.gameVersion)
            assertEquals("Quilt 0.24.0 / 1.20.1", instance.name)
            assertEquals(root.child("versions/1.20.1-quilt-0.24.0").text, instance.directory)
            assertTrue(instance.registered)
            assertEquals(1, repo.list().size)
        } finally { LocalFiles.deleteTree(root) }
    }

    @Test
    fun `登记时给了实例名就用给的`() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            val instance = QuiltInstaller.register(
                instances = repo,
                gameRoot = root,
                versionId = "1.20.1-quilt-0.24.0",
                loaderVersion = "0.24.0",
                gameVersion = "1.20.1",
                javaPath = "C:/java/bin/java.exe",
                memoryMb = 4096,
                instanceName = "我的 Quilt 存档",
            )
            assertEquals("我的 Quilt 存档", instance.name)
            assertEquals("C:/java/bin/java.exe", instance.javaPath)
            assertEquals(4096, instance.memoryMb)
        } finally { LocalFiles.deleteTree(root) }
    }

    @Test
    fun `内存会被夹到允许范围里`() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            val instance = QuiltInstaller.register(
                instances = repo,
                gameRoot = root,
                versionId = "1.20.1-quilt-0.24.0",
                loaderVersion = "0.24.0",
                gameVersion = "1.20.1",
                javaPath = null,
                memoryMb = 1,
            )
            assertEquals(Instance.clampMemoryMb(1), instance.memoryMb)
        } finally { LocalFiles.deleteTree(root) }
    }

    @Test
    fun `进度换算在总数为零时不炸也不乱跳`() {
        assertEquals(0f, QuiltProgress(QuiltStep.LIBRARIES).fraction)
        assertEquals(0.5f, QuiltProgress(QuiltStep.LIBRARIES, done = 50, total = 100).fraction)
        // 进度只会往前走，超过总数也只到 1
        assertEquals(1f, QuiltProgress(QuiltStep.LIBRARIES, done = 120, total = 100).fraction)
    }

    @Test
    fun `每个步骤都有中文名与下一步建议`() {
        QuiltStep.entries.forEach {
            assertTrue(it.labelOf().isNotBlank(), it.name + " 没有中文名")
            assertTrue(it.hintOf().isNotBlank(), it.name + " 没有下一步建议")
        }
    }

    @Test
    fun `安装在 profile 阶段失败时带出步骤、原因与下一步建议`() = runBlocking {
        val root = tempDir()
        try {
            val failed = QuiltInstaller.install(
                gameRoot = root,
                vanillaVersion = "1.20.1",
                loaderVersion = "0.24.0",
                onProgress = { progress ->
                    if (progress.step == QuiltStep.PROFILE) {
                        throw IllegalStateException("模拟进度回调失败")
                    }
                },
            )
            assertTrue(failed is Outcome.Failed)
            assertEquals(QuiltStep.PROFILE.name, failed.reason.stage)
            assertEquals("模拟进度回调失败", failed.reason.message)
            assertEquals(QuiltStep.PROFILE.hintOf(), failed.reason.hint)
            assertTrue(failed.reason.cause is IllegalStateException)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }
}