package io.github.huang404yan.platypus.core.engine.install

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.i18n.UiText
import io.github.huang404yan.platypus.core.engine.loader.FabricMeta
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * 一种核心的「东西从哪儿来」。
 *
 * 分这个不是为了分类好看：下载一个核心要问三个问题——版本列表在哪个接口、
 * 构建号怎么填、下完拿什么校验。同一来源的这几个答案一样，不同来源完全不一样。
 * [ServerInstaller] 的 when 就是按它分派的。
 */
enum class CoreSource {
    /** Mojang 版本 json 里的 downloads.server。 */
    MOJANG,

    /** meta.fabricmc.net 现成的 server jar，不用跑安装器。 */
    FABRIC,

    /** fill.papermc.io 上的产物：Paper / Folia / Velocity / Waterfall 共用一套接口，只是 project 不同。 */
    FILL,

    /** api.purpurmc.org。 */
    PURPUR,

    /** api.leavesmc.org。 */
    LEAVES,

    /** api.mohistmc.com。 */
    MOHIST,

    /** 上游只发安装器，得跑一遍 --installServer：Forge / NeoForge。 */
    INSTALLER,
}

/**
 * 服务端的核心。
 *
 * 和客户端的 io.github.huang404yan.platypus.core.engine.instance.LoaderKind 分开列：服务端有 Paper
 * 这种客户端根本没有的东西，客户端的 QUILT / OPTIFINE 也不可能出现在服务端目录里。
 * 硬塞进同一个枚举，每个 when 都要为不存在的组合写分支。
 *
 * ## 为什么 11 种而不是文档里写的 12 种
 *
 * `docs/73` 的 G1 列了 12 种，其中 Taiyitist 这个上游**已经没有可用的下载接口**：
 * 官方域名 `taiyitistmc.top` 的 DNS 记录已不存在（2026-12-02 实测 nslookup 返回
 * `Non-existent domain`，https 一律连不上），只有 GitHub 组织还在。没有发布渠道就没有
 * 可下的 jar，加一个永远装不上的枚举成员等于给用户画一个点了会报错的按钮。
 * 所以这一版做 11 种，Taiyitist 在文档里标「做不到」并写明技术原因。
 */
enum class ServerKind(val label: String) {
    /** Mojang 版本 json 里的 downloads.server。 */
    VANILLA("Vanilla"),

    /** PaperMC 的 paperclip jar。 */
    PAPER("Paper"),

    /** Fabric 的 fabric-server-launch jar。 */
    FABRIC("Fabric"),

    /** Forge installer --installServer。 */
    FORGE("Forge"),

    /** NeoForge installer --installServer。 */
    NEOFORGE("NeoForge"),

    /** Purpur：Paper 的衍生端，插件与玩法可配置项更多。 */
    PURPUR("Purpur"),

    /** Leaves：以「还原原版行为、修掉原版卡顿」为目标的 Paper 衍生端。 */
    LEAVES("Leaves"),

    /** Folia：Paper 的多线程调度分支，区域化并行。 */
    FOLIA("Folia"),

    /** Mohist：Forge 与 Bukkit 的混合端，能同时跑模组和插件。 */
    MOHIST("Mohist"),

    /** Velocity：现代代理端，多个子服共用一个入口。 */
    VELOCITY("Velocity"),

    /** Waterfall：BungeeCord 的维护分支，老代理端的替代品。 */
    WATERFALL("Waterfall"),
    ;

    /** 这个核心的东西从哪儿来。下载与校验的整套流程都按它分派。 */
    val source: CoreSource
        get() = when (this) {
            VANILLA -> CoreSource.MOJANG
            FABRIC -> CoreSource.FABRIC
            PAPER, FOLIA, VELOCITY, WATERFALL -> CoreSource.FILL
            PURPUR -> CoreSource.PURPUR
            LEAVES -> CoreSource.LEAVES
            MOHIST -> CoreSource.MOHIST
            FORGE, NEOFORGE -> CoreSource.INSTALLER
        }

