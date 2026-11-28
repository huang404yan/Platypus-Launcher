package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InstanceDuplicatorTest {

    private fun tempDir(): FsPath = Files.createTempDirectory("platypus-dup-test").toFile().toFsPath()

    private fun versionDir(root: FsPath, id: String): FsPath = root.child("versions").child(id)

    private fun writeVersion(root: FsPath, id: String, json: String): FsPath {
        val dir = versionDir(root, id)
        LocalFiles.makeDirs(dir)
        LocalFiles.writeText(dir.child(id + ".json"), json)
        return dir
    }

    @Test
    fun nextFreeIdKeepsBaseWhenFree() {
        val root = tempDir()
        try {
            assertEquals("1.20.1-fabric-0.16.14", InstanceDuplicator.nextFreeId(root, "1.20.1-fabric-0.16.14"))
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun nextFreeIdWalksUpFromTwo() {
        val root = tempDir()
        try {
            LocalFiles.makeDirs(versionDir(root, "1.20.1-forge-47.4.28"))
            assertEquals("1.20.1-forge-47.4.28_2", InstanceDuplicator.nextFreeId(root, "1.20.1-forge-47.4.28"))

            LocalFiles.makeDirs(versionDir(root, "1.20.1-forge-47.4.28_2"))
            assertEquals("1.20.1-forge-47.4.28_3", InstanceDuplicator.nextFreeId(root, "1.20.1-forge-47.4.28"))
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun nextFreeIdDoesNotStackSuffixes() {
        val root = tempDir()
        try {
            LocalFiles.makeDirs(versionDir(root, "1.21.4"))
            LocalFiles.makeDirs(versionDir(root, "1.21.4_2"))
            // 已经是 _2 形态时不该产出 _2_2
            assertEquals("1.21.4_3", InstanceDuplicator.nextFreeId(root, "1.21.4_2"))
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun suffixHelpersMatchOnlyTrailingNumber() {
        assertEquals("1.20.1-forge-47.4.28", InstanceDuplicator.stripCopySuffix("1.20.1-forge-47.4.28_2"))
        assertEquals("1.20.1-forge-47.4.28", InstanceDuplicator.stripCopySuffix("1.20.1-forge-47.4.28"))
        assertTrue(InstanceDuplicator.hasCopySuffix("neoforge-20.4.237_3"))
        assertFalse(InstanceDuplicator.hasCopySuffix("neoforge-20.4.237"))
        assertEquals(3, InstanceDuplicator.copyIndex("neoforge-20.4.237_3"))
        assertNull(InstanceDuplicator.copyIndex("neoforge-20.4.237"))
    }

    @Test
    fun canDuplicateNeedsVersionJson() {
        val root = tempDir()
        try {
            val dir = versionDir(root, "1.21.4")
            LocalFiles.makeDirs(dir)
            assertFalse(InstanceDuplicator.canDuplicate(root, "1.21.4"))
            LocalFiles.writeText(dir.child("1.21.4.json"), """{"id":"1.21.4"}""")
            assertTrue(InstanceDuplicator.canDuplicate(root, "1.21.4"))
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun duplicateCopiesOnlyVersionShell() {
        val root = tempDir()
        try {
            val sourceId = "1.20.1-fabric-0.16.14"
            val targetId = "1.20.1-fabric-0.16.14_2"
            val source = writeVersion(
                root,
                sourceId,
                """{"id":"$sourceId","inheritsFrom":"1.20.1","mainClass":"net.fabricmc.loader.impl.launch.knot.KnotClient"}""",
            )
            LocalFiles.writeBytes(source.child(sourceId + ".jar"), ByteArray(2048) { 7 })
            LocalFiles.writeText(source.child("options.txt"), "lang:zh_cn\n")
            LocalFiles.writeText(source.child(sourceId + "-install.log"), "noise")
            InstallMark.mark(source)
            LocalFiles.makeDirs(source.child("mods"))
            LocalFiles.writeBytes(source.child("mods/example.jar"), ByteArray(16))
            LocalFiles.makeDirs(source.child("saves/world/level.dat"))

            val target = InstanceDuplicator.duplicate(root, sourceId, targetId)

            assertEquals(versionDir(root, targetId).text, target.text)
            // 版本壳跟着改名
            val json = target.child(targetId + ".json")
            val jar = target.child(targetId + ".jar")
            assertTrue(LocalFiles.isFile(json))
            assertTrue(LocalFiles.isFile(jar))
            assertEquals(2048L, LocalFiles.sizeOrZero(jar))
            // json 里的 id 被改写，inheritsFrom 等其余字段原样保留
            val text = (LocalFiles.readText(json) as? Outcome.Ok)?.value.orEmpty()
            assertTrue(text.contains(""""id":"$targetId""""))
            assertTrue(text.contains(""""inheritsFrom":"1.20.1""""))
            assertTrue(text.contains("KnotClient"))
            // 旧的 <源 id>.json/.jar 不该出现在新目录里
            assertFalse(LocalFiles.isFile(target.child(sourceId + ".json")))
            assertFalse(LocalFiles.isFile(target.child(sourceId + ".jar")))
            // 其它顶层文件原样带走
            assertTrue(LocalFiles.isFile(target.child("options.txt")))
            // 日志与「正在装」标记不属于版本壳
            assertFalse(LocalFiles.isFile(target.child(sourceId + "-install.log")))
            assertFalse(LocalFiles.isFile(target.child(InstallMark.FILE_NAME)))
            // 实例数据（mods / saves）一个都不带
            assertFalse(LocalFiles.isDirectory(target.child("mods")))
            assertFalse(LocalFiles.isDirectory(target.child("saves")))
            // 源目录原封不动
            assertTrue(LocalFiles.isFile(source.child(sourceId + ".json")))
            assertTrue(LocalFiles.isFile(source.child("mods/example.jar")))
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun duplicateRefusesOccupiedTarget() {
        val root = tempDir()
        try {
            writeVersion(root, "1.21.4", """{"id":"1.21.4"}""")
            LocalFiles.makeDirs(versionDir(root, "1.21.4_2"))
            assertFailsWith<IllegalStateException> {
                InstanceDuplicator.duplicate(root, "1.21.4", "1.21.4_2")
            }
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun duplicateRefusesDirWithoutVersionJson() {
        val root = tempDir()
        try {
            LocalFiles.makeDirs(versionDir(root, "1.21.4"))
            assertFailsWith<IllegalStateException> {
                InstanceDuplicator.duplicate(root, "1.21.4", "1.21.4_2")
            }
        } finally {
            LocalFiles.deleteTree(root)
        }
    }
}
