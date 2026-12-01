package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

class InstanceCopierTest {

    private fun tempDir(): FsPath = Files.createTempDirectory("platypus-copy-test").toFile().toFsPath()

    private fun versionDir(root: FsPath, id: String): FsPath = root.child("versions").child(id)

    /** 造一个带版本壳的实例目录，返回 (实例, 版本目录)。 */
    private fun makeInstance(root: FsPath, id: String): Pair<Instance, FsPath> {
        val dir = versionDir(root, id)
        LocalFiles.makeDirs(dir)
        LocalFiles.writeText(dir.child(id + ".json"), """{"id":"$id","inheritsFrom":"1.20.1"}""")
        LocalFiles.writeBytes(dir.child(id + ".jar"), ByteArray(64) { 1 })
        val instance = Instance(
            id = id,
            name = id,
            gameVersion = "1.20.1",
            directory = dir.text,
        )
        return instance to dir
    }

    private fun ok(result: Outcome<InstanceCopyResult>): InstanceCopyResult = when (result) {
        is Outcome.Ok -> result.value
        is Outcome.Failed -> fail("期望成功，实际失败：" + result.reason.message)
        Outcome.Cancelled -> fail("期望成功，实际被取消")
    }

    @Test
    fun copyVersionOnlyCarriesNoData() {
        val root = tempDir()
        try {
            val (instance, source) = makeInstance(root, "1.20.1-fabric-0.16.14")
            LocalFiles.makeDirs(source.child("mods"))
            LocalFiles.writeBytes(source.child("mods/example.jar"), ByteArray(16))
            LocalFiles.makeDirs(source.child("saves/world"))
            LocalFiles.writeText(source.child("saves/world/level.dat"), "x")
            LocalFiles.writeText(source.child("options.txt"), "lang:zh_cn")

            val made = ok(InstanceCopier.copy(instance, InstanceCopyScope.VERSION_ONLY))

            // 版本壳跟着改名
            assertTrue(LocalFiles.isFile(made.dir.child(made.versionId + ".json")))
            assertTrue(LocalFiles.isFile(made.dir.child(made.versionId + ".jar")))
            // 其它顶层文件原样带走
            assertTrue(LocalFiles.isFile(made.dir.child("options.txt")))
            // 子目录一个都不带
            assertFalse(LocalFiles.isDirectory(made.dir.child("mods")))
            assertFalse(LocalFiles.isDirectory(made.dir.child("saves")))
            assertTrue(made.extras.isEmpty())
            assertEquals(0, made.files)
            // 源目录原封不动
            assertTrue(LocalFiles.isFile(source.child("mods/example.jar")))
            assertTrue(LocalFiles.isFile(source.child("saves/world/level.dat")))
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun copyWithSavesCarriesOnlySaves() {
        val root = tempDir()
        try {
            val (instance, source) = makeInstance(root, "1.20.1")
            LocalFiles.makeDirs(source.child("mods"))
            LocalFiles.writeBytes(source.child("mods/example.jar"), ByteArray(16))
            LocalFiles.makeDirs(source.child("saves/world"))
            LocalFiles.writeText(source.child("saves/world/level.dat"), "level")

            val made = ok(InstanceCopier.copy(instance, InstanceCopyScope.WITH_SAVES))

            assertTrue(LocalFiles.isFile(made.dir.child("saves/world/level.dat")))
            assertFalse(LocalFiles.isDirectory(made.dir.child("mods")))
            assertEquals(listOf("saves"), made.extras)
            assertEquals(1, made.files)
            assertEquals(5L, made.bytes)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun copyWithDataCarriesFiveDirsAndSkipsLogs() {
        val root = tempDir()
        try {
            val (instance, source) = makeInstance(root, "1.20.1")
            for (name in listOf("saves", "mods", "config", "resourcepacks", "shaderpacks", "logs", "screenshots")) {
                LocalFiles.makeDirs(source.child(name))
                LocalFiles.writeText(source.child(name + "/a.txt"), name)
            }

            val made = ok(InstanceCopier.copy(instance, InstanceCopyScope.WITH_DATA))

            assertEquals(
                listOf("saves", "mods", "config", "resourcepacks", "shaderpacks"),
                made.extras,
            )
            for (name in made.extras) {
                assertTrue(LocalFiles.isFile(made.dir.child(name + "/a.txt")), name + " 该带过去")
            }
            // 日志与截图属于上一个实例的历史，不带
            assertFalse(LocalFiles.isDirectory(made.dir.child("logs")))
            assertFalse(LocalFiles.isDirectory(made.dir.child("screenshots")))
            assertEquals(5, made.files)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun copyPicksFreeIdWhenNameTaken() {
        val root = tempDir()
        try {
            val (instance, _) = makeInstance(root, "1.21.4")
            LocalFiles.makeDirs(versionDir(root, "1.21.4_2"))

            val made = ok(InstanceCopier.copy(instance))

            assertEquals("1.21.4_3", made.versionId)
            assertEquals(versionDir(root, "1.21.4_3").text, made.dir.text)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun copyHonorsGivenNewId() {
        val root = tempDir()
        try {
            val (instance, _) = makeInstance(root, "1.21.4")

            val made = ok(InstanceCopier.copy(instance, newId = "  我的副本  "))

            assertEquals("我的副本", made.versionId)
            assertTrue(LocalFiles.isFile(made.dir.child("我的副本.json")))
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun copiedInstanceDropsRegistrationAndHistory() {
        val root = tempDir()
        try {
            val (instance, _) = makeInstance(root, "1.20.1")
            val registered = instance.copy(
                name = "带模组的整合包",
                registered = true,
                pinned = true,
                createdAt = 1_700_000_000_000,
                lastPlayedAt = 1_700_000_100_000,
                memoryMb = 8192,
                isolated = false,
                note = "试 TACZ 的，崩了就删",
            )

            val made = ok(InstanceCopier.copy(registered))

            val copy = made.instance
            assertEquals(made.versionId, copy.id)
            assertEquals(made.dir.text, copy.directory)
            assertFalse(copy.registered)
            assertFalse(copy.pinned)
            assertEquals(0L, copy.createdAt)
            assertEquals(0L, copy.lastPlayedAt)
            // 备注是写给原来那一份的，复制品不该顶着同一句话
            assertEquals("", copy.note)
            // 启动参数与内存这些是「怎么跑」，该继承
            assertEquals(8192, copy.memoryMb)
            assertFalse(copy.isolated)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun copyRefusesInstanceWithoutVersionJson() {
        val root = tempDir()
        try {
            val dir = versionDir(root, "1.21.4")
            LocalFiles.makeDirs(dir)
            val instance = Instance(id = "1.21.4", name = "1.21.4", gameVersion = "1.21.4", directory = dir.text)

            val failed = assertNotNull(InstanceCopier.copy(instance) as? Outcome.Failed, "缺版本文件时该失败")

            assertEquals(InstanceCopier.STAGE_COPY_INSTANCE, failed.reason.stage)
            assertTrue(failed.reason.message.contains(".json"))
            assertFalse(failed.reason.hint.isNullOrBlank())
        } finally {
            LocalFiles.deleteTree(root)
        }
    }
}