    /** fill.papermc.io 上的项目名；不属于 fill 家族的返回 null。 */
    val fillProject: String?
        get() = when (this) {
            PAPER -> "paper"
            FOLIA -> "folia"
            VELOCITY -> "velocity"
            WATERFALL -> "waterfall"
            else -> null
        }

    /** 服务端安装要不要跑安装器。这类安装必须有一个能用的 Java，不然装到一半才发现。 */
    val needsInstaller: Boolean get() = source == CoreSource.INSTALLER

    /**
     * 这是不是代理端（Velocity / Waterfall）。
     *
     * 代理端不是「一个 Minecraft 服务端」：它没有 eula.txt、不吃 `nogui`、
     * 版本号是代理自己的版本（3.4.0-SNAPSHOT），跟游戏版本无关。
     * 这三条差别决定了开服脚本与 Java 要求都得单独算，不能套服务端那一套。
     */
    val isProxy: Boolean get() = this == VELOCITY || this == WATERFALL

    /**
     * 代理端要的 Java 主版本。
     *
     * 不能套 [io.github.huang404yan.platypus.core.engine.runtime.GameJavaRules.requiredMajor]：
     * 那个函数按「1.x.y」的 x 判，拿 "3.4.0-SNAPSHOT" 去算会得出 Java 8，而 Velocity 3.x
     * 起就是 17、4.x 是 21。传错版本号的代价是用户拿到一个双击就 UnsupportedClassVersionError
     * 的脚本，报错里还看不出是启动器选错了。
     */
    fun proxyJavaMajor(proxyVersion: String): Int {
        if (this == WATERFALL) return 17
        val major = proxyVersion.trim().substringBefore('.').toIntOrNull() ?: return 17
        return if (major >= 4) 21 else 17
    }

    /**
     * 给人看的内核名：[label] 是品牌名，原版例外 —— 中文叫「原版」、英文叫 Vanilla，
     * 所以这一格得跟着界面语言走，不能把 label 直接摆到界面上。
     */
    fun labelOf(strings: UiStrings = UiStringsZhCn): String =
        if (this == VANILLA) strings[UiText.INSTANCE_LOADER_VANILLA] else label
}

/**
 * 一次服务端安装要装什么。
 *
 * [loaderVersion] 对不同核心含义不同：Paper / Folia / Velocity / Waterfall 是构建号（196）、
 * Purpur 是构建号、Leaves 与 Mohist 也是构建号、Fabric 是 loader 版本、
 * Forge / NeoForge 是加载器版本。留空则由安装器自己挑推荐版。
 */
data class ServerLoader(
    val kind: ServerKind = ServerKind.VANILLA,
    val loaderVersion: String? = null,
) {
    companion object {
        val Vanilla: ServerLoader = ServerLoader(ServerKind.VANILLA)
    }
}

/** 一个可以下的服务端产物。四种来源最后都折成这一种形状。 */
data class CoreBuild(
    /** 构建号。Purpur / Leaves / Mohist 是数字，fill 家族的也是数字；解析不出来时是 -1。 */
    val id: Int,
    val channel: String,
    val fileName: String,
    val url: String,
    /** fill 与 Leaves 给 sha256；Mohist 也给；Purpur 只给 md5。空串表示上游没给。 */
    val sha256: String,
    /** Purpur 只发 md5，单独一格；别的来源是空串。 */
    val md5: String,
    val size: Long,
) {
    /** 给人看的：构建 196（STABLE）。 */
    val label: String get() = if (channel.isBlank()) "构建 " + id else "构建 " + id + "（" + channel + "）"
}

/**
 * fill.papermc.io 的下载接口。Paper / Folia / Velocity / Waterfall 四个项目共用。
 *
 * 注意这里的域名是 fill.papermc.io：老文档里的 api.papermc.io/v2 已经整站 410 Gone，
 * api.papermc.io/v3 返回 403 Endpoint Unsupported。2026-11 实测只有 fill 这套能用。
 */
object FillMeta {

