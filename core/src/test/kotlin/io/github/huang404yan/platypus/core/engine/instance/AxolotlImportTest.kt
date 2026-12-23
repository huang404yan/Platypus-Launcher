package io.github.huang404yan.platypus.core.engine.instance

import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.normalized
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AxolotlImportTest {
    private lateinit var tempDir: File
    private lateinit var root: File

    @BeforeTest
    fun setUp() {
        tempDir = Files.createTempDirectory("platypus-axolotl-test").toFile()
        root = File(tempDir, "Axolotl")
        root.mkdirs()
    }

    @AfterTest
    fun tearDown() {
        for (name in listOf("libraries", "assets")) {
            val link = File(root, name)
            if (!link.toPath().toFile().exists()) continue
            if (System.getProperty("os.name").orEmpty().contains("win", ignoreCase = true)) {
                ProcessBuilder("cmd.exe", "/d", "/c", "rmdir", link.absolutePath).start().waitFor()
            } else {
                Files.deleteIfExists(link.toPath())
            }
        }
        tempDir.deleteRecursively()
    }

    private fun write(path: File, text: String) {
        path.parentFile.mkdirs()
        path.writeText(text)
    }

    private fun version(id: String, jarText: String) {
        write(File(root, "meta/versions/$id/$id.json"), """{"id":"$id","type":"release","time":"2023-06-12T00:00:00+00:00"}""")
        write(File(root, "meta/versions/$id/$id.jar"), jarText)
    }

    private fun profile(name: String, version: String?) {
        val dir = File(root, "profiles/$name")
        dir.mkdirs()
        if (version != null) write(File(dir, "axolotl_config.json"), """{"content_set":{"game_version":"$version"}}""")
    }

    @Test
    fun `发现独立结构并转换配置游戏版本与回退版本名`() {
        version("1.20.1", "base-jar-bytes")
        write(File(root, "meta/libraries/lib.jar"), "library")
        write(File(root, "meta/assets/assets.txt"), "assets")
        profile("Pack", "1.20.1")
        val pack = File(root, "profiles/Pack")
        write(File(pack, "saves/World/level.dat"), "world-data")
        write(File(pack, "mods/sodium.jar"), "mod-bytes")
        write(File(pack, "config/sodium.json"), "config")
        write(File(pack, "options.txt"), "lang:zh_cn")
        write(File(pack, "servers.dat"), "servers")
        write(File(pack, "logs/latest.log"), "do-not-copy")
        write(File(pack, "crash-reports/crash.txt"), "do-not-copy")
        profile("1.20.1-NoConfig", null)
        profile("Broken", "9.9.9")

        val discovered = AxolotlImport.discover(searchRoots = listOf(tempDir.toFsPath()))
        assertEquals(listOf(root.toFsPath().normalized().text), discovered.map { it.root.normalized().text })

        val first = AxolotlImport.convert(root.toFsPath())
        assertTrue(first is Outcome.Ok, "应转换成功：$first")
        val converted = (first as Outcome.Ok).value
        assertEquals(root.toFsPath().normalized().text, converted.root.normalized().text)
        assertEquals(2, converted.importedCount)
        assertEquals(0, converted.skippedCount)
        assertEquals(2, converted.linksCreated)
        assertTrue(converted.allWarnings.any { it.contains("Broken") && it.contains("9.9.9") })
        assertTrue(converted.allWarnings.any { it.contains("1.20.1-NoConfig") && it.contains("missing axolotl_config.json") })
        assertTrue(converted.profiles.single { it.profile == "Pack" }.gameVersion == "1.20.1")
        assertTrue(converted.profiles.single { it.profile == "1.20.1-NoConfig" }.gameVersion == "1.20.1")
        assertFalse(converted.profiles.single { it.profile == "Broken" }.imported)

        val packJson = File(root, "versions/Pack/Pack.json")
        assertEquals("Pack", Json.parseToJsonElement(packJson.readText()).jsonObject["id"]?.jsonPrimitive?.content)
        assertEquals("release", Json.parseToJsonElement(packJson.readText()).jsonObject["type"]?.jsonPrimitive?.content)
        assertEquals("base-jar-bytes", File(root, "versions/Pack/Pack.jar").readText())
        assertEquals("world-data", File(root, "versions/Pack/saves/World/level.dat").readText())
        assertEquals("mod-bytes", File(root, "versions/Pack/mods/sodium.jar").readText())
        assertEquals("lang:zh_cn", File(root, "versions/Pack/options.txt").readText())
        assertEquals("servers", File(root, "versions/Pack/servers.dat").readText())
        assertFalse(File(root, "versions/Pack/logs/latest.log").exists())
        assertFalse(File(root, "versions/Pack/crash-reports/crash.txt").exists())
        assertTrue(File(pack, "saves/World/level.dat").exists(), "原美西螈档案必须保留")
        assertEquals("1.20.1-NoConfig", Json.parseToJsonElement(File(root, "versions/1.20.1-NoConfig/1.20.1-NoConfig.json").readText()).jsonObject["id"]?.jsonPrimitive?.content)
        assertTrue(File(root, "libraries/lib.jar").exists())
        assertTrue(File(root, "assets/assets.txt").exists())
        assertFalse(File(root, "versions/Broken/Broken.json").exists())

        write(File(root, "versions/Pack/options.txt"), "kept")
        val second = AxolotlImport.convert(root.toFsPath())
        val again = (second as Outcome.Ok).value
        assertEquals(0, again.importedCount)
        assertEquals(2, again.skippedCount)
        assertEquals(2, again.linksAlreadyPresent)
        assertEquals("kept", File(root, "versions/Pack/options.txt").readText(), "重新转换不能覆盖已有版本")
    }

    @Test
    fun `缺少版本目录或目标时拒绝且不写输出`() {
        assertTrue(AxolotlImport.convert(tempDir.toFsPath()) is Outcome.Failed)
        root.mkdirs()
        File(root, "meta/versions").mkdirs()
        File(root, "profiles/Empty").mkdirs()
        val result = AxolotlImport.convert(root.toFsPath())
        assertTrue(result is Outcome.Ok)
        val value = (result as Outcome.Ok).value
        assertEquals(0, value.importedCount)
        assertTrue(value.allWarnings.isNotEmpty())
        assertFalse(File(root, "versions/Empty").exists())
    }

    @Test
    fun `按所选目录只发现本层和隐藏Axolotl目录而不深入嵌套`() {
        version("1.20.1", "jar")
        profile("Pack", "1.20.1")
        val hidden = File(tempDir, ".axolotl")
        write(File(hidden, "meta/versions/1.20.1/1.20.1.jar"), "jar")
        File(hidden, "profiles/Pack").mkdirs()
        val deep = File(tempDir, "outer/inner")
        write(File(deep, "meta/versions/1.20.1/1.20.1.jar"), "jar")
        File(deep, "profiles/Pack").mkdirs()

        val found = AxolotlImport.discoverAt(tempDir.toFsPath()).map { it.root.normalized().text }.toSet()
        assertEquals(setOf(root.toFsPath().normalized().text, hidden.toFsPath().normalized().text), found)
        assertEquals(listOf(hidden.toFsPath().normalized().text), AxolotlImport.discoverAt(hidden.toFsPath()).map { it.root.normalized().text })
    }
}
