package io.github.huang404yan.platypus.core.engine.loader

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.contract.fs.FsPath
import io.github.huang404yan.platypus.core.contract.fs.child
import io.github.huang404yan.platypus.core.engine.download.DownloadItem
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.platform.fs.LocalFiles
import io.github.huang404yan.platypus.core.engine.version.DownloadPlanner
import io.github.huang404yan.platypus.core.engine.version.Library
import io.github.huang404yan.platypus.core.engine.version.LibraryName
import io.github.huang404yan.platypus.core.engine.version.OsFamily
import io.github.huang404yan.platypus.core.engine.version.VersionJson
import io.github.huang404yan.platypus.core.engine.version.VersionJsonFormat
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.IOException

/**
 * Fabric 官方元数据（meta.fabricmc.net）的解析、版本号命名、profile json 落盘与 maven 补 url。
 *
 * 这里只做纯逻辑：不联网、不下载。联网与下载在 ui 层的 FabricLoaderInstaller 里。
 * 解析一律返回 [FabricParse]，失败给中文原因，不抛裸异常——Fabric 改过元数据形状，
 * 用户看到 stack trace 没有任何意义。
 */
private const val FABRIC_BRAND = "Fabric"

object FabricMeta {

    /**
     * Fabric 元数据的根，不带末尾斜杠。空壳发布包里是用户填的镜像根。
     *
     * 这里是 val 而不是 const val：地址随包与用户设置变，不能在编译期写死。
     */
    val BASE_URL: String get() = Endpoints.fabricMeta()

    /** Fabric 自家 maven（带末尾斜杠）；profile json 里 url 缺省时的默认仓库之一。 */
    val FABRIC_MAVEN: String get() = Endpoints.dir(Endpoints.fabricMaven())

    /** Mojang 官方库仓库（带末尾斜杠）；非 Fabric 组件的兜底仓库。 */
    val MOJANG_LIBRARIES: String get() = Endpoints.dir(Endpoints.mojangLibraries())

    /** Fabric 生成的服务端/客户端入口类，用来判断 profile json 是否像样。 */
    const val MAIN_CLASS: String = "net.fabricmc.loader.impl.launch.knot.KnotClient"

    /** GET 这个地址拿到该游戏版本可用的 loader 列表。空壳包没填镜像根时是空串。 */
    fun loaderListUrl(gameVersion: String): String =
        Endpoints.join(BASE_URL, "/v2/versions/loader/" + gameVersion)

    /** GET 这个地址拿到可直接启动的完整版本 json。空壳包没填镜像根时是空串。 */
    fun profileUrl(gameVersion: String, loaderVersion: String): String =
        Endpoints.join(BASE_URL, "/v2/versions/loader/" + gameVersion + "/" + loaderVersion + "/profile/json")

    /** 镜像候选：空壳包里官方根已是用户填的镜像，不再多叠一层 /fabric-meta。 */
    private fun mirrorBase(): String {
        val bmcl = Endpoints.bmclapi()
        if (bmcl.isEmpty() || bmcl == BASE_URL) return ""
        return Endpoints.join(bmcl, "/fabric-meta")
    }

    /** loader 列表候选：官方地址在前，BMCLAPI 的 fabric-meta 镜像在后。 */
    fun loaderListUrls(gameVersion: String): List<String> {
        val official = loaderListUrl(gameVersion)
        if (official.isEmpty()) return emptyList()
        val mirror = mirrorBase().takeIf { it.isNotEmpty() }?.let { Endpoints.join(it, "/v2/versions/loader/" + gameVersion) }.orEmpty()
        return listOf(official, mirror).filter { it.isNotBlank() }.distinct()
    }

    /** profile json 候选：官方地址在前，BMCLAPI 的 fabric-meta 镜像在后。 */
    fun profileUrls(gameVersion: String, loaderVersion: String): List<String> {
        val official = profileUrl(gameVersion, loaderVersion)
        if (official.isEmpty()) return emptyList()
        val mirror = mirrorBase().takeIf { it.isNotEmpty() }
            ?.let { Endpoints.join(it, "/v2/versions/loader/" + gameVersion + "/" + loaderVersion + "/profile/json") }
            .orEmpty()
        return listOf(official, mirror).filter { it.isNotBlank() }.distinct()
    }

