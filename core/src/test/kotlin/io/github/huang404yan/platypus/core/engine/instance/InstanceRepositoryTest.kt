package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.parent
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch

class InstanceRepositoryTest {

    private fun tempDir(): FsPath = Files.createTempDirectory("platypus-repo-test").toFile().toFsPath()

    private fun instance(
        id: String = "1.20.1",
        name: String = "1.20.1",
        directory: String,
        memoryMb: Int = 2048,
        loader: LoaderKind = LoaderKind.VANILLA,
        lastPlayedAt: Long = 0L,
        pinned: Boolean = false,
    ) = Instance(
        id = id,
        name = name,
        gameVersion = "1.20.1",
        directory = directory,
        memoryMb = memoryMb,
        loader = loader,
        lastPlayedAt = lastPlayedAt,
        pinned = pinned,
    )

    @Test
    fun saveThenListRoundTrips() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            repo.save(instance(directory = root.child("versions/1.20.1").text, memoryMb = 4096))

            val all = repo.list()
            assertEquals(1, all.size)
            assertEquals(4096, all.first().memoryMb)
            // 落盘的一定是「已登记」，否则重启后会被当成外部实例
            assertTrue(all.first().registered)
            assertTrue(all.first().createdAt > 0)

            val found = repo.find("1.20.1")
            assertEquals("1.20.1", found?.id)
            assertNull(repo.find("1.21.4"))
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun savingSameIdUpdatesInsteadOfDuplicating() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            val dir = root.child("versions/1.20.1").text
            repo.save(instance(directory = dir, memoryMb = 2048))
            repo.save(instance(name = "我的世界", directory = dir, memoryMb = 8192))

            val all = repo.list()
            assertEquals(1, all.size)
            assertEquals(8192, all.first().memoryMb)
            assertEquals("我的世界", all.first().name)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun clampsMemoryToLegalRange() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            repo.save(instance(id = "low", directory = root.child("versions/low").text, memoryMb = 64))
            repo.save(instance(id = "high", directory = root.child("versions/high").text, memoryMb = 1_000_000))

