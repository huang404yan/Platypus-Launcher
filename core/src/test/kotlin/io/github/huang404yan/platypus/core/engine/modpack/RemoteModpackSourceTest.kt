package io.github.huang404yan.platypus.core.engine.modpack

import io.github.huang404yan.platypus.core.contract.LoaderKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * FTB 与 Technic 两个平台客户端的解析部分。
 *
 * 联网那几段（search / versionsOf / manifest）不发真请求 —— 它们的正确性靠真机走一遍，
 * 单测只锁住「怎么拼落盘路径」「哪个字段算客户端不需要」「哪个版本算最新」这类纯逻辑，
 * 否则测试会因为平台抖动而红。
 *
 * 所有 JSON 都是照实测响应手写的片段：字段名、嵌套层次、那几个反直觉的值（path 是目录、
 * released 是秒、builds 顺序不可靠）都保持原样，改代码时这段能立刻报错。
 */
class RemoteModpackSourceTest {

    // ------------------------------------------------------------ FTB

    @Test
    fun `FTB 的包 id 列表是数字数组`() {
        val ids = FtbModpacks.parseIds("""{"status":"success","total":3,"packs":[135,134,119]}""")
        assertEquals(listOf("135", "134", "119"), ids)
    }

    @Test
    fun `FTB 列表读不出来时给空列表而不是抛`() {
        assertTrue(FtbModpacks.parseIds("""{"status":"error"}""").isEmpty())
        assertTrue(FtbModpacks.parseIds("not json").isEmpty())
    }

    @Test
    fun `FTB 的文件路径要把目录和文件名拼起来`() {
        // 实测 path 是目录（./mods、./config/ars_nouveau）且不带末尾斜杠，name 才是文件名。
        assertEquals("mods/jei.jar", FtbModpacks.joinDir("./mods", "jei.jar"))
        assertEquals("config/ars_nouveau/1.snbt", FtbModpacks.joinDir("./config/ars_nouveau", "1.snbt"))
    }

    @Test
    fun `FTB 根目录的文件不该拼出绝对路径`() {
        // 少数条目 path 是 ./（包根），拼错会得到 /a.txt，落盘时被当成盘符根。
        assertEquals("a.txt", FtbModpacks.joinDir("./", "a.txt"))
        assertEquals("a.txt", FtbModpacks.joinDir(".", "a.txt"))
        assertEquals("a.txt", FtbModpacks.joinDir("", "a.txt"))
    }

    @Test
    fun `FTB 的目录分隔符统一成斜杠`() {
        assertEquals("mods/x.jar", FtbModpacks.joinDir(".\\mods\\", "x.jar"))
    }

    @Test
    fun `FTB 服务端专用的文件跳过，客户端专用的照装`() {
        // clientonly=false 只表示「没写」，实测 1026 条里 1009 条都是 false，不能拿它当过滤条件。
        val json = """
            {
              "id": "77",
              "files": [
                {"path":"./mods","name":"keep.jar","url":"https://files.example/keep.jar","sha1":"aa","size":10,"clientonly":false,"serveronly":false},
                {"path":"./mods","name":"serveronly.jar","url":"https://files.example/s.jar","sha1":"bb","size":11,"clientonly":true,"serveronly":true},
                {"path":"./","name":"drop.jar","url":"https://files.example/d.jar","serveronly":"true"}
              ]
            }
        """.trimIndent()
        val manifest = assertNotNull(FtbModpacks.parseManifest(json, "示例包", "77"))
        assertEquals(listOf("mods/keep.jar"), manifest.files.map { it.path })
        assertEquals(ModpackKind.FTB, manifest.kind)
        assertTrue(manifest.warnings.any { it.contains("服务端专用") })
    }