    /** fill 的接口根（带 /v3）。空壳发布包里是用户填的镜像根 + /v3。 */
    val BASE_URL: String get() = Endpoints.join(Endpoints.paper(), "/v3")

    /** GET 这个地址拿到某个项目某个游戏版本的所有构建（新的在前）。 */
    fun buildsUrl(project: String, gameVersion: String): String =
        Endpoints.join(
            BASE_URL,
            "/projects/" + project.trim() + "/versions/" + gameVersion.trim() + "/builds",
        )

    /**
     * 解析构建列表。
     *
     * 每一项长这样（只留我们用的字段）：
     * {"id":196,"channel":"STABLE","downloads":{
     *    "server:default":{"name":"paper-1.20.1-196.jar",
     *       "checksums":{"sha256":"234a..."},"size":43230582,"url":"https://fill-data..."}}}
     *
     * 只认 server:default：server:mojang 是喂给别的工具的原始产物，不是能直接开的 jar。
     */
    fun parseBuilds(text: String): List<CoreBuild> {
        if (text.isBlank()) return emptyList()
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull()
        val array = root as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val id = (obj["id"] as? JsonPrimitive)?.content?.toIntOrNull() ?: return@mapNotNull null
            val downloads = (obj["downloads"] as? JsonObject) ?: return@mapNotNull null
            val server = (downloads["server:default"] as? JsonObject) ?: return@mapNotNull null
            val url = (server["url"] as? JsonPrimitive)?.content.orEmpty()
            if (url.isBlank()) return@mapNotNull null
            val name = (server["name"] as? JsonPrimitive)?.content.orEmpty()
            val sha256 = ((server["checksums"] as? JsonObject)
                ?.get("sha256") as? JsonPrimitive)?.content.orEmpty()
            val size = (server["size"] as? JsonPrimitive)?.longOrNull ?: -1L
            CoreBuild(
                id = id,
                channel = (obj["channel"] as? JsonPrimitive)?.content.orEmpty().ifBlank { "STABLE" },
                fileName = name.ifBlank { "core-" + id + ".jar" },
                url = url,
                sha256 = sha256,
                md5 = "",
                size = size,
            )
        }
    }

    /** 最新的一个构建；列表是新的在前，但这里按 id 兜底，免得哪天顺序变了装到旧版。 */
    fun latest(builds: List<CoreBuild>): CoreBuild? = builds.maxByOrNull { it.id }
}

/**
 * Purpur 的下载接口。
 *
 * 形状与 fill 完全不同：版本列表在 `/v2/purpur`，某个版本的构建在 `/v2/purpur/<版本>`
 * （只有 latest 与 all 两个字段，没有文件名也没有校验值），下载地址是
 * `/v2/purpur/<版本>/<构建>/download`（靠 302 或 content-disposition 给文件名）。
 * 校验值要单独问 `/v2/purpur/<版本>/<构建>`，那里只有 md5 —— 上游没发 sha256，
 * 这不是我们漏了，是数据源就没有。
 */
object PurpurMeta {

    val BASE_URL: String get() = Endpoints.join(Endpoints.purpur(), "/v2/purpur")

    /** GET 这个地址拿到某个游戏版本的构建号列表。 */
    fun buildsUrl(gameVersion: String): String =
        Endpoints.join(BASE_URL, "/" + gameVersion.trim())

    /** 某一个构建的详情地址，里面才有 md5。 */
    fun buildDetailUrl(gameVersion: String, build: Int): String =
        Endpoints.join(buildsUrl(gameVersion), "/" + build)

    /** 构建的下载地址；服务器会 302 到真正的文件。 */
    fun downloadUrl(gameVersion: String, build: Int): String =
        Endpoints.join(buildsUrl(gameVersion), "/" + build + "/download")

