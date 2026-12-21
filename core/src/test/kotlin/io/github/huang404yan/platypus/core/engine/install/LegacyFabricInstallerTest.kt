package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.instance.InstallMark
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.InstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.JsonInstanceRepository
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Legacy Fabric 安装器的离线部分：扫已装版本、登记实例、进度换算、步骤文案。

 * 联网那半（拉 loader 列表、拉 profile、下库）不在这里重测 —— 它复用 Fabric 的 HTTP 与下载代码，
 * 为一个新加载器再造一套假服务器换不来多少保障，理由与 [QuiltInstallerTest] 同。
 *
 * 这里最要紧的一条是「别把主线 Fabric 的目录认成自己的」：两边入口类逐字相同，
 * 所以判据只能是目录名。
 */
class LegacyFabricInstallerTest {

    private fun tempDir(): FsPath = Files.createTempDirectory("platypus-legacyfabric-test").toFile().toFsPath()

    /** 造一个已装的版本目录；参数决定它像不像 Legacy Fabric。 */
    private fun versionDir(root: FsPath, id: String, inheritsFrom: String): FsPath {
        val dir = root.child("versions").child(id)
        LocalFiles.makeDirs(dir)
        val json = "{\"id\":\"" + id + "\",\"inheritsFrom\":\"" + inheritsFrom +
            "\",\"mainClass\":\"net.fabricmc.loader.impl.launch.knot.KnotClient\",\"libraries\":[]}"
        LocalFiles.writeText(dir.child(id + ".json"), json)
        return dir
    }

    @Test
    fun `扫得出本启动器自己装的 Legacy Fabric 版本`() = runBlocking {
        val root = tempDir()
        try {
            versionDir(root, "1.12.2-legacyfabric-0.16.14", "1.12.2")
            val found = LegacyFabricInstaller.installedLoaders(root, "1.12.2")
            assertEquals(1, found.size)
            assertEquals("1.12.2-legacyfabric-0.16.14", found.single().versionId)
            assertEquals("0.16.14", found.single().loaderVersion)
        } finally { LocalFiles.deleteTree(root) }
    }

    @Test
    fun `主线 Fabric 的目录不会被认成 Legacy Fabric`() = runBlocking {
        val root = tempDir()
        try {
            // 两份 json 的 mainClass 逐字相同，只有目录名不同 —— 判据必须落在目录名上。
            versionDir(root, "1.12.2-fabric-0.16.14", "1.12.2")
            versionDir(root, "fabric-loader-0.16.14-1.12.2", "1.12.2")
            assertTrue(LegacyFabricInstaller.installedLoaders(root, "1.12.2").isEmpty())
        } finally { LocalFiles.deleteTree(root) }
    }

    @Test
    fun `别的游戏版本不会被算进来`() = runBlocking {
        val root = tempDir()
        try {
            versionDir(root, "1.12.2-legacyfabric-0.16.14", "1.12.2")
            versionDir(root, "1.13.2-legacyfabric-0.16.14", "1.13.2")
            val found = LegacyFabricInstaller.installedLoaders(root, "1.12.2")
            assertEquals(listOf("1.12.2-legacyfabric-0.16.14"), found.map { it.versionId })
        } finally { LocalFiles.deleteTree(root) }
    }

    @Test
    fun `装到一半的目录不算已安装`() = runBlocking {
        val root = tempDir()
        try {
            val dir = versionDir(root, "1.12.2-legacyfabric-0.16.14", "1.12.2")
            InstallMark.mark(dir)
            assertTrue(LegacyFabricInstaller.installedLoaders(root, "1.12.2").isEmpty())
            InstallMark.clear(dir)
            assertEquals(1, LegacyFabricInstaller.installedLoaders(root, "1.12.2").size)
        } finally { LocalFiles.deleteTree(root) }
    }

    @Test
    fun `没有 versions 目录时返回空表而不是抛异常`() {
        val root = tempDir()
        try {
            assertTrue(LegacyFabricInstaller.installedLoaders(root, "1.12.2").isEmpty())
            assertTrue(LegacyFabricInstaller.installedLoaders(root.child("nope"), "1.12.2").isEmpty())
        } finally { LocalFiles.deleteTree(root) }
    }