    @Test
    fun `FTB 的清单带上 sha1 大小与镜像`() {
        val json = """
            {"files":[{"path":"./mods","name":"a.jar","url":"https://files.example/a.jar",
             "sha1":"0123456789abcdef0123456789abcdef01234567","size":1234,
             "mirrors":["https://mirror.example/a.jar",""]}]}
        """.trimIndent()
        val manifest = assertNotNull(FtbModpacks.parseManifest(json, "包", "1"))
        val file = manifest.files.single()
        assertEquals("0123456789abcdef0123456789abcdef01234567", file.sha1)
        assertEquals(1234L, file.size)
        // 空的镜像地址没有意义，留着会让下载器去连一个空串。
        assertEquals(listOf("https://mirror.example/a.jar"), file.mirrors)
    }

    @Test
    fun `FTB 的清单读不出目标游戏版本时留一条警告`() {
        val json = """{"files":[{"path":"./mods","name":"a.jar","url":"https://x/a.jar"}]}"""
        val manifest = assertNotNull(FtbModpacks.parseManifest(json, "包", "1"))
        assertEquals("", manifest.gameVersion)
        assertTrue(manifest.warnings.any { it.contains("目标游戏版本") })
    }

    @Test
    fun `FTB 的清单是空的就返回 null`() {
        assertNull(FtbModpacks.parseManifest("""{"files":[]}""", "包", "1"))
        assertNull(FtbModpacks.parseManifest("""{"files":[{"path":"./mods","name":"a.jar"}]}""", "包", "1"))
    }

    @Test
    fun `FTB 的发布时间是秒，要换成毫秒`() {
        // 实测 released=1696353509，直接当毫秒就是 1970 年。
        val json = """
            {"id":119,"name":"示例包","slug":"demo","synopsis":"简介",
             "installs":123456,
             "art":[{"url":"https://cdn.example/logo.png","type":"square"}],
             "tags":[{"id":1,"name":"Tech"}],
             "authors":[{"name":"FTB Team","type":"team"}],
             "versions":[{"id":"77","name":"1.0.0","released":1696353509,
               "targets":[{"type":"minecraft","version":"1.20.1"},
                          {"type":"modloader","name":"neoforge","version":"47.1.76"}]}]}
        """.trimIndent()
        val pack = assertNotNull(FtbModpacks.parsePack(json))
        assertEquals("示例包", pack.name)
        assertEquals("https://cdn.example/logo.png", pack.iconUrl)
        assertEquals(123456L, pack.installs)
        val version = pack.versions.single()
        assertEquals(1696353509000L, version.released)
        assertEquals("1.20.1", version.gameVersion)
        assertEquals(LoaderKind.NEOFORGE, version.loader)
        assertEquals("47.1.76", version.loaderVersion)
    }

    @Test
    fun `FTB 同一个包的加载器按版本读，不缓存到包一级`() {
        // 实测 Direwolf20 1.20 第一版是 Neoforge 47.1.76，最新一版却换成了 Forge 47.4.16。
        val json = """
            {"id":119,"name":"包","versions":[
              {"id":"1","released":1690000000,"targets":[{"type":"modloader","name":"neoforge","version":"47.1.76"}]},
              {"id":"2","released":1700000000,"targets":[{"type":"modloader","name":"forge","version":"47.4.16"}]}]}
        """.trimIndent()
        val pack = assertNotNull(FtbModpacks.parsePack(json))
        assertEquals(LoaderKind.NEOFORGE, pack.versions[0].loader)
        assertEquals(LoaderKind.FORGE, pack.versions[1].loader)
    }

    @Test
    fun `FTB 没有方形封面时退回第一张图`() {
        val json = """
            {"id":1,"name":"包","art":[{"url":"https://cdn.example/a.png","type":"banner"},
              {"url":"https://cdn.example/b.png","type":"background"}]}
        """.trimIndent()
        assertEquals("https://cdn.example/a.png", assertNotNull(FtbModpacks.parsePack(json)).iconUrl)
    }