    /**
     * 解析构建号列表。
     *
     * 返回的形状是 `{"builds":{"latest":"2062","all":["1991",...,"2062"]}}`。
     * 文件名与大小这里都拿不到，由下载那一步从响应头补。
     */
    fun parseBuilds(text: String, gameVersion: String): List<CoreBuild> {
        if (text.isBlank()) return emptyList()
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject
            ?: return emptyList()
        val builds = root["builds"] as? JsonObject ?: return emptyList()
        val all = builds["all"] as? JsonArray ?: return emptyList()
        return all.mapNotNull { element ->
            val id = (element as? JsonPrimitive)?.content?.toIntOrNull() ?: return@mapNotNull null
            CoreBuild(
                id = id,
                channel = "",
                fileName = "purpur-" + gameVersion.trim() + "-" + id + ".jar",
                url = downloadUrl(gameVersion, id),
                sha256 = "",
                md5 = "",
                size = -1L,
            )
        }
    }

    /** 解析构建详情里的 md5。拿不到返回空串（上游字段改名时不该崩，只是退化成不校验）。 */
    fun parseMd5(text: String): String {
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject
            ?: return ""
        return (root["md5"] as? JsonPrimitive)?.content.orEmpty().trim()
    }

    /** 最新的一个构建：latest 字段优先，没有就取 all 里最大的。 */
    fun latest(builds: List<CoreBuild>): CoreBuild? = builds.maxByOrNull { it.id }
}

/**
 * Leaves 的下载接口。
 *
 * 形状照搬 PaperMC 的 v2：`/v2/projects/<项目>/versions/<版本>/builds` 给数组，
 * 每项带 `downloads.application.sha256`，下载地址是
 * `/v2/projects/<项目>/versions/<版本>/builds/<构建>/downloads/<文件名>`（302 到 GitHub Releases）。
 * 好处是有 sha256，校验跟 fill 家族一样强。
 */
object LeavesMeta {

    val BASE_URL: String get() = Endpoints.join(Endpoints.leaves(), "/v2/projects/leaves")

    fun buildsUrl(gameVersion: String): String =
        Endpoints.join(BASE_URL, "/versions/" + gameVersion.trim() + "/builds")

    fun downloadUrl(gameVersion: String, build: Int, fileName: String): String =
        Endpoints.join(
            buildsUrl(gameVersion),
            "/" + build + "/downloads/" + fileName.trim(),
        )

    /** 解析构建列表。downloads.application 缺了就跳过这一项——没文件名就没法拼下载地址。 */
    fun parseBuilds(text: String, gameVersion: String): List<CoreBuild> {
        if (text.isBlank()) return emptyList()
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull()
        val array = root as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val id = (obj["build"] as? JsonPrimitive)?.content?.toIntOrNull() ?: return@mapNotNull null
            val downloads = (obj["downloads"] as? JsonObject) ?: return@mapNotNull null
            val app = (downloads["application"] as? JsonObject) ?: return@mapNotNull null
            val name = (app["name"] as? JsonPrimitive)?.content.orEmpty()
            if (name.isBlank()) return@mapNotNull null
            CoreBuild(
                id = id,
                channel = (obj["channel"] as? JsonPrimitive)?.content.orEmpty(),
                fileName = name,
                url = downloadUrl(gameVersion, id, name),
                sha256 = (app["sha256"] as? JsonPrimitive)?.content.orEmpty(),
                md5 = "",
                size = -1L,
            )
        }
    }

    fun latest(builds: List<CoreBuild>): CoreBuild? = builds.maxByOrNull { it.id }
}

/**
 * Mohist 的下载接口。
 *
 * 老地址 `mohistmc.com/api/v2/...` 已经整站 410，响应体里直接写着
 * 「This API was removed. Use https://api.mohistmc.com instead」。新接口的路径不带 /api：
 * `/project/<项目>/versions`、`/project/<项目>/<版本>/builds/latest`，
 * 下载是 `/project/<项目>/<版本>/builds/latest/download`（302 到构建站）。
 * 构建详情里有 file_sha256，校验够用。
 */
object MohistMeta {

    val BASE_URL: String get() = Endpoints.join(Endpoints.mohist(), "/project/mohist")

    /** 某个游戏版本的构建列表（新的在前）。 */
    fun buildsUrl(gameVersion: String): String =
        Endpoints.join(BASE_URL, "/" + gameVersion.trim() + "/builds")

