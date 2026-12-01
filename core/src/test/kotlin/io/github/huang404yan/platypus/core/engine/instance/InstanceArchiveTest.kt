package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

class InstanceArchiveTest {

    private fun tempDir(): FsPath = Files.createTempDirectory("platypus-archive-test").toFile().toFsPath()

    private fun versionDir(root: FsPath, id: String): FsPath = root.child("versions").child(id)

    /** 造一个带版本壳与一点数据的实例，返回 (实例, 版本目录)。 */
    private fun makeInstance(root: FsPath, id: String): Pair<Instance, FsPath> {
        val dir = versionDir(root, id)
        LocalFiles.makeDirs(dir.child("mods"))
        LocalFiles.makeDirs(dir.child("saves/world"))
        LocalFiles.writeText(dir.child(id + ".json"), """{"id":"$id","inheritsFrom":"1.20.1"}""")
        LocalFiles.writeBytes(dir.child(id + ".jar"), ByteArray(64) { 1 })
        LocalFiles.writeBytes(dir.child("mods/example.jar"), ByteArray(16) { 2 })
        LocalFiles.writeText(dir.child("saves/world/level.dat"), "level")
        val instance = Instance(
            id = id,
            name = "我的存档实例",
            gameVersion = "1.20.1",
            directory = dir.text,
            memoryMb = 4096,
            group = "试模组",
            note = "崩了就删",
        )
        return instance to dir
    }

    private fun ok(result: Outcome<InstanceArchiveResult>): InstanceArchiveResult = when (result) {
        is Outcome.Ok -> result.value
        is Outcome.Failed -> fail("期望成功，实际失败：" + result.reason.message)
        Outcome.Cancelled -> fail("期望成功，实际被取消")
    }

    private fun okRestore(result: Outcome<InstanceRestoreResult>): InstanceRestoreResult = when (result) {
        is Outcome.Ok -> result.value
        is Outcome.Failed -> fail("期望成功，实际失败：" + result.reason.message)
        Outcome.Cancelled -> fail("期望成功，实际被取消")
    }

    private fun failed(result: Outcome<*>): String = when (result) {
        is Outcome.Failed -> result.reason.message
        is Outcome.Ok -> fail("期望失败，实际成功")
        Outcome.Cancelled -> fail("期望失败，实际被取消")
    }

