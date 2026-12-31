package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.engine.i18n.LauncherLanguage
import io.github.huang404yan.platypus.core.engine.i18n.UiTexts
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerKindsTest {

    private val paperJson = """
        [
          {"id":196,"channel":"STABLE","downloads":{
            "server:mojang":{"name":"mojang.jar","url":"https://fill-data/mojang.jar",
              "checksums":{"sha256":"aaa"},"size":1},
            "server:default":{"name":"paper-1.20.1-196.jar",
              "url":"https://fill-data/paper-196.jar",
              "checksums":{"sha256":"234a9b"},"size":43230582}},
           "commits":[]},
          {"id":195,"channel":"STABLE","downloads":{
            "server:default":{"name":"paper-1.20.1-195.jar",
              "url":"https://fill-data/paper-195.jar",
              "checksums":{"sha256":"ffff"},"size":43200000}}}
        ]
    """.trimIndent()

    @Test
    fun `Paper 的构建列表能解析出文件名地址与 sha256`() {
        val builds = FillMeta.parseBuilds(paperJson)
        assertEquals(2, builds.size)
        assertEquals(196, builds[0].id)
        assertEquals("paper-1.20.1-196.jar", builds[0].fileName)
        assertEquals("https://fill-data/paper-196.jar", builds[0].url)
        assertEquals("234a9b", builds[0].sha256)
        assertEquals(43230582L, builds[0].size)
    }

    @Test
    fun `Paper 只认 server default 不拿 mojang 那份`() {
        val build = FillMeta.parseBuilds(paperJson).first()
        // server:mojang 是喂给别的工具的原始产物，拿错了开不起来
        assertEquals("https://fill-data/paper-196.jar", build.url)
        assertFalse(build.url.contains("mojang"))
    }

    @Test
    fun `Paper 取最新构建时按 id 而不是数组顺序`() {
        val builds = FillMeta.parseBuilds(paperJson)
        assertEquals(196, FillMeta.latest(builds)?.id)
        // 顺序反过来也应该是 196
        assertEquals(196, FillMeta.latest(builds.reversed())?.id)
    }

    @Test
    fun `Paper 的空响应当作没有构建而不是崩掉`() {
        assertTrue(FillMeta.parseBuilds("").isEmpty())
        assertTrue(FillMeta.parseBuilds("not json").isEmpty())
        assertTrue(FillMeta.parseBuilds("{}").isEmpty())
        assertNull(FillMeta.latest(emptyList()))
    }

    @Test
    fun `Paper 的构建地址用 fill 而不是已经下线的 api`() {
        val url = FillMeta.buildsUrl("paper", "1.20.1")
        assertEquals("https://fill.papermc.io/v3/projects/paper/versions/1.20.1/builds", url)
        assertFalse(url.contains("api.papermc.io"))
    }

    @Test
    fun `Paper 缺 checksums 也不丢掉这一项`() {
        val json = """[{"id":7,"downloads":{"server:default":{"name":"p.jar","url":"https://x/p.jar"}}}]"""
        val build = FillMeta.parseBuilds(json).single()
        assertEquals(7, build.id)
        assertEquals("", build.sha256)
        assertEquals(-1L, build.size)
    }

    @Test
    fun `Purpur 的列表只有构建号 文件名与地址得自己拼`() {
        // 上游只回 {"builds":{"latest":"2062","all":["2061","2062"]}}，没有文件名也没有校验值
        val json = "{\"builds\":{\"latest\":\"2062\",\"all\":[\"2061\",\"2062\"]}}"
        val builds = PurpurMeta.parseBuilds(json, "1.20.1")
        assertEquals(2, builds.size)
        assertEquals(2062, builds.maxByOrNull { it.id }?.id)
        assertEquals("purpur-1.20.1-2061.jar", builds[0].fileName)
        assertEquals(
            "https://api.purpurmc.org/v2/purpur/1.20.1/2061/download",
            builds[0].url,
        )
        assertEquals("", builds[0].sha256, "Purpur 不发 sha256，别假装有")
        assertEquals(-1L, builds[0].size, "大小也没给，别填 0 冒充")
    }

    @Test
    fun `Purpur 列表对 404 文本与空构建返回空列表`() {
        // 版本不被 Purpur 支持时上游回 404 错误体；不是 JSON 就该给空列表，由上层说清原因。
        assertTrue(PurpurMeta.parseBuilds("{\"error\":\"version not found\"}", "1.6.4").isEmpty())
        assertTrue(PurpurMeta.parseBuilds("Not Found", "1.6.4").isEmpty())
        // 版本存在但一个构建都没有：同样空。
        assertTrue(PurpurMeta.parseBuilds("{\"builds\":{\"latest\":\"0\",\"all\":[]}}", "1.20.1").isEmpty())
        // builds 字段缺失（上游改版）：退化成空，不崩。
        assertTrue(PurpurMeta.parseBuilds("{}", "1.20.1").isEmpty())
    }

    @Test
    fun `Purpur 的 md5 在构建详情里 单独解析`() {
        assertEquals("0c1d2f", PurpurMeta.parseMd5("{\"md5\":\"0c1d2f\"}"))
        assertEquals("", PurpurMeta.parseMd5("not json"), "字段丢了就退化成不校验，不能崩")
        assertEquals("", PurpurMeta.parseMd5("{\"project\":\"purpur\"}"))
        assertEquals(
            "https://api.purpurmc.org/v2/purpur/1.20.1/2062",
            PurpurMeta.buildDetailUrl("1.20.1", 2062),
        )
    }

    @Test
    fun `Leaves 的构建号在 build 字段 文件名与 sha256 在 downloads application 里`() {
        val json = "[{\"build\":4,\"channel\":\"default\",\"downloads\":{" +
            "\"application\":{\"name\":\"leaves-1.21.4-4.jar\",\"sha256\":\"aa11\"}}}]"
        val build = LeavesMeta.parseBuilds(json, "1.21.4").single()
        assertEquals(4, build.id)
        assertEquals("leaves-1.21.4-4.jar", build.fileName)
        assertEquals("aa11", build.sha256)
        assertEquals(
            "https://api.leavesmc.org/v2/projects/leaves/versions/1.21.4/builds/4/downloads/leaves-1.21.4-4.jar",
            build.url,
        )
        // 没有 downloads.application 就没文件名，拼不出地址，这一项直接跳过
        assertTrue(LeavesMeta.parseBuilds("[{\"build\":5}]", "1.21.4").isEmpty())
    }

    @Test
    fun `Mohist 的列表用 id 与 file_sha256 而 latest 是个对象不是数组`() {
        val list = MohistMeta.parseBuilds("[{\"id\":1003,\"file_sha256\":\"7c50\"}]", "1.20.1").single()
        assertEquals(1003, list.id)
        assertEquals("7c50", list.sha256)
        assertEquals("https://api.mohistmc.com/project/mohist/1.20.1/builds/1003/download", list.url)

        val latest = MohistMeta.parseLatest("{\"id\":1004,\"file_sha256\":\"beef\"}", "1.20.1")
        assertEquals(1004, latest?.id)
        assertEquals("beef", latest?.sha256)
        // latest 的下载地址是固定的那一条，不带构建号
        assertEquals("https://api.mohistmc.com/project/mohist/1.20.1/builds/latest/download", latest?.url)
        assertNull(MohistMeta.parseLatest("[]", "1.20.1"), "对象接口拿到数组就当没有")
    }

    @Test
    fun `每种核心按东西从哪儿来分派 而不是按名字`() {
        assertEquals(CoreSource.FILL, ServerKind.PAPER.source)
        assertEquals(CoreSource.FILL, ServerKind.FOLIA.source)
        assertEquals(CoreSource.FILL, ServerKind.VELOCITY.source, "Velocity 也走 fill，只是项目名不同")
        assertEquals(CoreSource.FILL, ServerKind.WATERFALL.source)
        assertEquals(CoreSource.PURPUR, ServerKind.PURPUR.source)
        assertEquals(CoreSource.LEAVES, ServerKind.LEAVES.source)
        assertEquals(CoreSource.MOHIST, ServerKind.MOHIST.source)
        assertEquals(CoreSource.MOJANG, ServerKind.VANILLA.source)
        assertEquals(CoreSource.FABRIC, ServerKind.FABRIC.source)
        assertEquals(CoreSource.INSTALLER, ServerKind.FORGE.source)
        assertEquals(CoreSource.INSTALLER, ServerKind.NEOFORGE.source)
    }

    @Test
    fun `只有 fill 家族有项目名`() {
        assertEquals("velocity", ServerKind.VELOCITY.fillProject)
        assertEquals("waterfall", ServerKind.WATERFALL.fillProject)
        assertNull(ServerKind.PURPUR.fillProject, "Purpur 自己的接口，不该走 fill")
        assertNull(ServerKind.MOHIST.fillProject)
        assertNull(ServerKind.VANILLA.fillProject)
    }

    @Test
    fun `代理端要的 Java 版本按代理版本算 不按游戏版本算`() {
        // GameJavaRules 拿 "3.4.0-SNAPSHOT" 去算会得出 Java 8，那是错的
        assertEquals(17, ServerKind.VELOCITY.proxyJavaMajor("3.4.0-SNAPSHOT"))
        assertEquals(21, ServerKind.VELOCITY.proxyJavaMajor("4.0.0-SNAPSHOT"))
        assertEquals(17, ServerKind.WATERFALL.proxyJavaMajor("1.20"), "Waterfall 只支持 17")
        assertEquals(17, ServerKind.VELOCITY.proxyJavaMajor("garbage"), "认不出就按 17，别崩")
        assertTrue(ServerKind.VELOCITY.isProxy)
        assertTrue(ServerKind.WATERFALL.isProxy)
        assertFalse(ServerKind.PAPER.isProxy)
        assertFalse(ServerKind.FOLIA.isProxy, "Folia 是服务端，它要 nogui 也要 eula")
    }

    @Test
    fun `Fabric 的 installer 版本取最新的稳定版`() {
        val json = """[
            {"version":"1.2.0","stable":false},
            {"version":"1.1.2","stable":true},
            {"version":"1.0.1","stable":true}
        ]"""
        assertEquals("1.1.2", FabricServer.parseInstallerVersion(json))
    }

    @Test
    fun `Fabric 没有标注 stable 时退回第一项`() {
        val json = """[{"version":"9.9.9"}]"""
        assertEquals("9.9.9", FabricServer.parseInstallerVersion(json))
        assertNull(FabricServer.parseInstallerVersion("garbage"))
        assertNull(FabricServer.parseInstallerVersion("[]"))
    }

    @Test
    fun `Fabric 的服务端地址必须带 installer 版本`() {
        val url = FabricServer.serverJarUrl("1.20.1", "0.15.11", "1.1.2")
        assertEquals(
            "https://meta.fabricmc.net/v2/versions/loader/1.20.1/0.15.11/1.1.2/server/jar",
            url,
        )
        assertEquals(1, url.split("/server/jar").size - 1, "只会出现一个 server/jar")
    }

    @Test
    fun `Fabric 服务端 jar 的文件名带上游戏与加载器版本`() {
        assertEquals("fabric-server-1.20.1-0.15.11.jar", FabricServer.serverJarName("1.20.1", "0.15.11"))
    }

    @Test
    fun `只有 Forge 与 NeoForge 需要跑安装器`() {
        assertTrue(ServerKind.FORGE.needsInstaller)
        assertTrue(ServerKind.NEOFORGE.needsInstaller)
        assertFalse(ServerKind.VANILLA.needsInstaller)
        assertFalse(ServerKind.PAPER.needsInstaller)
        assertFalse(ServerKind.FABRIC.needsInstaller)
    }

    @Test
    fun `默认的服务端加载器是原版`() {
        assertEquals(ServerKind.VANILLA, ServerLoader.Vanilla.kind)
        assertNull(ServerLoader.Vanilla.loaderVersion)
        assertEquals(ServerKind.VANILLA, ServerLoader().kind)
    }

    @Test
    fun `每种服务端都有不重复的显示名`() {
        val labels = ServerKind.entries.map { it.label }
        assertEquals(labels.size, labels.distinct().size, "显示名不能重复")
        assertTrue(labels.all { it.isNotBlank() })
    }

    @Test
    fun `原版的显示名跟着界面语言走`() {
        val zh = UiTexts.of(LauncherLanguage.ZH_CN)
        val en = UiTexts.of(LauncherLanguage.EN_US)
        assertEquals("原版", ServerKind.VANILLA.labelOf(zh))
        assertEquals("Vanilla", ServerKind.VANILLA.labelOf(en))
        // 品牌名不翻译：换语言只动原版那一格。
        ServerKind.entries.filter { it != ServerKind.VANILLA }.forEach {
            assertEquals(it.label, it.labelOf(zh))
            assertEquals(it.label, it.labelOf(en))
        }
    }
}