    fun latestBuildUrl(gameVersion: String): String = Endpoints.join(buildsUrl(gameVersion), "/latest")

    fun latestDownloadUrl(gameVersion: String): String =
        Endpoints.join(buildsUrl(gameVersion), "/latest/download")

    /**
     * 解析构建列表。
     *
     * 每项形如 `{"id":1003,"file_sha256":"7c50...","build_date":"...","commit":{...}}`。
     * Mohist 是 Forge 与 Bukkit 的混合端，构建里还带 forge 与 neoforge 两个版本号，
     * 这里只取 id 与 sha256 —— 加载器版本由用户自己填，或者留空用最新的。
     */
    fun parseBuilds(text: String, gameVersion: String): List<CoreBuild> {
        if (text.isBlank()) return emptyList()
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull()
        val array = root as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val id = (obj["id"] as? JsonPrimitive)?.content?.toIntOrNull() ?: return@mapNotNull null
            CoreBuild(
                id = id,
                channel = "",
                fileName = "mohist-" + gameVersion.trim() + "-" + id + ".jar",
                url = Endpoints.join(buildsUrl(gameVersion), "/" + id + "/download"),
                sha256 = (obj["file_sha256"] as? JsonPrimitive)?.content.orEmpty(),
                md5 = "",
                size = -1L,
            )
        }
    }

    /**
     * 解析 latest 详情：`{"id":1003,"file_sha256":"..."}`。
     *
     * latest 是个对象而不是数组，跟列表接口形状不一样，所以单独一个函数。
     */
    fun parseLatest(text: String, gameVersion: String): CoreBuild? {
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject
            ?: return null
        val id = (root["id"] as? JsonPrimitive)?.content?.toIntOrNull() ?: return null
        return CoreBuild(
            id = id,
            channel = "",
            fileName = "mohist-" + gameVersion.trim() + "-" + id + ".jar",
            url = latestDownloadUrl(gameVersion),
            sha256 = (root["file_sha256"] as? JsonPrimitive)?.content.orEmpty(),
            md5 = "",
            size = -1L,
        )
    }

    fun latest(builds: List<CoreBuild>): CoreBuild? = builds.maxByOrNull { it.id }
}

/**
 * Fabric 的服务端。
 *
 * Fabric 不用跑安装器：meta 直接给一个可启动的 server jar（内部就是 launcher + 依赖）。
 * 缺点是这个地址必须带 installer 版本，少一段就是 404：
 * /v2/versions/loader/<游戏>/<loader>/<installer>/server/jar
 */
object FabricServer {

    /** GET 这个地址拿到 installer 版本列表，第一项通常就是最新稳定版。 */
    fun installerListUrl(): String = Endpoints.join(FabricMeta.BASE_URL, "/v2/versions/installer")

    /** 解析 installer 版本列表，取最新稳定版。解析不出来返回 null（让调用方报「元数据形状变了」）。 */
    fun parseInstallerVersion(text: String): String? {
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull()
        val array = root as? JsonArray ?: return null
        val items = array.mapNotNull { it as? JsonObject }
        val stable = items.firstOrNull { (it["stable"] as? JsonPrimitive)?.content == "true" }
        val picked = stable ?: items.firstOrNull() ?: return null
        return (picked["version"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
    }

    /** 可直接启动的 Fabric 服务端 jar。 */
    fun serverJarUrl(gameVersion: String, loaderVersion: String, installerVersion: String): String =
        Endpoints.join(
            FabricMeta.BASE_URL,
            "/v2/versions/loader/" + gameVersion.trim() + "/" +
                loaderVersion.trim() + "/" + installerVersion.trim() + "/server/jar",
        )

    /** 缓存用的文件名：换 loader 版本不会互相覆盖。 */
    fun serverJarName(gameVersion: String, loaderVersion: String): String =
        "fabric-server-" + gameVersion.trim() + "-" + loaderVersion.trim() + ".jar"
}