    @Test
    fun `FTB 搜索按关键词全命中，缺词的不算`() {
        val packs = listOf(
            pack("1", "Sky Factory", installs = 10),
            pack("2", "Sky Factory 4", installs = 30),
            pack("3", "Direwolf20", installs = 99),
        )
        assertEquals(
            listOf("Sky Factory 4", "Sky Factory"),
            FtbModpacks.filterAndRank(packs, "sky factory", null, LoaderKind.VANILLA, 24).map { it.title },
        )
        assertTrue(FtbModpacks.filterAndRank(packs, "sky direwolf", null, LoaderKind.VANILLA, 24).isEmpty())
    }

    @Test
    fun `FTB 搜索空关键词按安装量排序`() {
        val packs = listOf(pack("1", "少", 1), pack("2", "多", 100), pack("3", "中", 50))
        assertEquals(
            listOf("多", "中", "少"),
            FtbModpacks.filterAndRank(packs, "  ", null, LoaderKind.VANILLA, 24).map { it.title },
        )
    }

    @Test
    fun `FTB 搜索按游戏版本与加载器筛`() {
        val packs = listOf(
            pack("1", "老包", 10, gameVersion = "1.12.2", loader = LoaderKind.FORGE),
            pack("2", "新包", 10, gameVersion = "1.20.1", loader = LoaderKind.NEOFORGE),
        )
        assertEquals(
            listOf("新包"),
            FtbModpacks.filterAndRank(packs, "", "1.20.1", LoaderKind.VANILLA, 24).map { it.title },
        )
        assertEquals(
            listOf("老包"),
            FtbModpacks.filterAndRank(packs, "", null, LoaderKind.FORGE, 24).map { it.title },
        )
    }

    @Test
    fun `FTB 搜索结果受条数上限约束`() {
        val packs = (1..40).map { pack(it.toString(), "包" + it, it.toLong()) }
        assertEquals(5, FtbModpacks.filterAndRank(packs, "", null, LoaderKind.VANILLA, 5).size)
    }

    @Test
    fun `FTB 的 slug 缺失时用 id 顶替`() {
        // 界面按 slug 认「正在准备哪一个」，空 slug 会让所有包看起来是同一个。
        assertEquals("119", assertNotNull(FtbModpacks.parsePack("""{"id":119,"name":"包"}""")).toProject().slug)
    }

    private fun pack(
        id: String,
        name: String,
        installs: Long = 0,
        gameVersion: String = "1.20.1",
        loader: LoaderKind = LoaderKind.FORGE,
    ) = FtbPack(
        id = id,
        name = name,
        slug = "slug-" + id,
        description = "",
        tags = emptyList(),
        authors = emptyList(),
        iconUrl = "",
        installs = installs,
        versions = listOf(
            ModpackRemoteVersion(
                id = "v" + id,
                name = "1.0",
                gameVersion = gameVersion,
                loader = loader,
                released = 0L,
            ),
        ),
    )

    // ------------------------------------------------------------ Technic

    @Test
    fun `Technic 的包列表是 slug 到显示名的映射`() {
        val json = """{"modpacks":{"hexxit":"Hexxit","tekkitmain":"Tekkit"},"mirror_url":"https://m.example/"}"""
        assertEquals(listOf("hexxit" to "Hexxit", "tekkitmain" to "Tekkit"), TechnicModpacks.parseSlugs(json))
    }

    @Test
    fun `Technic 最新版本认平台给的 recommended，不认列表末项`() {
        // 实测 hexxit 的 builds 是 […, "2.0.1c", "1.0.11"]，末项反而是旧的。
        val json = """
            {"name":"hexxit","display_name":"Hexxit","recommended":"1.0.11","latest":"1.0.11",
             "builds":["1.0.0","2.0.1c","1.0.11"]}
        """.trimIndent()
        val detail = assertNotNull(TechnicModpacks.parseDetail(json))
        assertEquals("1.0.11", detail.recommended)
        assertEquals("Hexxit", detail.displayName)
        assertEquals(3, detail.builds.size)
    }

