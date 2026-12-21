package io.github.huang404yan.platypus.ui

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsEnUs
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InstalledLoadersTest {
    private fun found(vararg versions: String) = InstalledLoaderState.Found(
        versions.mapIndexed { index, version -> InstalledLoaderEntry(version, "id-$index") },
    )

    @Test
    fun idleShowsNoInstalledHint() {
        assertNull(installedLoaderNote(InstalledLoaderState.Idle, "Fabric", UiStringsZhCn))
        assertNull(installedLoaderNote(InstalledLoaderState.Idle, "Fabric", UiStringsEnUs))
    }

    @Test
    fun loadingAndEmptyAreDifferentStates() {
        val loading = installedLoaderNote(InstalledLoaderState.Loading, "Forge", UiStringsZhCn)
        val empty = installedLoaderNote(found(), "Forge", UiStringsZhCn)
        assertEquals("正在检查已安装的 Forge…", loading)
        assertEquals("当前游戏目录中没有已安装的 Forge（此游戏版本）", empty)
        assertNotEquals(loading, empty)
    }

    @Test
    fun foundDeduplicatesVersionIdsAndListsAtMostThree() {
        val note = installedLoaderNote(found("0.16.0", "0.17.0", "0.16.0", "0.18.0", "0.19.0"), "Fabric", UiStringsZhCn)
        assertEquals("Fabric 已安装 4 个版本：0.16.0 / 0.17.0 / 0.18.0 等", note)
    }

    @Test
    fun threeVersionsDoNotClaimThereAreMore() {
        val zh = installedLoaderNote(found("0.24.0", "0.25.0", "0.26.0"), "Quilt", UiStringsZhCn)
        val en = installedLoaderNote(found("0.24.0", "0.25.0", "0.26.0"), "Quilt", UiStringsEnUs)
        assertEquals("Quilt 已安装 3 个版本：0.24.0 / 0.25.0 / 0.26.0", zh)
        assertEquals("Quilt: 3 installed versions for this game version — 0.24.0 / 0.25.0 / 0.26.0", en)
    }

    @Test
    fun oneVersionUsesSingularEnglish() {
        val en = assertNotNull(installedLoaderNote(found("47.3.0"), "Forge", UiStringsEnUs))
        assertTrue(en.contains("1 installed version for"), en)
        assertTrue(en.contains("47.3.0"), en)
    }

    @Test
    fun failedKeepsTheReasonAndCannotLookLikeNoInstall() {
        val failed = assertNotNull(installedLoaderNote(InstalledLoaderState.Failed("拒绝访问"), "NeoForge", UiStringsZhCn))
        val empty = assertNotNull(installedLoaderNote(found(), "NeoForge", UiStringsZhCn))
        assertEquals("无法检查已安装的 NeoForge：拒绝访问", failed)
        assertNotEquals(empty, failed)
        assertTrue(empty.contains("没有已安装"), empty)
        assertTrue(failed.contains("无法检查"), failed)
    }

    private fun versionDir(root: FsPath, id: String, mainClass: String, inheritsFrom: String = "1.20.1") {
        val dir = root.child("versions").child(id)
        LocalFiles.makeDirs(dir)
        val json = "{\"id\":\"$id\",\"inheritsFrom\":\"$inheritsFrom\",\"mainClass\":\"$mainClass\",\"libraries\":[]}"
        LocalFiles.writeText(dir.child("$id.json"), json)
    }

    @Test
    fun scannerMapsEveryLoadersOwnVersionField() = runBlocking {
        val root = Files.createTempDirectory("platypus-installed-ui-test").toFile().toFsPath()
        try {
            versionDir(root, "1.20.1-fabric-0.16.14", "net.fabricmc.loader.impl.launch.knot.KnotClient")
            versionDir(root, "1.20.1-forge-47.4.0", "cpw.mods.bootstraplauncher.BootstrapLauncher")
            versionDir(root, "neoforge-21.1.265", "cpw.mods.bootstraplauncher.BootstrapLauncher")
            versionDir(root, "1.20.1-quilt-0.26.0", "org.quiltmc.loader.impl.launch.knot.KnotClient")
            versionDir(root, "1.20.1-legacyfabric-0.16.14", "net.fabricmc.loader.impl.launch.knot.KnotClient")
            val inventory = scanInstalledLoaders(root, "1.20.1")
            assertEquals(InstalledLoaderState.Found(listOf(InstalledLoaderEntry("0.16.14", "1.20.1-fabric-0.16.14"))), inventory.fabric)
            assertEquals(InstalledLoaderState.Found(listOf(InstalledLoaderEntry("47.4.0", "1.20.1-forge-47.4.0"))), inventory.forge)
            assertEquals(InstalledLoaderState.Found(listOf(InstalledLoaderEntry("21.1.265", "neoforge-21.1.265"))), inventory.neoforge)
            assertEquals(InstalledLoaderState.Found(listOf(InstalledLoaderEntry("0.26.0", "1.20.1-quilt-0.26.0"))), inventory.quilt)
            assertEquals(InstalledLoaderState.Found(listOf(InstalledLoaderEntry("0.16.14", "1.20.1-legacyfabric-0.16.14"))), inventory.legacyFabric)
        } finally { LocalFiles.deleteTree(root) }
    }

}