    @Test
    fun backupWritesManifestAndEveryFile() {
        val root = tempDir()
        try {
            val (instance, _) = makeInstance(root, "1.20.1-fabric")
            val zip = root.child("out.zip")
            val made = ok(InstanceArchive.backup(instance, zip))
            assertEquals(4, made.files)
            assertEquals(0, made.skipped)
            assertTrue(LocalFiles.isFile(zip))

            val reader = assertNotNull(LocalFiles.openZipReader(zip))
            reader.use { archive ->
                val names = archive.names().sorted()
                assertTrue(names.contains(InstanceArchive.MANIFEST_NAME))
                assertTrue(names.contains("1.20.1-fabric.json"))
                assertTrue(names.contains("mods/example.jar"))
                assertTrue(names.contains("saves/world/level.dat"))
                // 包里存的路径一律用 `/`：反斜杠解出来会是一个名字奇怪的文件。
                assertTrue(names.none { it.contains('\\') })
            }
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun backupCarriesTheInstanceRecordNotJustFiles() {
        val root = tempDir()
        try {
            val (instance, _) = makeInstance(root, "1.20.1-fabric")
            val zip = root.child("out.zip")
            ok(InstanceArchive.backup(instance, zip))

            val reader = assertNotNull(LocalFiles.openZipReader(zip))
            val text = reader.use { it.readText(InstanceArchive.MANIFEST_NAME) }
            assertNotNull(text)
            // 光有文件说明不了「用户给它起了什么名、给了多少内存」，这些只在 instances.json 里。
            assertTrue(text.contains("我的存档实例"))
            assertTrue(text.contains("崩了就删"))
            assertTrue(text.contains(InstanceArchive.FORMAT))
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun backupMissingDirFails() {
        val root = tempDir()
        try {
            val instance = Instance(
                id = "no-such",
                name = "no-such",
                gameVersion = "1.20.1",
                directory = versionDir(root, "no-such").text,
            )
            val zip = root.child("out.zip")
            val message = failed(InstanceArchive.backup(instance, zip))
            assertTrue(message.contains("找不到"), message)
            assertFalse(LocalFiles.exists(zip))
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun backupEmptyDirFails() {
        val root = tempDir()
        try {
            val dir = versionDir(root, "empty")
            LocalFiles.makeDirs(dir)
            val instance = Instance(id = "empty", name = "empty", gameVersion = "1.20.1", directory = dir.text)
            val message = failed(InstanceArchive.backup(instance, root.child("out.zip")))
            assertTrue(message.contains("一个文件都没有"), message)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun restorePutsFilesBackAndRebuildsRecord() {
        val root = tempDir()
        val other = tempDir()
        try {
            val (instance, _) = makeInstance(root, "1.20.1-fabric")
            val zip = root.child("out.zip")
            ok(InstanceArchive.backup(instance, zip))

            // 换一台机器：游戏根目录完全不一样，还原不能照抄包里的绝对路径。
            val made = okRestore(InstanceArchive.restore(zip, other))
            assertEquals("1.20.1-fabric", made.versionId)
            assertEquals(4, made.files)
            assertEquals("我的存档实例", made.instance.name)
            assertEquals(4096, made.instance.memoryMb)
            assertEquals("崩了就删", made.instance.note)
            // 登记状态要清掉：还原出来的那份还没在目标机的 instances.json 里出现过。
            assertFalse(made.instance.registered)
            assertTrue(made.instance.directory.startsWith(other.text))
            assertTrue(LocalFiles.isFile(made.dir.child("1.20.1-fabric.json")))
            assertTrue(LocalFiles.isFile(made.dir.child("mods/example.jar")))
            val level = LocalFiles.readText(made.dir.child("saves/world/level.dat"))
            assertEquals("level", (level as Outcome.Ok).value)
        } finally {
            LocalFiles.deleteTree(root)
            LocalFiles.deleteTree(other)
        }
    }

    @Test
    fun restoreNeverOverwritesAnExistingInstance() {
        val root = tempDir()
        val other = tempDir()
        try {
            val (instance, _) = makeInstance(root, "1.20.1-fabric")
            val zip = root.child("out.zip")
            ok(InstanceArchive.backup(instance, zip))
            // 目标机上已经有一个同 id 的实例了，还带着它自己的东西。
            val occupied = versionDir(other, "1.20.1-fabric")
            LocalFiles.makeDirs(occupied)
            LocalFiles.writeText(occupied.child("别人的东西.txt"), "别动我")

            val made = okRestore(InstanceArchive.restore(zip, other))
            assertEquals("1.20.1-fabric_2", made.versionId)
            // 撞名换了 id，名字也跟着换，否则列表里两张卡长得一模一样。
            assertEquals("1.20.1-fabric_2", made.instance.name)
            val kept = LocalFiles.readText(occupied.child("别人的东西.txt"))
            assertEquals("别动我", (kept as Outcome.Ok).value)
            assertTrue(LocalFiles.isFile(made.dir.child("1.20.1-fabric_2.json")))
        } finally {
            LocalFiles.deleteTree(root)
            LocalFiles.deleteTree(other)
        }
    }

    @Test
    fun restoreHonoursTheRequestedId() {
        val root = tempDir()
        val other = tempDir()
        try {
            val (instance, _) = makeInstance(root, "1.20.1-fabric")
            val zip = root.child("out.zip")
            ok(InstanceArchive.backup(instance, zip))

            val made = okRestore(InstanceArchive.restore(zip, other, newId = "还原出来的"))
            assertEquals("还原出来的", made.versionId)
            assertEquals("还原出来的", made.instance.name)
        } finally {
            LocalFiles.deleteTree(root)
            LocalFiles.deleteTree(other)
        }
    }

    @Test
    fun restoreRejectsAZipWithoutManifest() {
        val root = tempDir()
        try {
            // 存档备份也是 zip，用户很可能选错 —— 得说清「这不是实例备份」。
            val zip = root.child("saves-backup.zip")
            ZipOutputStream(LocalFiles.openOutput(zip)).use { out ->
                out.putNextEntry(ZipEntry("world/level.dat"))
                out.write("x".toByteArray())
                out.closeEntry()
            }
            val message = failed(InstanceArchive.restore(zip, root))
            assertTrue(message.contains("打不开") || message.contains("不是实例备份"), message)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun restoreRejectsAForeignFormat() {
        val root = tempDir()
        try {
            val zip = root.child("foreign.zip")
            val manifest = "{\"format\":\"someone-else\",\"version\":1,\"instance\":{" +
                "\"id\":\"x\",\"name\":\"x\",\"gameVersion\":\"1.20.1\",\"directory\":\"C:/x\"}}"
            ZipOutputStream(LocalFiles.openOutput(zip)).use { out ->
                out.putNextEntry(ZipEntry(InstanceArchive.MANIFEST_NAME))
                out.write(manifest.toByteArray())
                out.closeEntry()
            }
            val message = failed(InstanceArchive.restore(zip, root))
            assertTrue(message.contains("不是实例备份"), message)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun restoreRejectsANewerFormat() {
        val root = tempDir()
        try {
            val zip = root.child("newer.zip")
            val manifest = "{\"format\":\"platypus-instance\",\"version\":99,\"instance\":{" +
                "\"id\":\"x\",\"name\":\"x\",\"gameVersion\":\"1.20.1\",\"directory\":\"C:/x\"}}"
            ZipOutputStream(LocalFiles.openOutput(zip)).use { out ->
                out.putNextEntry(ZipEntry(InstanceArchive.MANIFEST_NAME))
                out.write(manifest.toByteArray())
                out.closeEntry()
            }
            val message = failed(InstanceArchive.restore(zip, root))
            assertTrue(message.contains("更新版本"), message)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun restoreMissingFileFails() {
        val root = tempDir()
        try {
            val message = failed(InstanceArchive.restore(root.child("no-such.zip"), root))
            assertTrue(message.contains("找不到"), message)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun suggestedNameFollowsTheInstanceId() {
        val instance = Instance(id = "1.20.1-forge", name = "x", gameVersion = "1.20.1", directory = "C:/x")
        assertEquals("1.20.1-forge.zip", InstanceArchive.suggestedNameOf(instance))
    }
}