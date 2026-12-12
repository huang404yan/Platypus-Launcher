package io.github.huang404yan.platypus.core.engine.loader

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.version.VersionJson
import io.github.huang404yan.platypus.core.engine.version.VersionJsonFormat
import kotlinx.serialization.Serializable

/**
 * Legacy Fabric 元数据（meta.legacyfabric.net）的解析与版本号命名。
 *
 * 与 [FabricMeta] 的关系：Legacy Fabric 是 Fabric 分出来的老版本线，接 1.13.2 及更老的游戏版本。
 * 元数据形状与 Fabric 一模一样 —— /v2/versions/loader/<游戏版本> 给 loader 列表，/profile/json 给一份
 * inheritsFrom 指回原版的版本 json。所以这份文件照着 [FabricMeta] 写，不另起一套概念；落盘与下载也直接
 * 复用 [FabricFiles] 与 [FabricLibraries]，那两个对象处理的是版本 json 与 maven 坐标，与加载器叫什么无关。
 *
 * 真正不一样的只有三处，也正是这个对象存在的理由：
 *
 * 1. **maven 在 net.legacyfabric**。intermediary 与三个老 lwjgl 从 maven.legacyfabric.net 发，不是
 *    maven.fabricmc.net。profile json 里每个库都自带 url，正常走不到兜底分支；但 [FabricLibraries.jarUrl]
 *    在 url 缺失时按 group 选仓库，那边给 net.legacyfabric 加了一支。
 * 2. **游戏版本上限是 1.13.2**。这是分家的分界：1.14 起归 Fabric 主线。挑版本时不用自己拦，清单里就没有。
 * 3. **版本目录名里带 legacyfabric 而不是 fabric**，否则与主线 Fabric 的版本目录撞名，两份 json 会互相覆盖。
 */
object LegacyFabricMeta {

    /** Legacy Fabric 元数据的根，不带末尾斜杠。空壳发布包里是用户填的镜像根。 */
    val BASE_URL: String get() = Endpoints.legacyFabricMeta()

    /** Legacy Fabric 自家 maven（带末尾斜杠）；profile json 里 url 缺省时的仓库之一。 */
    val LEGACY_MAVEN: String get() = Endpoints.dir(Endpoints.legacyFabricMaven())

    /** Legacy Fabric 生成的客户端入口类，用来判断 profile json 是否像样。 */
    const val MAIN_CLASS: String = "net.fabricmc.loader.impl.launch.knot.KnotClient"

    /** GET 这个地址拿到该游戏版本可用的 loader 列表。空壳包没填镜像根时是空串。 */
    fun loaderListUrl(gameVersion: String): String =
        Endpoints.join(BASE_URL, "/v2/versions/loader/" + gameVersion.trim())

    /** GET 这个地址拿到可直接启动的完整版本 json。空壳包没填镜像根时是空串。 */
    fun profileUrl(gameVersion: String, loaderVersion: String): String {
        val base = loaderListUrl(gameVersion)
        if (base.isEmpty()) return ""
        return base + "/" + loaderVersion.trim() + "/profile/json"
    }

    /**
     * 安装后的版本号：<原版号>-legacyfabric-<loader 版本>。
     * 例：1.12.2-legacyfabric-0.16.14
     */
    fun versionId(gameVersion: String, loaderVersion: String): String =
        gameVersion.trim() + "-legacyfabric-" + loaderVersion.trim()

    /** 展示名，用于实例名。 */
    fun displayName(gameVersion: String, loaderVersion: String): String =
        "Legacy Fabric " + loaderVersion.trim() + " / " + gameVersion.trim()

    /**
     * 从版本 id 里反解 loader 版本。
     *
     * 只认本启动器自己的写法 1.12.2-legacyfabric-0.16.14。**不认** Legacy Fabric 官方 profile
     * 的 id（fabric-loader-0.16.14-1.12.2）—— 它与主线 Fabric 官方 id 逐字相同，认了就会把主线
     * 的目录当成 Legacy 的，所以那种目录留给 [FabricMeta.loaderVersionFromId]。
     */
    fun loaderVersionFromId(versionId: String): String? =
        PatternOwn.find(versionId)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }

    // loader 版本号吃到 0.20.1 / 0.16.14-beta.1 为止，不把后面的原版号一起吞进来。
    private val PatternOwn = Regex(""".*-legacyfabric-(\d+\.\d+(?:\.\d+)?(?:[-+][0-9A-Za-z.\-]+)?)$""")
}

/** 解析结果壳；与 [FabricParse] 同形，只是名字不同，免得调用方以为拿到的是主线 Fabric 的东西。 */
sealed interface LegacyFabricParse<out T> {
    data class Ok<T>(val value: T) : LegacyFabricParse<T>
    data class Failure(val reason: String) : LegacyFabricParse<Nothing>

    fun getOrNull(): T? = (this as? Ok)?.value
    fun reasonOrNull(): String? = (this as? Failure)?.reason
}

/**
 * loader 列表里一项的 loader 对象。
 *
 * 实测 2026-12 的 1.12.2 响应与 Fabric 同构：[{"loader":{"version":"0.20.1","stable":true,
 * "build":1,"maven":"net.fabricmc:fabric-loader:0.20.1","separator":"."},"intermediary":{...},"launcherMeta":{...}}]。
 */
@Serializable
data class LegacyFabricLoaderVersion(
    val version: String = "",
    val stable: Boolean = false,
    val build: Int = -1,
    val maven: String = "",
    val separator: String = "",
) {
    fun labelOf(strings: UiStrings = UiStringsZhCn): String =
        if (version.isBlank()) strings.loaderUnknownVersion() else version
}

