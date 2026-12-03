package io.github.huang404yan.platypus.core.engine.loader

import io.github.huang404yan.platypus.core.engine.version.Library
import io.github.huang404yan.platypus.core.engine.version.OsFamily
import io.github.huang404yan.platypus.core.engine.version.VersionJsonFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Legacy Fabric 元数据解析。
 *
 * 与 [FabricMeta] 同形的地方不重复验（那份已有 30 多条用例）；这里只钉三件「Legacy 与主线不一样」的
 * 事：版本目录名不能与主线撞、net.legacyfabric 的库必须落到自家 maven、官方 profile 的 id
 * 不能被当成自己的。
 */
class LegacyFabricMetaTest {

    /** 实测响应形状（2026-12-02 抓的 1.12.2）：数组项包了一层 loader 对象。 */
    private val loaderListNested = """
        [
          {
            "loader": { "separator": ".", "build": 1, "maven": "net.fabricmc:fabric-loader:0.20.1", "version": "0.20.1", "stable": true },
            "intermediary": { "maven": "net.legacyfabric:intermediary:1.12.2", "version": "1.12.2", "stable": true },
            "launcherMeta": { "version": 2, "min_java_version": 8, "libraries": { "client": [], "common": [] } }
          }
        ]
    """.trimIndent()

    /** 扁平形状；两种都要吃得下，理由同 FabricLoaderEntry。 */
    private val loaderListFlat = """
        [
          { "separator": ".", "build": 1, "maven": "net.fabricmc:fabric-loader:0.20.1", "version": "0.20.1", "stable": true }
        ]
    """.trimIndent()

    /** 真实 profile json 的裁剪版（1.12.2 / 0.16.14）：入口类与主线 Fabric 逐字相同。 */
    private val profileJson = """
        {
          "id": "fabric-loader-0.16.14-1.12.2",
          "inheritsFrom": "1.12.2",
          "releaseTime": "2026-12-02T05:59:28+0000",
          "time": "2026-12-02T05:59:28+0000",
          "type": "release",
          "mainClass": "net.fabricmc.loader.impl.launch.knot.KnotClient",
          "libraries": [
            { "name": "org.ow2.asm:asm:9.8", "url": "https://maven.fabricmc.net/", "sha1": "dc19ecb3f7889b7860697215cae99c0f9b6f6b4b", "size": 126113 },
            { "name": "net.fabricmc:sponge-mixin:0.15.5+mixin.0.8.7", "url": "https://maven.fabricmc.net/", "sha1": "22f9eb729e216a091673a574a5906dc1b9027fb3", "size": 1499194 },
            { "name": "net.legacyfabric:intermediary:1.12.2", "url": "https://maven.legacyfabric.net/" },
            { "name": "net.fabricmc:fabric-loader:0.16.14", "url": "https://maven.fabricmc.net/" },
            { "name": "org.lwjgl.lwjgl:lwjgl-platform:2.9.4+legacyfabric.18", "url": "https://maven.legacyfabric.net/", "extract": { "exclude": ["META-INF/"] }, "natives": { "linux": "natives-linux", "osx": "natives-osx", "windows": "natives-windows" } }
          ]
        }
    """.trimIndent()

    // ---- loader 列表 ----

    @Test
    fun parsesNestedLoaderList() {
        val versions = assertNotNull(parseLegacyFabricLoaderVersions(loaderListNested).getOrNull(), "应当解析成功")
        assertEquals(1, versions.size)
        assertEquals("0.20.1", versions[0].version)
        assertTrue(versions[0].stable)
        assertEquals(1, versions[0].build)
        assertEquals("net.fabricmc:fabric-loader:0.20.1", versions[0].maven)
    }

    @Test
    fun parsesFlatLoaderList() {
        val versions = assertNotNull(parseLegacyFabricLoaderVersions(loaderListFlat).getOrNull())
        assertEquals("0.20.1", versions.single().version)
    }