    @Test
    fun `扫出来的列表按 loader 版本从旧到新`() = runBlocking {
        val root = tempDir()
        try {
            versionDir(root, "1.12.2-legacyfabric-0.16.14", "1.12.2")
            versionDir(root, "1.12.2-legacyfabric-0.9.0", "1.12.2")
            val found = LegacyFabricInstaller.installedLoaders(root, "1.12.2")
            assertEquals(listOf("0.9.0", "0.16.14"), found.map { it.loaderVersion })
        } finally { LocalFiles.deleteTree(root) }
    }

    @Test
    fun `登记实例时 loader 标成 LEGACY_FABRIC、游戏版本仍是原版号`() = runBlocking {
        val root = tempDir()
        try {
            val repo: InstanceRepository = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            val instance = LegacyFabricInstaller.register(
                instances = repo,
                gameRoot = root,
                versionId = "1.12.2-legacyfabric-0.16.14",
                loaderVersion = "0.16.14",
                gameVersion = "1.12.2",
                javaPath = null,
                memoryMb = 2048,
            )
            assertEquals(LoaderKind.LEGACY_FABRIC, instance.loader)
            assertEquals("0.16.14", instance.loaderVersion)
            assertEquals("1.12.2", instance.gameVersion)
            assertEquals("Legacy Fabric 0.16.14 / 1.12.2", instance.name)
            assertEquals(root.child("versions/1.12.2-legacyfabric-0.16.14").text, instance.directory)
            assertTrue(instance.registered)
            assertEquals(1, repo.list().size)
        } finally { LocalFiles.deleteTree(root) }
    }

    @Test
    fun `登记时给了实例名就用给的`() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            val instance = LegacyFabricInstaller.register(
                instances = repo,
                gameRoot = root,
                versionId = "1.12.2-legacyfabric-0.16.14",
                loaderVersion = "0.16.14",
                gameVersion = "1.12.2",
                javaPath = "C:/java/bin/java.exe",
                memoryMb = 4096,
                instanceName = "我的老版本存档",
            )
            assertEquals("我的老版本存档", instance.name)
            assertEquals("C:/java/bin/java.exe", instance.javaPath)
            assertEquals(4096, instance.memoryMb)
        } finally { LocalFiles.deleteTree(root) }
    }

    @Test
    fun `内存会被夹到允许范围里`() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            val instance = LegacyFabricInstaller.register(
                instances = repo,
                gameRoot = root,
                versionId = "1.12.2-legacyfabric-0.16.14",
                loaderVersion = "0.16.14",
                gameVersion = "1.12.2",
                javaPath = null,
                memoryMb = 1,
            )
            assertEquals(Instance.clampMemoryMb(1), instance.memoryMb)
        } finally { LocalFiles.deleteTree(root) }
    }

    @Test
    fun `进度换算在总数为零时不炸也不乱跳`() {
        assertEquals(0f, LegacyFabricProgress(LegacyFabricStep.LIBRARIES).fraction)
        assertEquals(0.5f, LegacyFabricProgress(LegacyFabricStep.LIBRARIES, done = 50, total = 100).fraction)
        assertEquals(1f, LegacyFabricProgress(LegacyFabricStep.LIBRARIES, done = 120, total = 100).fraction)
    }

    @Test
    fun `每个步骤都有中文名与下一步建议`() {
        LegacyFabricStep.entries.forEach {
            assertTrue(it.labelOf().isNotBlank(), it.name + " 没有中文名")
            assertTrue(it.hintOf().isNotBlank(), it.name + " 没有下一步建议")
        }
    }

    @Test
    fun `安装在 profile 阶段失败时带出步骤、原因与下一步建议`() = runBlocking {
        val root = tempDir()
        try {
            val failed = LegacyFabricInstaller.install(
                gameRoot = root,
                vanillaVersion = "1.12.2",
                loaderVersion = "0.16.14",
                onProgress = { progress ->
                    if (progress.step == LegacyFabricStep.PROFILE) {
                        throw IllegalStateException("模拟进度回调失败")
                    }
                },
            )
            assertTrue(failed is Outcome.Failed)
            assertEquals(LegacyFabricStep.PROFILE.name, failed.reason.stage)
            assertEquals("模拟进度回调失败", failed.reason.message)
            assertEquals(LegacyFabricStep.PROFILE.hintOf(), failed.reason.hint)
            assertTrue(failed.reason.cause is IllegalStateException)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }
}