/** 数组项；扁平形状与包着 loader 的嵌套形状两种都吃，理由同 [FabricLoaderEntry]。 */
@Serializable
data class LegacyFabricLoaderEntry(
    val loader: LegacyFabricLoaderVersion? = null,
    val version: String = "",
    val stable: Boolean = false,
    val build: Int = -1,
    val maven: String = "",
) {
    val resolved: LegacyFabricLoaderVersion?
        get() = loader ?: if (version.isNotBlank()) {
            LegacyFabricLoaderVersion(version = version, stable = stable, build = build, maven = maven)
        } else {
            null
        }
}

/** 解析后的 profile：原始文本要原样落盘（里面字段比我们的模型多，重新序列化会丢）。 */
data class LegacyFabricProfile(
    val versionJson: VersionJson,
    val gameVersion: String,
    val loaderVersion: String,
    val raw: String,
) {
    val mainClass: String get() = versionJson.mainClass.ifBlank { LegacyFabricMeta.MAIN_CLASS }
}

/** 解析 loader 版本列表。 */
fun parseLegacyFabricLoaderVersions(
    text: String,
    strings: UiStrings = UiStringsZhCn,
): LegacyFabricParse<List<LegacyFabricLoaderVersion>> {
    if (text.isBlank()) return LegacyFabricParse.Failure(strings.loaderMetaEmpty(LEGACY_FABRIC_BRAND))
    val entries: List<LegacyFabricLoaderEntry> = try {
        VersionJsonFormat.decodeFromString(text)
    } catch (e: Exception) {
        return LegacyFabricParse.Failure(
            strings.loaderListParseFailed(LEGACY_FABRIC_BRAND, legacyDescribe(e, strings)),
        )
    }
    if (entries.isEmpty()) return LegacyFabricParse.Failure(strings.loaderNoVersions(LEGACY_FABRIC_BRAND))
    val versions = entries.mapNotNull { it.resolved }.filter { it.version.isNotBlank() }
    if (versions.isEmpty()) {
        return LegacyFabricParse.Failure(strings.loaderNoUsableVersions(LEGACY_FABRIC_BRAND))
    }
    return LegacyFabricParse.Ok(versions)
}

/**
 * 按版本号比较两个 loader 版本，负数表示 [a] 更旧，0 表示相等。
 *
 * 不能拿字符串直接比：Legacy Fabric 的版本号是 0.9.0 / 0.16.14 这种，"0.16.14" 按字典序排在 "0.9.0"
 * 前面，装上两个之后列表顺序就反了。解析不出三段数字的退化成字符串比较，保证不抛异常。
 */
fun compareLegacyFabricVersions(a: String, b: String): Int {
    val left = parseLegacyVersion(a)
    val right = parseLegacyVersion(b)
    if (left == null || right == null) return a.compareTo(b)
    for (index in 0 until 3) {
        val diff = left[index].compareTo(right[index])
        if (diff != 0) return diff
    }
    return 0
}

private fun parseLegacyVersion(raw: String): List<Int>? {
    val parts = raw.trim().substringBefore('-').split('.')
    if (parts.size != 3) return null
    return parts.map { it.toIntOrNull() ?: return null }
}

/** 最新稳定版；没有 stable 标记时退化为第一个（清单是新的在前）。 */
fun latestStableLegacyFabricLoader(versions: List<LegacyFabricLoaderVersion>): LegacyFabricLoaderVersion? =
    versions.firstOrNull { it.stable } ?: versions.firstOrNull()

/**
 * 解析 profile json。校验 libraries 与 mainClass 两个关键字段：缺 libraries 说明这份 json 是残的，
 * 装上也起不来，直接报原因而不是留给启动时炸。
 *
 * 不校验 mainClass 里含 fabricmc：Legacy Fabric 的入口类与主线 Fabric 逐字相同
 * （net.fabricmc.loader.impl.launch.knot.KnotClient），拿它当判据等于什么都没验。
 */
fun parseLegacyFabricProfile(
    text: String,
    gameVersion: String,
    loaderVersion: String,
    strings: UiStrings = UiStringsZhCn,
): LegacyFabricParse<LegacyFabricProfile> {
    if (text.isBlank()) return LegacyFabricParse.Failure(strings.loaderProfileEmpty(LEGACY_FABRIC_BRAND))
    val json: VersionJson = try {
        VersionJsonFormat.decodeFromString(text)
    } catch (e: Exception) {
        return LegacyFabricParse.Failure(
            strings.loaderProfileParseFailed(LEGACY_FABRIC_BRAND, legacyDescribe(e, strings)),
        )
    }
    if (json.libraries.isEmpty()) {
        return LegacyFabricParse.Failure(strings.loaderProfileNoLibraries(LEGACY_FABRIC_BRAND))
    }
    if (json.mainClass.isBlank()) {
        return LegacyFabricParse.Failure(strings.loaderProfileNoMainClass(LEGACY_FABRIC_BRAND))
    }
    return LegacyFabricParse.Ok(
        LegacyFabricProfile(
            versionJson = json,
            gameVersion = gameVersion,
            loaderVersion = loaderVersion,
            raw = text,
        ),
    )
}

private const val LEGACY_FABRIC_BRAND = "Legacy Fabric"

private fun legacyDescribe(error: Throwable, strings: UiStrings): String =
    error.message?.takeIf { it.isNotBlank() } ?: error::class.simpleName ?: strings.loaderUnknownError()
