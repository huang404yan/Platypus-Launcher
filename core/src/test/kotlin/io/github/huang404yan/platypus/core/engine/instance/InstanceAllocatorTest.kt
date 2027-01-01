package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import java.nio.file.Files
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InstanceAllocatorTest {

    private fun tempDir(): FsPath = Files.createTempDirectory("platypus-alloc-test").toFile().toFsPath()

    private fun versionDir(root: FsPath, id: String): FsPath = root.child("versions").child(id)

    private fun writeVersion(root: FsPath, id: String): FsPath {
        val dir = versionDir(root, id)
        LocalFiles.makeDirs(dir)
        LocalFiles.writeText(dir.child(id + ".json"), "{\"id\":\"" + id + "\"}")
        return dir
    }

    @Test
    fun freeSlotUsesItAsIs() {
        val root = tempDir()
        try {
            val allocation = InstanceAllocator.allocate(root, "1.21.4", keepExisting = true)
            assertEquals("1.21.4", allocation.versionId)
            assertEquals(versionDir(root, "1.21.4").text, allocation.dir.text)
            assertNull(allocation.copyIndex)
            assertFalse(allocation.copied)
            // 什么都没复制出来
            assertFalse(versionDir(root, "1.21.4_2").let { LocalFiles.isDirectory(it) })
        } finally {
            LocalFiles.deleteTree(root)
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
            assertEquals(versionDir(root, "1.21.4_2").text, allocation.dir.text)
            assertTrue(LocalFiles.isFile(allocation.dir.child("1.21.4_2.json")))
            // 老的那份原封不动
            assertTrue(LocalFiles.isFile(versionDir(root, "1.21.4").child("1.21.4.json")))
        } finally {
            LocalFiles.deleteTree(root)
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
            assertFalse(versionDir(root, "1.21.4_2").let { LocalFiles.isDirectory(it) })
        } finally {
            LocalFiles.deleteTree(root)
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
            assertFalse(versionDir(root, "1.21.4_2").let { LocalFiles.isDirectory(it) })
        } finally {
            LocalFiles.deleteTree(root)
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
            assertFalse(versionDir(root, "1.21.4_2").let { LocalFiles.isDirectory(it) })
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun dirWithoutVersionJsonIsNotCopied() {
        val root = tempDir()
        try {
            LocalFiles.makeDirs(versionDir(root, "1.21.4"))
            val allocation = InstanceAllocator.allocate(root, "1.21.4", keepExisting = true)
            assertEquals("1.21.4", allocation.versionId)
            assertFalse(allocation.copied)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun snapshotOnlyCountsVersionDirs() {
        val root = tempDir()
        try {
            writeVersion(root, "1.21.4")
            writeVersion(root, "1.20.1-fabric-0.16.14")
            LocalFiles.writeText(root.child("versions/loose-file.txt"), "x")
            assertEquals(
                setOf("1.21.4", "1.20.1-fabric-0.16.14"),
                InstanceAllocator.versionIdsOnDisk(root),
            )
            // 根目录都还没有时是空集合，不是崩
            val empty = tempDir()
            try {
                assertTrue(InstanceAllocator.versionIdsOnDisk(empty).isEmpty())
            } finally {
                LocalFiles.deleteTree(empty)
            }
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun versionDirMatchesLayout() {
        val root = tempDir()
        try {
            assertEquals(
                root.child(InstanceLayouts.VERSIONS_DIR_NAME + "/1.21.4").text,
                InstanceAllocator.versionDir(root, "1.21.4").text,
            )
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun concurrentAllocatePicksDistinctCopyIds() {
        val root = tempDir()
        val threads = 8
        val pool = Executors.newFixedThreadPool(threads)
        try {
            writeVersion(root, "1.21.4")
            val start = CountDownLatch(1)
            val done = CountDownLatch(threads)
            val results = Collections.synchronizedList(mutableListOf<Allocation>())
            val errors = Collections.synchronizedList(mutableListOf<Throwable>())
            repeat(threads) {
                pool.execute {
                    try {
                        start.await()
                        results.add(InstanceAllocator.allocate(root, "1.21.4", keepExisting = true))
                    } catch (t: Throwable) {
                        errors.add(t)
                    } finally {
                        done.countDown()
                    }
                }
            }
            start.countDown()
            assertTrue(done.await(30, TimeUnit.SECONDS), "并发分配超时")
            assertTrue(errors.isEmpty(), "并发分配不应报错：$errors")
            val expected = (2..threads + 1).map { "1.21.4_$it" }.toSet()
            assertEquals(expected, results.map { it.versionId }.toSet(), "每个并发任务都应拿到独立的复制目录")
            for (allocation in results) {
                val json = allocation.dir.child(allocation.versionId + ".json")
                assertTrue(LocalFiles.isFile(json), "复制出来的版本 json 缺失：${json.text}")
            }
        } finally {
            pool.shutdownNow()
            LocalFiles.deleteTree(root)
        }
    }
}