            assertEquals(Instance.MIN_MEMORY_MB, repo.find("low")?.memoryMb)
            assertEquals(Instance.MAX_MEMORY_MB, repo.find("high")?.memoryMb)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun removeDropsOnlyGivenId() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            repo.save(instance(id = "a", directory = root.child("versions/a").text))
            repo.save(instance(id = "b", directory = root.child("versions/b").text))
            repo.remove("a")
            assertEquals(listOf("b"), repo.list().map { it.id })
            // 删不存在的 id 不抛也不改文件
            repo.remove("nope")
            assertEquals(listOf("b"), repo.list().map { it.id })
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun corruptIndexReadsAsEmptyInsteadOfThrowing() = runBlocking {
        val root = tempDir()
        try {
            val file = JsonInstanceRepository.defaultIndexFile(root)
            LocalFiles.makeDirs(file.parent ?: root)
            LocalFiles.writeText(file, "{ this is not json")
            val repo = JsonInstanceRepository(file)
            assertTrue(repo.list().isEmpty())
            // 坏文件不影响后续写入：save 之后能正常读回
            repo.save(instance(directory = root.child("versions/1.20.1").text))
            assertEquals(1, repo.list().size)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun saveReportsIndexWriteFailure() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            LocalFiles.writeText(root.child("platypus"), "not a directory")
            assertFailsWith<IllegalStateException> {
                repo.save(instance(directory = root.child("versions/1.20.1").text))
            }
            assertTrue(repo.list().isEmpty())
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun mergesRegisteredAndScannedWithoutDuplicates() {
        val dir = "C:/mc/versions/1.20.1"
        val registered = listOf(instance(id = "1.20.1", name = "托管", directory = dir, memoryMb = 8192))
        val scanned = listOf(
            instance(id = "1.20.1", name = "1.20.1", directory = dir),
            instance(id = "1.16.5", name = "1.16.5", directory = "C:/mc/versions/1.16.5"),
        )

        val merged = mergeInstances(registered, scanned)
        assertEquals(2, merged.size)
        val hosted = merged.first { it.id == "1.20.1" }
        // 登记的优先：用户改过的内存与名字不能被扫描结果盖掉
        assertEquals(8192, hosted.memoryMb)
        assertEquals("托管", hosted.name)
        assertTrue(hosted.registered)
        val external = merged.first { it.id == "1.16.5" }
        assertTrue(!external.registered)
        // 登记的排在前面
        assertTrue(merged.first().registered)
    }

    @Test
    fun foldsRegisteredVanillaThatLoadersInherit() {
        // 先单独下过 1.20.1 并登记，后来又补装 fabric，于是两条都被登记过。
        // 磁盘上 1.20.1 必须留着（fabric 那份 inheritsFrom 指着它），但列表里只该有 fabric。
        val vanillaDir = "C:/mc/versions/1.20.1"
        val fabricDir = "C:/mc/versions/1.20.1-fabric-0.16.9"
        val registered = listOf(
            instance(id = "1.20.1", name = "1.20.1", directory = vanillaDir),
            instance(id = "1.20.1-fabric-0.16.9", name = "fabric", directory = fabricDir, loader = LoaderKind.FABRIC),
        )

        val merged = mergeInstances(registered, emptyList(), listOf("1.20.1"))
        assertEquals(1, merged.size)
        assertEquals("1.20.1-fabric-0.16.9", merged.first().id)
        assertTrue(merged.first().registered)
    }

    @Test
    fun keepsRegisteredVanillaWhenNothingInheritsIt() {
        // 没传 libraryVersions 时行为与从前一致：登记的原版照常列出。
        val dir = "C:/mc/versions/1.20.1"
        val registered = listOf(instance(id = "1.20.1", name = "1.20.1", directory = dir))
        val merged = mergeInstances(registered, emptyList(), emptyList())
        assertEquals(1, merged.size)
        assertEquals("1.20.1", merged.first().id)
    }

    @Test
    fun sortsByLastPlayedWithinRegisteredGroup() {
        // 登记的几条里，最近玩过的排在前面；从没启动过（0）的一律排在有记录之后，
        // 不能因为 0 比时间戳小就当成「很久以前」翻到最后 —— 那就成了按名字排。
        val registered = listOf(
            instance(id = "old", name = "Old", directory = "C:/mc/versions/old", lastPlayedAt = 1_000L),
            instance(id = "never", name = "Never", directory = "C:/mc/versions/never"),
            instance(id = "recent", name = "Recent", directory = "C:/mc/versions/recent", lastPlayedAt = 9_000L),
        )
        val merged = mergeInstances(registered, emptyList())
        assertEquals(listOf("recent", "old", "never"), merged.map { it.id })
    }

    @Test
    fun scannedInstancesStayBehindRegisteredEvenIfRecentlyPlayed() {
        // 「登记的在前」是旧行为，不能被 lastPlayedAt 顶掉：别的启动器装的版本
        // 就算刚玩过，也不该插到用户自己建的实例中间。
        val registered = listOf(
            instance(id = "mine", name = "Mine", directory = "C:/mc/versions/mine"),
        )
        val scanned = listOf(
            instance(
                id = "theirs",
                name = "Theirs",
                directory = "C:/mc/versions/theirs",
                lastPlayedAt = 9_000_000L,
            ),
        )
        val merged = mergeInstances(registered, scanned)
        assertEquals(listOf("mine", "theirs"), merged.map { it.id })
    }

    @Test
    fun savesAndReloadsLastPlayed() = runBlocking {
        // 字段要能落盘再读回：漏了序列化的话重启之后排序会整体退回按名字。
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            repo.save(instance(directory = root.child("versions/1.20.1").text, lastPlayedAt = 12_345L))
            assertEquals(12_345L, repo.find("1.20.1")?.lastPlayedAt)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun doesNotFoldRegisteredLoaderVersion() {
        // 被折叠的只能是纯原版那条：加载器版本即便 id 撞进 libraryVersions 也不能挡。
        val dir = "C:/mc/versions/1.20.1-forge-47.4.0"
        val registered = listOf(
            instance(id = "1.20.1-forge-47.4.0", name = "forge", directory = dir, loader = LoaderKind.FORGE),
        )
        val merged = mergeInstances(registered, emptyList(), listOf("1.20.1-forge-47.4.0"))
        assertEquals(1, merged.size)
    }

    @Test
    fun pinnedSortsBeforeEverythingElse() {
        // 置顶压过「登记的在前」和「最近玩过的在前」两条：用户手动钉上去就是
        // 「不管别的规则，这条我要一直看得到」。
        val registered = listOf(
            instance(id = "recent", name = "Recent", directory = "C:/mc/versions/recent", lastPlayedAt = 9_000L),
            instance(id = "pinned", name = "Zz", directory = "C:/mc/versions/pinned", pinned = true),
            instance(id = "old", name = "Old", directory = "C:/mc/versions/old", lastPlayedAt = 1_000L),
        )
        val scanned = listOf(
            instance(id = "ext", name = "Ext", directory = "C:/mc/versions/ext", pinned = true),
        )
        val merged = mergeInstances(registered, scanned)
        // 两条置顶都在最前，组内仍按「登记的在前」分开；其余照旧按上次玩倒序。
        assertEquals(listOf("pinned", "ext", "recent", "old"), merged.map { it.id })
    }

    @Test
    fun savesAndReloadsPinned() = runBlocking {
        // 与 lastPlayedAt 同理：字段漏了序列化的话，重启之后收藏会整体消失。
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            repo.save(instance(directory = root.child("versions/1.20.1").text, pinned = true))
            assertTrue(repo.find("1.20.1")!!.pinned)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun sameIdDifferentDirectoriesAreBothRegistered() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            val first = root.child("one/versions/shared").text
            val second = root.child("two/versions/shared").text
            repo.save(instance(id = "shared", name = "第一份", directory = first, memoryMb = 2048))
            repo.save(instance(id = "shared", name = "第二份", directory = second, memoryMb = 4096))

            val saved = repo.list()
            assertEquals(2, saved.size)
            assertEquals(setOf(first, second), saved.map { it.directory }.toSet())
            assertEquals(setOf("第一份", "第二份"), saved.map { it.name }.toSet())
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun sameDirectoryWrittenDifferentlyUpdatesOriginalRegistration() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            val dir = root.child("versions/shared").text
            repo.save(instance(id = "shared", directory = dir, memoryMb = 2048))
            repo.save(instance(id = "renamed", name = "改名", directory = dir.replace('\\', '/').uppercase(), memoryMb = 4096))

            val saved = repo.list()
            assertEquals(1, saved.size)
            assertEquals("renamed", saved.single().id)
            assertEquals("改名", saved.single().name)
            assertEquals(4096, saved.single().memoryMb)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun removingByDirectoryLeavesSameIdInOtherDirectory() = runBlocking {
        val root = tempDir()
        try {
            val repo = JsonInstanceRepository(JsonInstanceRepository.defaultIndexFile(root))
            val first = root.child("one/versions/shared").text
            val second = root.child("two/versions/shared").text
            repo.save(instance(id = "shared", name = "第一份", directory = first))
            repo.save(instance(id = "shared", name = "第二份", directory = second))
            repo.remove("shared", first.replace('\\', '/').uppercase())

            assertEquals(listOf(second), repo.list().map { it.directory })
            repo.remove("shared", second)
            assertTrue(repo.list().isEmpty())
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun concurrentSavesFromSeparateRepositoriesKeepAllEntries() = runBlocking {
        val root = tempDir()
        try {
            val file = JsonInstanceRepository.defaultIndexFile(root)
            val count = 24
            val start = CountDownLatch(1)
            val jobs = (0 until count).map { i ->
                async(Dispatchers.IO) {
                    // 每个协程各拿一个仓库实例指向同一个 instances.json：锁必须按文件共享，
                    // 只锁各自仓库对象的话这里会互相读旧值、覆盖别人的登记。
                    val repo = JsonInstanceRepository(file)
                    val entry = instance(id = "inst-$i", directory = root.child("versions/inst-$i").text)
                    start.await()
                    repo.save(entry)
                }
            }
            start.countDown()
            jobs.awaitAll()
            val all = JsonInstanceRepository(file).list()
            assertEquals((0 until count).map { "inst-$it" }.toSet(), all.map { it.id }.toSet(), "并发登记不应丢条目")
            assertEquals(count, all.size)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun mergedListKeepsSameIdFromDifferentDirectoriesInNormalizedOrder() {
        val dir = "C:/mc/versions/shared"
        val first = instance(id = "shared", name = "Zeta", directory = "C:\\MC\\versions\\shared")
        val second = instance(id = "shared", name = "Alpha", directory = "D:/mc/versions/shared")
       val merged = mergeInstances(listOf(first), listOf(second.copy(registered = false)))
        assertEquals(2, merged.size)
        assertEquals(setOf("Zeta", "Alpha"), merged.map { it.name }.toSet())
        assertEquals(
            listOf("alpha", "zeta"),
            mergeInstances(listOf(first, second), emptyList()).map { it.name.lowercase() },
        )
    }
}
