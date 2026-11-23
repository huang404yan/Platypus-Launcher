package io.github.huang404yan.platypus.core.instance

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InstanceAllocatorTest {

    private fun tempDir(): File = Files.createTempDirectory("platypus-alloc-test").toFile()

    private fun versionDir(root: File, id: String): File = File(root, "versions/" + id)

    private fun writeVersion(root: File, id: String): File {
        val dir = versionDir(root, id)
        dir.mkdirs()
        File(dir, id + ".json").writeText("{\"id\":\"" + id + "\"}", Charsets.UTF_8)
        return dir
    }

    @Test
    fun freeSlotUsesItAsIs() {
        val root = tempDir()
        try {
            val allocation = InstanceAllocator.allocate(root, "1.21.4", keepExisting = true)
            assertEquals("1.21.4", allocation.versionId)
            assertEquals(versionDir(root, "1.21.4").absolutePath, allocation.dir.absolutePath)
            assertNull(allocation.copyIndex)
            assertFalse(allocation.copied)
            // 什么都没复制出来
            assertFalse(versionDir(root, "1.21.4_2").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun existingIsCopiedToFreshId() {
        val root = tempDir()
        try {
            writeVersion(root, "1.21.4")
            val allocation = InstanceAllocator.allocate(root, "1.21.4", keepExisting = true)
            assertEquals("1.21.4_2", allocation.versionId)
            assertEquals(2, allocation.copyIndex)
            assertTrue(allocation.copied)
            assertEquals(versionDir(root, "1.21.4_2").absolutePath, allocation.dir.absolutePath)
            assertTrue(File(allocation.dir, "1.21.4_2.json").isFile)
            // 老的那份原封不动
            assertTrue(File(versionDir(root, "1.21.4"), "1.21.4.json").isFile)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun keepExistingFalseNeverCopies() {
        val root = tempDir()
        try {
            writeVersion(root, "1.21.4")
            val allocation = InstanceAllocator.allocate(root, "1.21.4", keepExisting = false)
            assertEquals("1.21.4", allocation.versionId)
            assertFalse(allocation.copied)
            assertFalse(versionDir(root, "1.21.4_2").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun dirWrittenDuringInstallIsNotPreexisting() {
        val root = tempDir()
        try {
            // 模拟安装：动手前磁盘上没有，装的过程把 json 写出来了
            val before = InstanceAllocator.versionIdsOnDisk(root)
            assertFalse("1.21.4" in before)
            writeVersion(root, "1.21.4")
            val allocation = InstanceAllocator.allocate(
                root,
                "1.21.4",
                keepExisting = true,
                existedBefore = false,
            )
            // 不复制，否则每装一次都白多一份
            assertEquals("1.21.4", allocation.versionId)
            assertFalse(allocation.copied)
            assertFalse(versionDir(root, "1.21.4_2").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun snapshotSaysPresentButDiskEmpty() {
        val root = tempDir()
        try {
            val allocation = InstanceAllocator.allocate(
                root,
                "1.21.4",
                keepExisting = true,
                existedBefore = true,
            )
            assertEquals("1.21.4", allocation.versionId)
            assertFalse(allocation.copied)
            assertFalse(versionDir(root, "1.21.4_2").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun dirWithoutVersionJsonIsNotCopied() {
        val root = tempDir()
        try {
            versionDir(root, "1.21.4").mkdirs()
            val allocation = InstanceAllocator.allocate(root, "1.21.4", keepExisting = true)
            assertEquals("1.21.4", allocation.versionId)
            assertFalse(allocation.copied)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun snapshotOnlyCountsVersionDirs() {
        val root = tempDir()
        try {
            writeVersion(root, "1.21.4")
            writeVersion(root, "1.20.1-fabric-0.16.14")
            File(root, "versions/loose-file.txt").writeText("x", Charsets.UTF_8)
            assertEquals(
                setOf("1.21.4", "1.20.1-fabric-0.16.14"),
                InstanceAllocator.versionIdsOnDisk(root),
            )
            // 根目录都还没有时是空集合，不是崩
            val empty = tempDir()
            try {
                assertTrue(InstanceAllocator.versionIdsOnDisk(empty).isEmpty())
            } finally {
                empty.deleteRecursively()
            }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun versionDirMatchesLayout() {
        val root = tempDir()
        try {
            assertEquals(
                File(root, InstanceLayouts.VERSIONS_DIR_NAME + "/1.21.4").absolutePath,
                InstanceAllocator.versionDir(root, "1.21.4").absolutePath,
            )
        } finally {
            root.deleteRecursively()
        }
    }
}