    @Test
    fun emptyLoaderListGivesReason() {
        val parsed = parseLegacyFabricLoaderVersions("[]")
        assertNull(parsed.getOrNull())
        assertEquals("Legacy Fabric 元数据里没有任何 loader 版本", parsed.reasonOrNull())
    }

    @Test
    fun brokenLoaderListGivesReason() {
        val parsed = parseLegacyFabricLoaderVersions("{ not json")
        assertNull(parsed.getOrNull())
        assertTrue(parsed.reasonOrNull()!!.startsWith("Legacy Fabric loader 列表解析失败："))
    }

    @Test
    fun blankLoaderListGivesReason() {
        val parsed = parseLegacyFabricLoaderVersions("   ")
        assertNull(parsed.getOrNull())
        assertTrue(parsed.reasonOrNull()!!.contains("空响应"))
    }

    @Test
    fun entriesWithoutVersionAreReported() {
        val parsed = parseLegacyFabricLoaderVersions("""[{"loader":{"stable":true}},{"intermediary":{"version":"1.12.2"}}]""")
        assertNull(parsed.getOrNull())
        assertEquals("Legacy Fabric 元数据里没有可用的 loader 版本（字段缺失）", parsed.reasonOrNull())
    }

    @Test
    fun latestStableFallsBackToFirst() {
        val stable = LegacyFabricLoaderVersion(version = "0.16.14", stable = true)
        val beta = LegacyFabricLoaderVersion(version = "0.20.1", stable = false)
        assertEquals(stable, latestStableLegacyFabricLoader(listOf(beta, stable)))
        assertEquals(beta, latestStableLegacyFabricLoader(listOf(beta)))
        assertNull(latestStableLegacyFabricLoader(emptyList()))
    }

    // ---- profile json ----

    @Test
    fun parsesProfile() {
        val profile = assertNotNull(parseLegacyFabricProfile(profileJson, "1.12.2", "0.16.14").getOrNull())
        assertEquals(5, profile.versionJson.libraries.size)
        assertEquals("1.12.2", profile.versionJson.inheritsFrom)
        assertEquals("1.12.2", profile.gameVersion)
        assertEquals("0.16.14", profile.loaderVersion)
        assertTrue(profile.raw.startsWith("{"))
        // 入口类与主线 Fabric 逐字相同 —— 所以它不能当「这份 profile 属于 Legacy」的判据。
        assertEquals(LegacyFabricMeta.MAIN_CLASS, profile.mainClass)
        assertEquals("net.fabricmc.loader.impl.launch.knot.KnotClient", profile.mainClass)
    }

    @Test
    fun profileWithoutLibrariesGivesReason() {
        val parsed = parseLegacyFabricProfile("""{"id":"x","mainClass":"a.B"}""", "1.12.2", "0.16.14")
        assertNull(parsed.getOrNull())
        assertEquals("Legacy Fabric profile json 里没有 libraries 字段", parsed.reasonOrNull())
    }

    @Test
    fun profileWithoutMainClassGivesReason() {
        val parsed = parseLegacyFabricProfile("""{"id":"x","libraries":[{"name":"a:b:1"}]}""", "1.12.2", "0.16.14")
        assertNull(parsed.getOrNull())
        assertEquals("Legacy Fabric profile json 里没有 mainClass 字段", parsed.reasonOrNull())
    }

    @Test
    fun brokenProfileGivesReason() {
        val parsed = parseLegacyFabricProfile("<html>502</html>", "1.12.2", "0.16.14")
        assertNull(parsed.getOrNull())
        assertTrue(parsed.reasonOrNull()!!.startsWith("Legacy Fabric profile json 解析失败："))
    }

    // ---- 版本号命名 ----