    /**
     * 安装后的版本号，与 PCL 习惯一致：<原版号>-fabric-<loader 版本>。
     * 例：1.20.1-fabric-0.16.14
     */
    fun versionId(gameVersion: String, loaderVersion: String): String =
        "$gameVersion-fabric-$loaderVersion"

    /** 展示名，用于实例名。 */
    fun displayName(gameVersion: String, loaderVersion: String): String =
        "Fabric $loaderVersion / $gameVersion"

    /**
     * 从版本 id 里反解 loader 版本，认三种写法：
     *  1.20.1-fabric-0.16.14（本启动器）
     *  fabric-loader-0.16.14-1.20.1（Fabric 官方 profile）
     *  fabric-0.16.14（老的自定义命名）
     */
    fun loaderVersionFromId(versionId: String): String? {
        PatternOwnId.find(versionId)?.groupValues?.get(1)?.let { return it }
        PatternOfficial.find(versionId)?.groupValues?.get(1)?.let { return it }
        return null
    }

    // 注意：官方 profile 的 id 是 fabric-loader-0.16.14-1.20.1，loader 版本号后面还跟着原版号。
    // 所以官方这条不能再允许 [-+] 后缀，否则 \d+\.\d+ 后面的可选段会把 "-1.20.1" 一起吃进去。
    private val PatternOwnId = Regex(""".*-fabric-(\d+\.\d+(?:\.\d+)?(?:[-+][0-9A-Za-z.\-]+)?)$""")
    private val PatternOfficial = Regex("""fabric[-_]loader[-_](\d+\.\d+(?:\.\d+)?)""")
}

/** 解析结果壳：成功给值，失败给中文原因。 */
sealed interface FabricParse<out T> {
    data class Ok<T>(val value: T) : FabricParse<T>
    data class Failure(val reason: String) : FabricParse<Nothing>

    fun getOrNull(): T? = (this as? Ok)?.value
    fun reasonOrNull(): String? = (this as? Failure)?.reason
}

/** /v2/versions/loader/<gameVersion> 数组里的一项里的 loader 对象。 */
@Serializable
data class FabricLoaderVersion(
    val version: String = "",
    val stable: Boolean = false,
    val build: Int = -1,
    val maven: String = "",
    val separator: String = "",
)

/** 同一个数组项里的 intermediary 信息（真正启动时由 profile json 里的库覆盖，这里仅留档）。 */
@Serializable
data class FabricIntermediary(
    val version: String = "",
    val maven: String = "",
)

/**
 * 数组项。实测 2026-11 的响应是 {"loader":{...},"intermediary":{...},"launcherMeta":{...}}，
 * 而任务书里描述的是扁平形状 {"version":...,"stable":...}，两种都吃。
 */
@Serializable
data class FabricLoaderEntry(
    val loader: FabricLoaderVersion? = null,
    val intermediary: FabricIntermediary? = null,
    val version: String = "",
    val stable: Boolean = false,
    val build: Int = -1,
    val maven: String = "",
) {
    val resolved: FabricLoaderVersion?
        get() = loader ?: if (version.isNotBlank()) {
            FabricLoaderVersion(version = version, stable = stable, build = build, maven = maven)
        } else {
            null
        }
}

/** 解析后的 profile：原始文本要原样落盘（里面字段比我们的模型多，重新序列化会丢）。 */
data class FabricProfile(
    val versionJson: VersionJson,
    val gameVersion: String,
    val loaderVersion: String,
    val raw: String,
) {
    val mainClass: String get() = versionJson.mainClass.ifBlank { FabricMeta.MAIN_CLASS }
}

