package io.github.huang404yan.platypus.core.engine.search

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.engine.instance.Instance
import io.github.huang404yan.platypus.core.engine.instance.instanceKey
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ModIndexTest {

    private val root: File = Files.createTempDirectory("platypus-modindex").toFile()

    @AfterTest
    fun cleanup() {
        root.deleteRecursively()
    }

    private fun instance(id: String = "a", dir: File = File(root, "versions/a")) = Instance(
        id = id,
        name = id,
        gameVersion = "1.20.1",
        directory = dir.absolutePath,
    )

    private fun touch(relative: String) {
        val file = File(root, relative)
        file.parentFile.mkdirs()
        file.writeBytes(byteArrayOf(1, 2, 3))
    }

    @Test
    fun missingModsDirectoryIsAnEmptyList() {
        assertTrue(ModIndex.of(instance()).isEmpty())
    }

    @Test
    fun jarsAreListed() {
        touch("versions/a/mods/sodium-fabric-0.5.13.jar")
        touch("versions/a/mods/lithium-0.11.jar")
        val listed = ModIndex.of(instance())
        assertEquals(listOf("lithium-0.11.jar", "sodium-fabric-0.5.13.jar"), listed.map { it.fileName })
        assertTrue(listed.all { it.enabled })
    }

    @Test
    fun disabledJarsAreListedButMarked() {
        touch("versions/a/mods/sodium.jar.disabled")
        touch("versions/a/mods/lithium.jar.bak")
        val listed = ModIndex.of(instance())
        assertEquals(2, listed.size)
        assertTrue(listed.none { it.enabled }, "停用的两个都不该算启用")
    }

    @Test
    fun otherFilesAreNotListed() {
        touch("versions/a/mods/说明.txt")
        touch("versions/a/mods/sodium.jar")
        assertEquals(listOf("sodium.jar"), ModIndex.of(instance()).map { it.fileName })
    }

    @Test
    fun titlesFallBackToTheFileName() {
        touch("versions/a/mods/sodium-fabric-0.5.13.jar")
        assertEquals("sodium-fabric-0.5.13.jar", ModIndex.of(instance())[0].title)
    }

    @Test
    fun snapshotIsKeyedByInstanceKeyAndScansEachDirectoryOnce() {
        touch("versions/a/mods/sodium.jar")
        touch("versions/b/mods/lithium.jar")
        val a = instance("a")
        val b = instance("b", File(root, "versions/b"))
        val snapshot = ModIndex.snapshot(listOf(a, b))
        assertEquals(2, snapshot.size)
        assertEquals(listOf("sodium.jar"), snapshot[instanceKey(a)]?.map { it.fileName })
        assertEquals(listOf("lithium.jar"), snapshot[instanceKey(b)]?.map { it.fileName })
    }

    @Test
    fun duplicateInstancesAreScannedOnce() {
        touch("versions/a/mods/sodium.jar")
        val a = instance("a")
        val snapshot = ModIndex.snapshot(listOf(a, a))
        assertEquals(1, snapshot.size)
    }

    @Test
    fun nonIsolatedInstanceLooksInTheGameRoot() {
        // 不隔离的实例 --gameDir 指回游戏根目录，模组也在那一层
        touch("mods/sodium.jar")
        val shared = Instance(
            id = "shared",
            name = "shared",
            gameVersion = "1.20.1",
            directory = File(root, "versions/shared").absolutePath,
            isolated = false,
        )
        assertEquals(listOf("sodium.jar"), ModIndex.of(shared).map { it.fileName })
    }

    @Test
    fun emptyModsDirectoryIsAnEmptyListNotAnError() {
        File(root, "versions/a/mods").mkdirs()
        assertTrue(ModIndex.of(instance()).isEmpty())
    }
}
