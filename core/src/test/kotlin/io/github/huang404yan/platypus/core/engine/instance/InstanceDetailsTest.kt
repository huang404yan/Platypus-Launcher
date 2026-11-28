package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.contract.fs.name
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class InstanceDetailsTest {
    private fun tempRoot(): FsPath = Files.createTempDirectory("platypus-details-test").toFile().toFsPath()

    private fun makeInstance(root: FsPath, id: String): Instance {
        val versionDir = root.child("versions").child(id)
        LocalFiles.makeDirs(versionDir)
        val json = """
            {
              "id": "$id",
              "type": "release",
              "mainClass": "net.minecraft.client.main.Main",
              "assets": "5",
              "javaVersion": { "component": "java-runtime-delta", "majorVersion": 21 },
              "libraries": [
                { "name": "a:b:1", "downloads": { "artifact": { "path": "a/b/1/b-1.jar", "size": 10 } } },
                { "name": "c:d:2" }
              ]
            }
        """.trimIndent()
        LocalFiles.writeText(versionDir.child("$id.json"), json)
        LocalFiles.writeBytes(versionDir.child("$id.jar"), ByteArray(1024) { 1 })
        return Instance(
            id = id,
            name = id,
            gameVersion = id,
            directory = versionDir.text,
        )
    }

    @Test
    fun `详情里能读出 mainClass 与 Java 版本`() {
        val root = tempRoot()
        try {
            val instance = makeInstance(root, "1.21.1")
            val details = InstanceDetailsLoader.load(instance)
            assertEquals("net.minecraft.client.main.Main", details.mainClass)
            assertEquals(21, details.requiredJavaMajor)
            assertEquals("java-runtime-delta", details.javaComponent)
            assertEquals(2, details.libraryCount)
            assertTrue(details.versionJsonExists)
            assertTrue(details.clientJarExists)
            assertEquals(1024L, details.clientJarBytes)
            assertTrue(details.warnings.isEmpty(), details.warnings.toString())
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun `实例目录就是游戏目录，共享目录指回游戏根`() {
        val root = tempRoot()
        try {
            val instance = makeInstance(root, "1.20.1")
            val details = InstanceDetailsLoader.load(instance)
            assertEquals(root.child("versions").child("1.20.1").text, details.layout.gameDir.text)
            assertEquals(root.text, details.gameRoot.text)
            assertEquals(root.child("libraries").text, details.layout.librariesDir.text)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun `按实例分开的目录会统计件数与体积`() {
        val root = tempRoot()
        try {
            val instance = makeInstance(root, "1.20.1")
            val versionDir = LocalFiles.parsePath(instance.directory)
            LocalFiles.makeDirs(versionDir.child("mods"))
            LocalFiles.writeBytes(versionDir.child("mods/sodium.jar"), ByteArray(500))
            LocalFiles.writeBytes(versionDir.child("mods/jei.jar"), ByteArray(300))
            LocalFiles.makeDirs(versionDir.child("saves/World"))
            LocalFiles.writeBytes(versionDir.child("saves/World/level.dat"), ByteArray(120))

            val details = InstanceDetailsLoader.load(instance)
            val mods = details.dirs.first { it.label == "模组" }
            val saves = details.dirs.first { it.label == "存档" }
            val logs = details.dirs.first { it.label == "日志" }

            assertTrue(mods.exists)
            assertEquals(2, mods.fileCount)
            assertEquals(800L, mods.bytes)
            assertEquals(1, saves.fileCount)
            assertEquals(120L, saves.bytes)
            assertFalse(logs.exists)
            assertEquals(920L, details.totalBytes)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun `没有版本 json 时给一句能看懂的警告而不是抛异常`() {
        val root = tempRoot()
        try {
            val versionDir = root.child("versions").child("ghost")
            LocalFiles.makeDirs(versionDir)
            val instance = Instance(id = "ghost", name = "ghost", gameVersion = "ghost", directory = versionDir.text)
            val details = InstanceDetailsLoader.load(instance)
            assertFalse(details.versionJsonExists)
            assertFalse(details.clientJarExists)
            assertEquals("", details.mainClass)
            assertTrue(details.warnings.any { it.contains("找不到版本文件") }, details.warnings.toString())
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun `版本 json 坏了也只是警告`() {
        val root = tempRoot()
        try {
            val versionDir = root.child("versions").child("broken")
            LocalFiles.makeDirs(versionDir)
            LocalFiles.writeText(versionDir.child("broken.json"), "{ 这不是 json")
            val instance = Instance(id = "broken", name = "broken", gameVersion = "broken", directory = versionDir.text)
            val details = InstanceDetailsLoader.load(instance)
            assertTrue(details.versionJsonExists)
            assertTrue(details.warnings.isNotEmpty())
            assertFalse(details.clientJarExists)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }

    @Test
    fun `带双引号的目录字符串也能读`() {
        val root = tempRoot()
        try {
            val instance = makeInstance(root, "1.19.2")
            val quoted = instance.copy(directory = "\"" + instance.directory + "\"")
            val details = InstanceDetailsLoader.load(quoted)
            assertNotNull(details.layout.versionDir)
            assertEquals("1.19.2", details.layout.versionDir.name)
            assertTrue(details.versionJsonExists)
        } finally {
            LocalFiles.deleteTree(root)
        }
    }
}