/** 解析 loader 版本列表。 */
fun parseFabricLoaderVersions(
    text: String,
    strings: UiStrings = UiStringsZhCn,
): FabricParse<List<FabricLoaderVersion>> {
    if (text.isBlank()) return FabricParse.Failure(strings.loaderMetaEmpty(FABRIC_BRAND))
    val entries: List<FabricLoaderEntry> = try {
        VersionJsonFormat.decodeFromString(text)
    } catch (e: Exception) {
        return FabricParse.Failure(strings.loaderListParseFailed(FABRIC_BRAND, describe(e, strings)))
    }
    if (entries.isEmpty()) return FabricParse.Failure(strings.loaderNoVersions(FABRIC_BRAND))
    val versions = entries.mapNotNull { it.resolved }.filter { it.version.isNotBlank() }
    if (versions.isEmpty()) return FabricParse.Failure(strings.loaderNoUsableVersions(FABRIC_BRAND))
    return FabricParse.Ok(versions)
}

/** 最新稳定版；没有 stable 标记时退化为第一个（Fabric 的列表是新的在前）。 */
fun latestStableFabricLoader(versions: List<FabricLoaderVersion>): FabricLoaderVersion? =
    versions.firstOrNull { it.stable } ?: versions.firstOrNull()

/**
 * 解析 profile json。会校验三个关键字段：id 或 libraries、mainClass。
 * 缺 libraries 说明这个 json 是残的，装上也起不来，直接报原因。
 */
fun parseFabricProfile(
    text: String,
    gameVersion: String,
    loaderVersion: String,
    strings: UiStrings = UiStringsZhCn,
): FabricParse<FabricProfile> {
    if (text.isBlank()) return FabricParse.Failure(strings.loaderProfileEmpty(FABRIC_BRAND))
    val json: VersionJson = try {
        VersionJsonFormat.decodeFromString(text)
    } catch (e: Exception) {
        return FabricParse.Failure(strings.loaderProfileParseFailed(FABRIC_BRAND, describe(e, strings)))
    }
    if (json.libraries.isEmpty()) return FabricParse.Failure(strings.loaderProfileNoLibraries(FABRIC_BRAND))
    if (json.mainClass.isBlank()) return FabricParse.Failure(strings.loaderProfileNoMainClass(FABRIC_BRAND))
    return FabricParse.Ok(
        FabricProfile(
            versionJson = json,
            gameVersion = gameVersion,
            loaderVersion = loaderVersion,
            raw = text,
        ),
    )
}

/** profile json 落盘：<gameRoot>/versions/<新版本号>/<新版本号>.json，返回该文件。 */
object FabricFiles {

    fun versionDir(gameRoot: FsPath, versionId: String): FsPath =
        gameRoot.child("versions").child(versionId)

    fun versionJsonFile(gameRoot: FsPath, versionId: String): FsPath =
        versionDir(gameRoot, versionId).child("$versionId.json")

    /**
     * 把 profile 原文写到磁盘，只改 id 字段（改成我们的版本号），
     * 其余字段原样保留，inheritsFrom 仍指原版，VersionResolver 靠它找父版本与客户端 jar。
     */
    fun writeProfile(
        gameRoot: FsPath,
        versionId: String,
        profileText: String,
        strings: UiStrings = UiStringsZhCn,
    ): FsPath {
        val root = VersionJsonFormat.parseToJsonElement(profileText).jsonObject
        val patched = JsonObject(root.toMutableMap().apply { put("id", JsonPrimitive(versionId)) })
        val target = versionJsonFile(gameRoot, versionId)
        val text = VersionJsonFormat.encodeToString(JsonObject.serializer(), patched)
        when (val written = LocalFiles.writeText(target, text)) {
            is Outcome.Ok -> Unit
            is Outcome.Failed -> throw IOException(written.reason.message, written.reason.cause)
            is Outcome.Cancelled -> throw IOException(strings.loaderWriteProfileCancelled())
        }
        return target
    }
}

/**
 * 从 maven 坐标 / 库自带 url 生成下载地址与落地路径。
 *
 * 规则（Fabric profile json 与 Mojang 老版本 json 都要吃得下）：
 *   1. 有 downloads.artifact 就照它（Mojang 风格）；
 *   2. 否则 name 当 maven 坐标 g:a:v[:classifier]，路径 = group 点换斜杠 + /a/v/a-v[-classifier].jar；
 *      name 里没 classifier 但 natives 映射到当前平台时，补上 classifier；
 *   3. 地址 = 库自带 url 拼上路径；url 为空时按 group 选仓库：
 *      net.fabricmc / org.quiltmc 走 Fabric maven，其余走 Mojang libraries。
 */
