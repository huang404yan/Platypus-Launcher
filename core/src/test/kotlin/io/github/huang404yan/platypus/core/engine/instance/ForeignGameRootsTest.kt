package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.contract.fs.normalized
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ForeignGameRootsTest {

    private fun tempDir(): FsPath = Files.createTempDirectory("platypus-foreign-root").toFile().toFsPath()

    /** 造一个「像游戏目录」的东西：只要有 versions/ 就算。 */
    private fun makeGameDir(dir: FsPath) {
        LocalFiles.makeDirs(dir)
        LocalFiles.makeDirs(dir.child("versions"))
    }

    @Test
    fun windowsOnlyLooksUnderAppData() {
        val roots = ForeignGameRoots.roots(
            env = mapOf("APPDATA" to "C:/Users/me/AppData/Roaming"),
            home = "C:/Users/me",
            onWindows = true,
            onMac = false,
        )
        assertEquals(3, roots.size)
        assertTrue(roots.all { it.path.text.startsWith("C:/Users/me/AppData/Roaming/") })
        assertEquals(ForeignGameRoots.Source.VANILLA, roots[0].source)
        assertEquals("C:/Users/me/AppData/Roaming/.minecraft", roots[0].path.text)
    }

    @Test
    fun windowsWithoutAppDataReturnsNothing() {
        // 手工拼一个不存在的环境变量比真读机器环境更稳：这台机器上就有 APPDATA。
        val roots = ForeignGameRoots.roots(
            env = emptyMap(),
            home = "C:/Users/me",
            onWindows = true,
            onMac = false,
        )
        assertEquals(emptyList(), roots)
    }

    @Test
    fun linuxUsesHomeAndFlatpakLocation() {
        val roots = ForeignGameRoots.roots(
            env = emptyMap(),
            home = "/home/me",
            onWindows = false,
            onMac = false,
        )
        val texts = roots.map { it.path.text }
        assertEquals("/home/me/.minecraft", texts[0])
        assertTrue(texts.contains("/home/me/.local/share/PrismLauncher/instances"))
        assertTrue(texts.any { it.contains(".var/app/org.prismlauncher.PrismLauncher") })
    }

    @Test
    fun macUsesApplicationSupport() {
        val roots = ForeignGameRoots.roots(
            env = emptyMap(),
            home = "/Users/me",
            onWindows = false,
            onMac = true,
        )
        assertEquals("/Users/me/Library/Application Support/minecraft", roots[0].path.text)
        assertTrue(roots.any { it.path.text.endsWith("Application Support/PrismLauncher/instances") })
    }

    @Test
    fun prismRootIsMarkedAsInstancesRootNotAsAGameDir() {
        val roots = ForeignGameRoots.roots(
            env = mapOf("APPDATA" to "C:/Roaming"),
            home = "C:/Users/me",
            onWindows = true,
            onMac = false,
        )
        val prism = roots.first { it.source == ForeignGameRoots.Source.PRISM }
        assertTrue(prism.instancesRoot)
        val vanilla = roots.first { it.source == ForeignGameRoots.Source.VANILLA }
        assertTrue(!vanilla.instancesRoot)
    }

    @Test
    fun discoverFindsOnlyRealGameDirectories() {
        val home = tempDir()
        makeGameDir(home.child(".minecraft"))
        // Prism 的两条实例：一条新版布局（实例目录下的 minecraft/），一条是空壳。
        val prism = home.child(".local").child("share").child("PrismLauncher").child("instances")
        makeGameDir(prism.child("新版").child("minecraft"))
        LocalFiles.makeDirs(prism.child("空壳"))

        val found = ForeignGameRoots.discover(
            env = emptyMap(),
            home = home.text,
            onWindows = false,
            onMac = false,
        )
        val texts = found.map { it.path.text }
        assertTrue(texts.contains(home.child(".minecraft").text))
        assertTrue(texts.contains(prism.child("新版").child("minecraft").text))
        assertTrue(found.none { it.path.name == "空壳" })
    }

    @Test
    fun discoverDeduplicatesTheSameDirectory() {
        val home = tempDir()
        makeGameDir(home.child(".minecraft"))

        val found = ForeignGameRoots.discover(
            env = emptyMap(),
            home = home.text,
            onWindows = false,
            onMac = false,
        )
        assertEquals(1, found.size)
        assertEquals(ForeignGameRoots.Source.VANILLA, found[0].source)
    }

    @Test
    fun nothingInstalledIsAnEmptyListNotAnError() {
        val home = tempDir()
        val found = ForeignGameRoots.discover(
            env = emptyMap(),
            home = home.text,
            onWindows = false,
            onMac = false,
        )
        assertEquals(emptyList(), found)
    }

    @Test
    fun discoverAtAcceptsSelectedGameRootAndMinecraftSubdirectory() {
        val selected = tempDir()
        makeGameDir(selected)
        val direct = ForeignGameRoots.discoverAt(selected)
        assertEquals(listOf(selected.normalized().text), direct.map { it.path.normalized().text })
        assertEquals(ForeignGameRoots.Source.SELECTED, direct.single().source)

        val parent = tempDir()
        makeGameDir(parent.child(".minecraft"))
        val found = ForeignGameRoots.discoverAt(parent)
        assertEquals(listOf(parent.child(".minecraft").normalized().text), found.map { it.path.normalized().text })
        assertEquals(ForeignGameRoots.Source.SELECTED, found.single().source)
    }

    @Test
    fun discoverAtExpandsOnlyInstancesBelowSelection() {
        val selected = tempDir()
        val instances = selected.child("instances")
        makeGameDir(instances.child("pack-a").child("minecraft"))
        makeGameDir(instances.child("pack-b"))
        LocalFiles.makeDirs(instances.child("empty"))
        // 无关的任意深目录、以及别的更深实例都不能被递归找出。
        makeGameDir(selected.child("unrelated").child("nested"))
        val found = ForeignGameRoots.discoverAt(selected)
        assertEquals(
            setOf(
                instances.child("pack-a").child("minecraft").normalized().text,
                instances.child("pack-b").normalized().text,
            ),
            found.map { it.path.normalized().text }.toSet(),
        )
        assertEquals(2, found.size)
        assertTrue(found.all { it.source == ForeignGameRoots.Source.SELECTED })
        assertEquals(
            setOf(instances.child("pack-a").child("minecraft").normalized().text, instances.child("pack-b").normalized().text),
            ForeignGameRoots.discoverAt(instances).map { it.path.normalized().text }.toSet(),
        )
    }

    @Test
    fun discoverAtRejectsUnrelatedOrEmptySelection() {
        val empty = tempDir()
        assertEquals(emptyList(), ForeignGameRoots.discoverAt(empty))
        LocalFiles.makeDirs(empty.child("unrelated").child("nested")
            .child("versions"))
        assertEquals(emptyList(), ForeignGameRoots.discoverAt(empty))
    }
}