    @Test
    fun versionIdKeepsLegacyInName() {
        // 与主线 Fabric 的 1.12.2-fabric-0.16.14 必须不同名，否则两份 json 互相覆盖。
        assertEquals("1.12.2-legacyfabric-0.16.14", LegacyFabricMeta.versionId("1.12.2", "0.16.14"))
        assertEquals("Legacy Fabric 0.16.14 / 1.12.2", LegacyFabricMeta.displayName("1.12.2", "0.16.14"))
        assertTrue(LegacyFabricMeta.versionId("1.12.2", "0.16.14") != FabricMeta.versionId("1.12.2", "0.16.14"))
    }

    @Test
    fun loaderVersionOnlyFromOurOwnId() {
        assertEquals("0.16.14", LegacyFabricMeta.loaderVersionFromId("1.12.2-legacyfabric-0.16.14"))
        // 官方 profile 的 id 与主线 Fabric 逐字同形，认了就会把主线的目录当 Legacy 的。
        assertNull(LegacyFabricMeta.loaderVersionFromId("fabric-loader-0.16.14-1.12.2"))
        assertNull(LegacyFabricMeta.loaderVersionFromId("1.12.2-fabric-0.16.14"))
        assertNull(LegacyFabricMeta.loaderVersionFromId("1.12.2"))
    }

    // ---- maven 归属 ----

    @Test
    fun legacyGroupWithoutUrlFallsBackToLegacyMaven() {
        val library = library("""{"name":"net.legacyfabric:intermediary:1.12.2"}""")
        assertEquals(
            "net/legacyfabric/intermediary/1.12.2/intermediary-1.12.2.jar",
            FabricLibraries.jarPath(library),
        )
        // 落 Mojang 兜底会 404：intermediary 只在 maven.legacyfabric.net 上。
        assertEquals(
            "https://maven.legacyfabric.net/net/legacyfabric/intermediary/1.12.2/intermediary-1.12.2.jar",
            FabricLibraries.jarUrl(library),
        )
    }

    @Test
    fun mainlineFabricGroupStillGoesToFabricMaven() {
        // 加了 legacyfabric 那一支以后，主线这边的兜底不能跟着变。
        val library = library("""{"name":"net.fabricmc:fabric-loader:0.16.14"}""")
        assertEquals(
            "https://maven.fabricmc.net/net/fabricmc/fabric-loader/0.16.14/fabric-loader-0.16.14.jar",
            FabricLibraries.jarUrl(library),
        )
    }

    @Test
    fun declaredUrlWinsOverGroupFallback() {
        // profile json 里每个库都自带 url，正常走不到组兜底那条分支。
        val library = library(
            """{"name":"net.legacyfabric:intermediary:1.12.2","url":"https://maven.legacyfabric.net/"}""",
        )
        assertEquals(
            "https://maven.legacyfabric.net/net/legacyfabric/intermediary/1.12.2/intermediary-1.12.2.jar",
            FabricLibraries.jarUrl(library),
        )
    }

    @Test
    fun lwjglPlatformNativesLandOnLegacyMaven() {
        val library = library(
            """{"name":"org.lwjgl.lwjgl:lwjgl-platform:2.9.4+legacyfabric.18","url":"https://maven.legacyfabric.net/","natives":{"linux":"natives-linux","osx":"natives-osx","windows":"natives-windows"}}""",
        )
        assertEquals(
            "org/lwjgl/lwjgl/lwjgl-platform/2.9.4+legacyfabric.18/lwjgl-platform-2.9.4+legacyfabric.18-natives-windows.jar",
            FabricLibraries.jarPath(library, OsFamily.WINDOWS),
        )
        assertEquals(
            "https://maven.legacyfabric.net/org/lwjgl/lwjgl/lwjgl-platform/2.9.4+legacyfabric.18/lwjgl-platform-2.9.4+legacyfabric.18-natives-linux.jar",
            FabricLibraries.jarUrl(library, OsFamily.LINUX),
        )
    }

    private fun library(json: String): Library =
        VersionJsonFormat.decodeFromString(Library.serializer(), json)
}