object FabricLibraries {

    /** 相对 libraries 根目录的路径；解析不出返回 null。 */
    fun jarPath(library: Library, os: OsFamily = OsFamily.current()): String? {
        val fromDownloads = library.downloads?.artifact
        if (fromDownloads != null) {
            val path = fromDownloads.path
            if (!path.isNullOrBlank()) return path
        }
        val name = LibraryName.parse(library.name) ?: return null
        val classifier = name.classifier ?: library.nativeClassifier(os)
        return LibraryName(
            group = name.group,
            artifact = name.artifact,
            version = name.version,
            classifier = classifier,
        ).basePath
    }

    /** 完整下载地址；解析不出返回 null。 */
    fun jarUrl(library: Library, os: OsFamily = OsFamily.current()): String? {
        val path = jarPath(library, os) ?: return null

        val fromDownloads = library.downloads?.artifact?.url
        if (!fromDownloads.isNullOrBlank()) return fromDownloads

        val declared = library.url?.trim()
        if (!declared.isNullOrBlank()) {
            if (declared.endsWith(".jar", ignoreCase = true)) return declared
            return declared.trimEnd('/') + "/" + path
        }

        val group = LibraryName.parse(library.name)?.group.orEmpty()
        val base = when {
            // net.legacyfabric 是 Legacy Fabric 的自家仓库：它的 intermediary 与三个老 lwjgl
            // 在 maven.fabricmc.net 上没有，落到 Mojang 兜底会 404。Legacy Fabric 的 profile
            // json 里每个库都自带 url，正常走不到这里；这是 url 缺失时的保险。
            group.startsWith("net.legacyfabric") ->
                LegacyFabricMeta.LEGACY_MAVEN.ifEmpty { FabricMeta.FABRIC_MAVEN }
            group.startsWith("net.fabricmc") || group.startsWith("org.quiltmc") -> FabricMeta.FABRIC_MAVEN
            else -> FabricMeta.MOJANG_LIBRARIES
        }
        // 空壳包没填镜像根时 base 是空串 —— 宁可返回 null 让调用方跳过，也不返回半截地址。
        if (base.isEmpty()) return null
        return base + path
    }

    /** 该库在当前平台是否要装（rules 过滤），以及最终 jar 的 sha1/size。 */
    fun sha1Of(library: Library): String? =
        library.sha1?.takeIf { it.isNotBlank() } ?: library.downloads?.artifact?.sha1

    fun sizeOf(library: Library): Long {
        val flat = library.size
        if (flat > 0) return flat
        val nested = library.downloads?.artifact?.size ?: -1L
        return if (nested > 0) nested else -1L
    }

    /**
     * 把 profile 里的 libraries 规划成下载项。target 落在 <librariesDir>/<maven 路径>，
     * 与 LaunchArguments.classpathLibraries 推出的路径一致，启动时才找得到。
     */
    fun plan(
        version: VersionJson,
        librariesDir: FsPath,
        os: OsFamily = OsFamily.current(),
        arch: String = OsFamily.currentArch(),
        features: Map<String, Boolean> = emptyMap(),
    ): List<DownloadItem> {
        val items = version.libraries.mapNotNull { library ->
            if (!library.isAllowed(os, arch, features)) return@mapNotNull null
            val path = jarPath(library, os) ?: return@mapNotNull null
            val url = jarUrl(library, os) ?: return@mapNotNull null
            val target = librariesDir.child(path).text
            DownloadItem(
                url = url,
                target = target,
                sha1 = sha1Of(library),
                size = sizeOf(library),
                // Mojang 的库走 BMCLAPI 镜像；Fabric maven 没有镜像，mirrorOf 返回空表。
                mirrors = DownloadPlanner.mirrorOf(url),
            )
        }
        return items.distinctBy { it.target }
    }
}

private fun describe(error: Throwable, strings: UiStrings): String =
    error.message?.takeIf { it.isNotBlank() } ?: error::class.simpleName ?: strings.loaderUnknownError()