    @Test
    fun `Technic 没有 recommended 时退回 latest`() {
        val json = """{"name":"x","display_name":"X","recommended":"","latest":"3.0","builds":["1.0","3.0"]}"""
        assertEquals("3.0", assertNotNull(TechnicModpacks.parseDetail(json)).latest)
    }

    @Test
    fun `Technic 的清单只给 MD5，不当成 sha1 传下去`() {
        val json = """
            {"minecraft":"1.5.2","forge":null,"java":"","memory":0,
             "mods":[{"name":"armorbar","version":"v0.7.1","md5":"f323a8d582302ea0abd615a223f8a68b",
               "url":"https://mirror.example/mods/armorbar/armorbar-v0.7.1.zip","filesize":24143}]}
        """.trimIndent()
        val manifest = assertNotNull(TechnicModpacks.parseManifest(json, "hexxit", "1.0.11"))
        val file = manifest.files.single()
        // md5 是 32 位，塞进 sha1（40 位）会让每次校验都失败。
        assertNull(file.sha1)
        assertEquals("mods/armorbar-v0.7.1.zip", file.path)
        assertEquals(24143L, file.size)
        assertEquals("1.5.2", manifest.gameVersion)
        assertTrue(manifest.warnings.any { it.contains("MD5") })
    }

    @Test
    fun `Technic 老包 164 仍判 Forge 走 Forge 安装链`() {
        // Tekkit 这类 1.6.4 时代的包：平台层连加载器版本都不给，但 loader 必须是 FORGE，
        // 导入流程据此走 ForgeInstaller——不该落到 Fabric 分支。
        val json = """{"minecraft":"1.6.4","forge":null,"java":"","memory":0,
             "mods":[{"name":"a","version":"1","md5":"d41d8cd98f00b204e9800998ecf8427e",
               "url":"https://m.example/mods/a/a-1.zip","filesize":1}]}"""
        val manifest = assertNotNull(TechnicModpacks.parseManifest(json, "tekkkitmain", "1.2.0"))
        assertEquals("1.6.4", manifest.gameVersion)
        assertEquals(LoaderKind.FORGE, manifest.loader)
        assertNull(manifest.loaderVersion)
    }

    @Test
    fun `Technic 的文件落在 mods 目录下`() {
        val json = """{"minecraft":"1.7.10","mods":[{"name":"a","version":"1","url":"https://m.example/mods/a/a-1.zip","filesize":1}]}"""
        val manifest = assertNotNull(TechnicModpacks.parseManifest(json, "tekkit", "1.0"))
        assertTrue(manifest.files.single().path.startsWith("mods/"))
    }

    @Test
    fun `Technic 没给下载地址的文件被跳过并留警告`() {
        val json = """
            {"minecraft":"1.7.10","mods":[
              {"name":"a","version":"1","url":"https://m.example/a.zip","filesize":1},
              {"name":"b","version":"1","url":"","filesize":1}]}
        """.trimIndent()
        val manifest = assertNotNull(TechnicModpacks.parseManifest(json, "tekkit", "1.0"))
        assertEquals(1, manifest.files.size)
        assertTrue(manifest.warnings.any { it.contains("下载地址") })
    }

    @Test
    fun `Technic 一个能下的文件都没有就返回 null`() {
        assertNull(TechnicModpacks.parseManifest("""{"mods":[]}""", "x", "1"))
        assertNull(TechnicModpacks.parseManifest("""{"mods":[{"name":"a","url":""}]}""", "x", "1"))
    }

    @Test
    fun `Technic 的文件名从地址尾部取，忽略查询串`() {
        assertEquals("a-1.zip", TechnicModpacks.fileNameOf("https://m.example/mods/a/a-1.zip?x=1"))
        assertEquals("a-1.zip", TechnicModpacks.fileNameOf("https://m.example/mods/a/a-1.zip#frag"))
        assertEquals("", TechnicModpacks.fileNameOf("https://m.example/"))
    }
}
