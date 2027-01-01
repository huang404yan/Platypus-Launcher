package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.platform.fs.toFsPath
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModCompatibilityTest {

    private lateinit var tempDir: File

    @BeforeTest
    fun setUp() {
        tempDir = Files.createTempDirectory("platypus-mod-compat-test").toFile().also { it.deleteOnExit() }
    }

    @AfterTest
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    private fun newModsDir(name: String): File = File(tempDir, name).apply { mkdirs() }

    private fun writeJar(file: File, vararg entries: Pair<String, String>): File {
        file.parentFile?.mkdirs()
        ZipOutputStream(file.outputStream()).use { zip ->
            entries.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return file
    }

    private fun fabricJson(
        id: String,
        version: String? = null,
        name: String? = null,
        depends: Map<String, String> = emptyMap(),
    ): String {
        val parts = mutableListOf<String>()
        parts += "\"schemaVersion\":1"
        parts += "\"id\":" + JsonPrimitive(id)
        if (version != null) parts += "\"version\":" + JsonPrimitive(version)
        if (name != null) parts += "\"name\":" + JsonPrimitive(name)
        if (depends.isNotEmpty()) {
            parts += "\"depends\":{" + depends.entries.joinToString(",") {
                JsonPrimitive(it.key).toString() + ":" + JsonPrimitive(it.value).toString()
            } + "}"
        }
        return "{" + parts.joinToString(",") + "}"
    }

    private fun sat(version: String, range: String): Boolean? = ModCompatibility.versionSatisfies(version, range)

    @Test
    fun `fabric depends 的单个约束与数组 OR 约束都能解析并跳过平台依赖`() {
        val text = buildJsonObject {
            put("schemaVersion", 1)
            put("id", "iris")
            put("version", "1.8.0")
            put("name", "Iris Shaders")
            putJsonObject("depends") {
                put("sodium", ">=0.5.0 <0.6.0")
                put("sodium-extra", buildJsonArray {
                    add(">=0.5.0")
                    add("<0.5.5 || >=0.5.8")
                })
                put("minecraft", "1.20.1")
                put("java", ">=17")
                put("fabricloader", ">=0.15.0")
                put("fabric-loader", ">=0.15.0")
                put("forge", "*")
                put("neoforge", "*")
                put("quilt_loader", "*")
                put("quiltloader", "*")
                put("quilt_base", "*")
                put("Iris", ">=1.0.0")
                put("  ", ">=1.0.0")
            }
        }.toString()
        val meta = assertNotNull(ModCompatibility.parseFabric("iris-1.8.0.jar", text))
        assertEquals("iris-1.8.0.jar", meta.file)
        assertEquals("iris", meta.modId)
        assertEquals("Iris Shaders", meta.title)
        assertEquals("1.8.0", meta.version)
        assertEquals(
            listOf(
                ModDependencyConstraint("sodium", ">=0.5.0 <0.6.0"),
                ModDependencyConstraint("sodium-extra", ">=0.5.0 || <0.5.5 || >=0.5.8"),
            ),
            meta.depends,
        )
    }

    @Test
    fun `fabric 缺少 name 或 version 时的退路以及非法输入`() {
        val meta = assertNotNull(
            ModCompatibility.parseFabric(
                "a.jar",
                buildJsonObject { put("id", "sodium"); put("version", "0.5.13") }.toString(),
            ),
        )
        assertEquals("sodium", meta.title)
        assertEquals("0.5.13", meta.version)
        assertTrue(meta.depends.isEmpty())

        val noVersion = assertNotNull(
            ModCompatibility.parseFabric("b.jar", buildJsonObject { put("id", "sodium") }.toString()),
        )
        assertNull(noVersion.version)

        val blankVersion = assertNotNull(
            ModCompatibility.parseFabric("c.jar", """{"id":"sodium","version":"   "}"""),
        )
        assertNull(blankVersion.version)

        val nonObjectDepends = assertNotNull(
            ModCompatibility.parseFabric("d.jar", """{"id":"sodium","depends":"sodium-extra"}"""),
        )
        assertTrue(nonObjectDepends.depends.isEmpty())

        assertNull(ModCompatibility.parseFabric("bad.jar", "not json at all"))
        assertNull(ModCompatibility.parseFabric("arr.jar", """[{"id":"sodium"}]"""))
        assertNull(ModCompatibility.parseFabric("empty.jar", """{"name":"No Id"}"""))
        assertNull(ModCompatibility.parseFabric("blank.jar", """{"id":"   "}"""))
    }

    @Test
    fun `forge mods toml 解析版本范围并跳过平台自身与非必需依赖`() {
        val text = """
            modLoader="javafml"
            loaderVersion="[47,)"
            license="MIT"

            [[mods]]
            modId="iris"
            version="1.8.0"
            displayName="Iris Shaders # 光影"

            [[dependencies.iris]]
            modId="minecraft"
            mandatory=true
            versionRange="[1.20.1,1.21)"
            side="BOTH"

            [[dependencies.iris]]
            modId="sodium"
            mandatory=true
            versionRange="[0.5.0,0.6.0)"
            side="BOTH"
            ordering="NONE"
            type="required"

            [[dependencies.iris]]
            modId="oculus"
            mandatory=false
            versionRange="[1.0,)"
            side="BOTH"

            [[dependencies.iris]]
            modId="embeddium"
            mandatory=true
            versionRange="[1.0,)"
            type="optional"

            [[dependencies.iris]]
            modId="old-api"
            versionRange="[1.0,)"
            type="incompatible"

            [[dependencies.iris]]
            modId="old-guide"
            versionRange="[1.0,)"
            type="discouraged"

            [[dependencies.iris]]
            modId="bundled-lib"
            versionRange="[1.0,)"
            type="embedded"

            [[dependencies.iris]]
            modId="server-only"
            mandatory=true
            versionRange="[1.0,)"
            side="SERVER"

            [[dependencies.iris]]
            modId="proxy-lib"
            versionRange="[1.0,)"
            type="required"
            side="CLIENT"

            [[dependencies.iris]]
            modId="any-version"

            [[dependencies.iris]]
            modId="iris"
            versionRange="[1.0,)"

            [[dependencies.iris]]
            modId="unresolved"
            versionRange="${'$'}{dep_version}"

            [[dependencies.iris]]
            modId="trailing"
            versionRange=">=0.4.0 <0.5.0" # 行尾注释
        """.trimIndent()
        val meta = assertNotNull(ModCompatibility.parseForge("iris-1.8.0.jar", text))
        assertEquals("iris-1.8.0.jar", meta.file)
        assertEquals("iris", meta.modId)
        assertEquals("Iris Shaders # 光影", meta.title)
        assertEquals("1.8.0", meta.version)
        assertEquals(
            listOf(
                ModDependencyConstraint("sodium", "[0.5.0,0.6.0)"),
                ModDependencyConstraint("proxy-lib", "[1.0,)"),
                ModDependencyConstraint("any-version", "*"),
                ModDependencyConstraint("trailing", ">=0.4.0 <0.5.0"),
            ),
            meta.depends,
        )
    }

    @Test
    fun `forge 缺少 displayName 回退 modId 且版本可从 MANIFEST 回退`() {
        val manifest = "Manifest-Version: 1.0\r\nImplementation-Version: 0.5.13\r\n\r\n"
        val text = """
            [[mods]]
            modId="sodium"
            version="${'$'}{file.jarVersion}"
        """.trimIndent()
        val meta = assertNotNull(ModCompatibility.parseForge("sodium.jar", text, manifest))
        assertEquals("sodium", meta.title)
        assertEquals("0.5.13", meta.version)
        assertTrue(meta.depends.isEmpty())

        val explicit = assertNotNull(
            ModCompatibility.parseForge(
                "sodium.jar",
            """
                [[mods]]
                modId="sodium"
                version="0.6.0"
                displayName="Sodium"
                """.trimIndent(),
                manifest,
            ),
        )
        assertEquals("Sodium", explicit.title)
        assertEquals("0.6.0", explicit.version)

        val withoutManifest = assertNotNull(ModCompatibility.parseForge("sodium.jar", text))
        assertNull(withoutManifest.version)

        assertNull(ModCompatibility.parseForge("x.jar", """[[mods]]""" + "\n" + """version="1.0"""))
        assertNull(ModCompatibility.parseForge("x.jar", "not toml at all"))
    }

    @Test
    fun `readMetadata 优先 fabric 其次 neoforge 再其次 mods toml 且忽略坏包`() {
        val dir = newModsDir("read")
        writeJar(File(dir, "fabric-mod.jar"), "fabric.mod.json" to fabricJson("sodium", "0.5.13", "Sodium"))
        val neo = """
            [[mods]]
            modId="neoforge-mod"
            version="2.0.0"
            displayName="Neo Mod"

            [[dependencies.neoforge-mod]]
            modId="sodium"
            mandatory=true
            versionRange="[0.5.0,0.6.0)"
        """.trimIndent()
        writeJar(
            File(dir, "neoforge-mod.jar"),
            "META-INF/neoforge.mods.toml" to neo,
            "META-INF/mods.toml" to """
                [[mods]]
                modId="ignored-portion"
                version="9.9.9"
            """.trimIndent(),
            "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\r\nImplementation-Version: 9.9.9\r\n\r\n",
        )
        writeJar(
            File(dir, "forge-mod.jar"),
            "META-INF/mods.toml" to """
                [[mods]]
                modId="forge-mod"
                version="${'$'}{file.jarVersion}"
            """.trimIndent(),
            "META-INF/MANIFEST.MF" to "Manifest-Version: 1.0\nImplementation-Version: 1.2.3\n\n",
        )
        File(dir, "broken.jar").writeText("this is not a zip")
        writeJar(File(dir, "no-metadata.jar"), "readme.txt" to "hello")
        writeJar(File(dir, "notes.zip"), "fabric.mod.json" to fabricJson("zip-mod", "1.0.0"))
        writeJar(File(dir, "disabled.jar.disabled"), "fabric.mod.json" to fabricJson("disabled-mod", "1.0.0"))
        File(dir, "folder.jar").mkdirs()

        val scanned = ModCompatibility.scan(dir.toFsPath())
        assertEquals(listOf("sodium", "forge-mod", "neoforge-mod"), scanned.map { it.modId })
        assertEquals(listOf("fabric-mod.jar", "forge-mod.jar", "neoforge-mod.jar"), scanned.map { it.file })
        assertEquals("0.5.13", scanned[0].version)
        assertEquals("1.2.3", scanned[1].version)
        assertEquals("forge-mod", scanned[1].title)
        assertEquals("2.0.0", scanned[2].version)
        assertEquals("Neo Mod", scanned[2].title)
        assertEquals(listOf(ModDependencyConstraint("sodium", "[0.5.0,0.6.0)")), scanned[2].depends)

        assertNull(ModCompatibility.readMetadata(named(dir, "broken.jar")))
        assertNull(ModCompatibility.readMetadata(named(dir, "no-metadata.jar")))
        assertNull(ModCompatibility.readMetadata(named(dir, "notes.zip")))
        assertNull(ModCompatibility.readMetadata(named(dir, "disabled.jar.disabled")))
        assertNull(ModCompatibility.readMetadata(named(dir, "folder.jar")))
        assertNull(ModCompatibility.readMetadata(named(dir, "missing.jar")))
        assertTrue(ModCompatibility.scan(File(dir, "missing-dir").toFsPath()).isEmpty())
    }

    private fun named(dir: File, name: String): FsPath = dir.toFsPath().child(name)

    @Test
    fun `版本比较按数值排序且 1_0 与 1_0_0 及预发布按语义比较`() {
        assertTrue(sat("1.10.0", ">1.9.9") == true)
        assertFalse(sat("1.9.0", ">1.9.9") == true)
        assertTrue(sat("1.0.0", "1.0") == true)
        assertTrue(sat("1.0", "1.0.0") == true)
        assertTrue(sat("1.0", "=1.0.0") == true)
        assertFalse(sat("1.0.1", "1.0") == true)
        assertTrue(sat("v1.2.3", "=1.2.3") == true)
        assertTrue(sat("1.2.3+mc1", "1.2.3") == true)
        assertTrue(sat("1.0.0-beta", "<1.0.0") == true)
        assertFalse(sat("1.0.0-beta", ">=1.0.0") == true)
        assertTrue(sat("1.0.0-alpha", "<1.0.0-beta") == true)
        assertTrue(sat("1.0.0-rc.1", "<1.0.0") == true)
        assertTrue(sat("1.0.0-rc.2", ">1.0.0-rc.1") == true)
        assertTrue(sat("1.0.0", ">1.0.0-rc.1") == true)
        assertTrue(sat("1.0.0-snapshot", "<1.0.0-alpha") == true)
        assertTrue(sat("1.0.0", "!=1.0.0-rc.1") == true)
        assertFalse(sat("1.0.0-rc.1", "!=1.0.0-rc.1") == true)
    }

    @Test
    fun `范围约束支持空格合取 OR 通配波浪号插入号与 Maven 闭开区间`() {
        assertTrue(sat("1.0.0", ">=1.0.0 <2.0.0") == true)
        assertTrue(sat("1.5.0", ">=1.0.0 <2.0.0") == true)
        assertFalse(sat("2.0.0", ">=1.0.0 <2.0.0") == true)
        assertFalse(sat("0.9.9", ">=1.0.0 <2.0.0") == true)
        assertTrue(sat("1.5.0", ">=1.0.0 <2.0.0 || >=3.0.0 <4.0.0") == true)
        assertTrue(sat("3.2.0", ">=1.0.0 <2.0.0 || >=3.0.0 <4.0.0") == true)
        assertFalse(sat("2.5.0", ">=1.0.0 <2.0.0 || >=3.0.0 <4.0.0") == true)
        assertFalse(sat("4.0.0", ">=1.0.0 <2.0.0 || >=3.0.0 <4.0.0") == true)
        assertTrue(sat("1.0.0", "[1.0,2.0)") == true)
        assertTrue(sat("1.9.9", "[1.0,2.0)") == true)
        assertFalse(sat("2.0.0", "[1.0,2.0)") == true)
        assertFalse(sat("0.9.9", "[1.0,2.0)") == true)
        assertFalse(sat("1.0.0", "(1.0,2.0]") == true)
        assertTrue(sat("2.0.0", "(1.0,2.0]") == true)
        assertTrue(sat("1.0.0", "[1.0,2.0]") == true)
        assertTrue(sat("2.0.0", "[1.0,2.0]") == true)
        assertTrue(sat("99.0.0", "[1.0,)") == true)
        assertFalse(sat("0.9.9", "[1.0,)") == true)
        assertTrue(sat("1.9.0", "(,2.0)") == true)
        assertFalse(sat("2.0.0", "(,2.0)") == true)
        assertTrue(sat("1.0.0", "[1.0]") == true)
        assertTrue(sat("1.0", "[1.0]") == true)
        assertFalse(sat("1.0.1", "[1.0]") == true)
        assertTrue(sat("1.0.0", "[1.0,1.0]") == true)
        assertTrue(sat("0.5.3", "~0.5.3") == true)
        assertTrue(sat("0.5.9", "~0.5.3") == true)
        assertFalse(sat("0.6.0", "~0.5.3") == true)
        assertFalse(sat("0.5.2", "~0.5.3") == true)
        assertTrue(sat("1.2.0", "~1.2") == true)
        assertTrue(sat("1.2.9", "~1.2") == true)
        assertFalse(sat("1.3.0", "~1.2") == true)
        assertFalse(sat("1.1.9", "~1.2") == true)
        assertTrue(sat("1.9.0", "~1") == true)
        assertFalse(sat("2.0.0", "~1") == true)
        assertTrue(sat("1.2.3", "^1.2.3") == true)
        assertTrue(sat("1.9.9", "^1.2.3") == true)
        assertFalse(sat("2.0.0", "^1.2.3") == true)
        assertFalse(sat("1.2.2", "^1.2.3") == true)
        assertTrue(sat("0.2.3", "^0.2.3") == true)
        assertTrue(sat("0.2.9", "^0.2.3") == true)
        assertFalse(sat("0.3.0", "^0.2.3") == true)
        assertTrue(sat("0.0.3", "^0.0.3") == true)
        assertFalse(sat("0.0.4", "^0.0.3") == true)
        assertTrue(sat("0.0.1", "^0.0") == true)
        assertFalse(sat("0.1.0", "^0.0") == true)
        assertTrue(sat("0.5.0", "^0") == true)
        assertFalse(sat("1.0.0", "^0") == true)
        assertTrue(sat("1.2.0", "1.2.x") == true)
        assertTrue(sat("1.2.99", "1.2.x") == true)
        assertFalse(sat("1.3.0", "1.2.x") == true)
        assertFalse(sat("1.1.9", "1.2.x") == true)
        assertTrue(sat("1.0.0", "1.x") == true)
        assertFalse(sat("2.0.0", "1.x") == true)
        assertTrue(sat("1.2.3", "1.2.*") == true)
        assertFalse(sat("1.3.0", "1.2.*") == true)
        assertTrue(sat("0.0.1", "*") == true)
        assertTrue(sat("99.1", "x") == true)
        assertTrue(sat("99.1", "X") == true)
        assertTrue(sat("1.0.0", ">=1.0.0 <2.0.0 || [3.0,4.0)") == true)
    }

    @Test
    fun `空值模板占位符和非法区间返回 null 且 OR 里有一个 null 保留未知`() {
        assertNull(sat("", ">=1.0.0"))
        assertNull(sat("   ", "*"))
        assertNull(sat("${'$'}{version}", ">=1.0.0"))
        assertNull(sat("1.0.0", ""))
        assertNull(sat("1.0.0", "   "))
        assertNull(sat("1.0.0", "${'$'}{range}"))
        assertNull(sat("1.0.0", ">=2.0.0 || ${'$'}{range}"))
        assertNull(sat("1.0.0", ">=2.0.0 || ~abc"))
        assertTrue(sat("1.0.0", ">=1.0.0 || ~abc") == true)
        assertTrue(sat("1.0.0", ">=1.0.0 || ${'$'}{range}") == true)
        assertFalse(sat("1.0.0", ">=2.0.0 || >=3.0.0") == true)
        assertNull(sat("1.0.0", "[1.0"))
        assertNull(sat("1.0.0", "(1.0,2.0"))
        assertNull(sat("1.0.0", "[1.0,2.0,3.0]"))
        assertNull(sat("1.0.0", "(1.0)"))
        assertNull(sat("1.0.0", "[]"))
        assertNull(sat("1.0.0", "[,]"))
        assertNull(sat("1.0.0", "~"))
        assertNull(sat("1.0.0", ">="))
        assertNull(sat("1.0.0", "^"))
        assertNull(sat("1.0.0", "~abc"))
        assertNull(sat("1.0.0", "^abc"))
        assertNull(sat("1.0.0", "x.1"))
        assertNull(sat("1.0.0", "1.2*.3"))
    }

    @Test
    fun `scanDisabled 只列停用文件且停用包的元数据读得出`() {
        val dir = newModsDir("scan-disabled")
        writeJar(File(dir, "sodium-0.5.13.jar"), "fabric.mod.json" to fabricJson("sodium", "0.5.13", "Sodium"))
        writeJar(File(dir, "iris-1.8.0.jar"), "fabric.mod.json" to fabricJson("iris", "1.8.0", "Iris"))
        writeJar(File(dir, "sodium-1.0.0.jar.disabled"), "fabric.mod.json" to fabricJson("sodium", "1.0.0", "Sodium Old"))
        writeJar(File(dir, "lithium-0.4.2.jar.bak"), "fabric.mod.json" to fabricJson("lithium", "0.4.2", "Lithium Old"))
        writeJar(File(dir, "phosphor-1.0.0.disabled"), "fabric.mod.json" to fabricJson("phosphor", "1.0.0"))

        val enabled = ModCompatibility.scan(dir.toFsPath())
        assertEquals(listOf("iris-1.8.0.jar", "sodium-0.5.13.jar"), enabled.map { it.file })

        val disabled = ModCompatibility.scanDisabled(dir.toFsPath())
        assertEquals(
            listOf("lithium-0.4.2.jar.bak", "phosphor-1.0.0.disabled", "sodium-1.0.0.jar.disabled"),
            disabled.map { it.file },
        )
        assertEquals("lithium", disabled[0].modId)
        assertEquals("Lithium Old", disabled[0].title)
        assertEquals("phosphor", disabled[1].modId)
        assertEquals("sodium", disabled[2].modId)
        assertEquals("Sodium Old", disabled[2].title)
    }

    @Test
    fun `readMetadata 不认停用名 readDisabledMetadata 不认启用的 jar`() {
        val dir = newModsDir("read-guard")
        writeJar(File(dir, "sodium-1.0.0.jar.disabled"), "fabric.mod.json" to fabricJson("sodium", "1.0.0"))
        writeJar(File(dir, "iris-1.8.0.jar"), "fabric.mod.json" to fabricJson("iris", "1.8.0"))

        assertNull(ModCompatibility.readMetadata(File(dir, "sodium-1.0.0.jar.disabled").toFsPath()))
        assertNull(ModCompatibility.readDisabledMetadata(File(dir, "iris-1.8.0.jar").toFsPath()))
        assertNotNull(ModCompatibility.readDisabledMetadata(File(dir, "sodium-1.0.0.jar.disabled").toFsPath()))
    }

    @Test
    fun `check 报告缺前置与版本不匹配且不误报未知范围`() {
        val dir = newModsDir("check-issues")
        writeJar(
            File(dir, "iris-1.8.0.jar"),
            "fabric.mod.json" to fabricJson(
                id = "iris",
                version = "1.8.0",
                name = "Iris",
                depends = mapOf(
                    "sodium" to ">=0.5.0",
                    "sodium-extra" to "[0.5.0,0.6.0)",
                    "lithium" to ">=0.4.0",
                    "unknownmod" to "${'$'}{dep_version}",
                    "mystery" to ">=0.1.0",
                ),
            ),
        )
        writeJar(File(dir, "sodium-extra-0.6.0.jar"), "fabric.mod.json" to fabricJson("sodium-extra", "0.6.0"))
        writeJar(File(dir, "lithium-0.4.2.jar"), "fabric.mod.json" to fabricJson("lithium", "0.4.2"))
        writeJar(File(dir, "unknownmod-1.0.0.jar"), "fabric.mod.json" to fabricJson("unknownmod", "1.0.0"))
        writeJar(File(dir, "mystery-1.0.jar"), "fabric.mod.json" to fabricJson("mystery"))
        writeJar(File(dir, "sodium-1.0.0.jar.disabled"), "fabric.mod.json" to fabricJson("sodium", "1.0.0"))

        val report = ModCompatibility.check(dir.toFsPath())
        assertEquals(5, report.checked)
        assertFalse(report.compatible)
        assertEquals(2, report.issues.size, "意外的问题列表：" + report.issues)

        val missing = report.issues.first { it.dependencyId == "sodium" }
        assertEquals(ModCompatibilityIssueKind.MISSING_DEPENDENCY, missing.kind)
        assertEquals("iris", missing.requiredByModId)
        assertEquals("Iris", missing.requiredByTitle)
        assertEquals("iris-1.8.0.jar", missing.requiredByFile)
        assertEquals(">=0.5.0", missing.requiredRange)
        assertNull(missing.installedVersion)
        assertNull(missing.installedFile)

        val mismatch = report.issues.first { it.dependencyId == "sodium-extra" }
        assertEquals(ModCompatibilityIssueKind.VERSION_MISMATCH, mismatch.kind)
        assertEquals("iris", mismatch.requiredByModId)
        assertEquals("Iris", mismatch.requiredByTitle)
        assertEquals("iris-1.8.0.jar", mismatch.requiredByFile)
        assertEquals("[0.5.0,0.6.0)", mismatch.requiredRange)
        assertEquals("0.6.0", mismatch.installedVersion)
        assertEquals("sodium-extra-0.6.0.jar", mismatch.installedFile)
        assertTrue(report.issues.none { it.dependencyId == "lithium" })
        assertTrue(report.issues.none { it.dependencyId == "unknownmod" })
        assertTrue(report.issues.none { it.dependencyId == "mystery" })
    }

    @Test
    fun `check 已满足或版本未知不报且依赖 id 不区分大小写`() {
        val dir = newModsDir("check-ok")
        writeJar(File(dir, "iris.jar"), "fabric.mod.json" to fabricJson("iris", "1.8.0", "Iris", mapOf("Sodium" to ">=0.5.0")))
        writeJar(File(dir, "sodium.jar"), "fabric.mod.json" to fabricJson("sodium", "0.5.13", "Sodium"))
        val report = ModCompatibility.check(dir.toFsPath())
        assertEquals(2, report.checked)
        assertTrue(report.compatible, "不该有问题：" + report.issues)
        assertTrue(report.issues.isEmpty())

        val unknown = newModsDir("check-unknown")
        writeJar(
            File(unknown, "iris.jar"),
            "fabric.mod.json" to fabricJson(
                "iris", "1.8.0", "Iris",
                mapOf("sodium" to ">=0.5.0", "sodium-extra" to "[0.5.0,0.6.0)"),
            ),
        )
        writeJar(File(unknown, "sodium.jar"), "fabric.mod.json" to fabricJson("sodium", "${'$'}{version}", "Sodium"))
        writeJar(File(unknown, "sodium-extra.jar"), "fabric.mod.json" to fabricJson("sodium-extra"))
        val unknownReport = ModCompatibility.check(unknown.toFsPath())
        assertEquals(3, unknownReport.checked)
        assertTrue(unknownReport.compatible, "未知版本不该被当成不兼容：" + unknownReport.issues)

        val empty = ModCompatibility.check(newModsDir("check-empty").toFsPath())
        assertEquals(0, empty.checked)
        assertTrue(empty.compatible)
    }

    @Test
    fun `predictUpdate 只报告依赖目标模组的反向约束并对可接受版本放行`() {
        val dir = newModsDir("predict")
        writeJar(File(dir, "sodium-0.5.13.jar"), "fabric.mod.json" to fabricJson("sodium", "0.5.13", "Sodium"))
        writeJar(
            File(dir, "iris-1.8.0.jar"),
            "fabric.mod.json" to fabricJson("iris", "1.8.0", "Iris Shaders", mapOf("sodium" to "[0.5.0,0.6.0)")),
        )
        writeJar(
            File(dir, "sodium-options-1.0.0.jar"),
            "fabric.mod.json" to fabricJson("sodium-options", "1.0.0", "Sodium Options", mapOf("sodium" to ">=0.5.0")),
        )
        writeJar(
            File(dir, "extras-1.0.0.jar"),
            "fabric.mod.json" to fabricJson("extras", "1.0.0", "Extras", mapOf("SODIUM" to "<0.5.10")),
        )
        writeJar(
            File(dir, "beta-mod-1.0.0.jar"),
            "fabric.mod.json" to fabricJson("beta-mod", "1.0.0", "Beta", mapOf("sodium" to "${'$'}{sodium_range}")),
        )

        val report = ModCompatibility.predictUpdate(dir.toFsPath(), "sodium-0.5.13.jar", "0.6.0", "sodium-0.6.0.jar")
        assertEquals(5, report.checked)
        assertFalse(report.compatible)
        assertEquals(2, report.issues.size, "意外的问题列表：" + report.issues)
        assertTrue(report.issues.all { it.kind == ModCompatibilityIssueKind.VERSION_MISMATCH })
        assertTrue(report.issues.all { it.dependencyId == "sodium" })
        assertTrue(report.issues.all { it.installedVersion == "0.6.0" })
        assertTrue(report.issues.all { it.installedFile == "sodium-0.6.0.jar" })
        assertTrue(report.issues.all { it.requiredByModId == "iris" || it.requiredByModId == "extras" })

        val irisIssue = report.issues.first { it.requiredByModId == "iris" }
        assertEquals("Iris Shaders", irisIssue.requiredByTitle)
        assertEquals("iris-1.8.0.jar", irisIssue.requiredByFile)
        assertEquals("[0.5.0,0.6.0)", irisIssue.requiredRange)

        val extrasIssue = report.issues.first { it.requiredByModId == "extras" }
        assertEquals("Extras", extrasIssue.requiredByTitle)
        assertEquals("<0.5.10", extrasIssue.requiredRange)
        assertEquals("extras-1.0.0.jar", extrasIssue.requiredByFile)

        val sameName = ModCompatibility.predictUpdate(dir.toFsPath(), "sodium-0.5.13.jar", "0.6.0")
        assertEquals("sodium-0.5.13.jar", sameName.issues.first().installedFile)

        val accepted = ModCompatibility.predictUpdate(dir.toFsPath(), "sodium-0.5.13.jar", "0.5.9")
        assertEquals(5, accepted.checked)
        assertTrue(accepted.compatible, "0.5.9 应当被所有反向约束接受：" + accepted.issues)
        assertTrue(accepted.issues.isEmpty())

        val noTarget = ModCompatibility.predictUpdate(dir.toFsPath(), "not-installed.jar", "0.6.0")
        assertEquals(5, noTarget.checked)
        assertTrue(noTarget.compatible)

        val unknownVersion = ModCompatibility.predictUpdate(dir.toFsPath(), "sodium-0.5.13.jar", "${'$'}{sodium_version}")
        assertEquals(5, unknownVersion.checked)
        assertTrue(unknownVersion.compatible)

        val blankVersion = ModCompatibility.predictUpdate(dir.toFsPath(), "sodium-0.5.13.jar", "   ")
        assertEquals(5, blankVersion.checked)
        assertTrue(blankVersion.compatible)
    }
}
