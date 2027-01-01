package io.github.huang404yan.platypus.core.engine.mods

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.instance.LoaderKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

// 这两个类型已经搬进 core/contract/mod/ModCatalog.kt —— 它们要在界面、依赖求解、
// 安装器之间传，属于「跨层的值」，不属于任何一家来源的实现。这里留别名，
// 三十多个调用点一行都不用动；新代码请直接 import 契约里的那个。
typealias ModProject = io.github.huang404yan.platypus.core.contract.mod.ModProject
typealias ModVersionFile = io.github.huang404yan.platypus.core.contract.mod.ModVersionFile

sealed interface ModrinthParse<out T> {
    data class Ok<T>(val value: T) : ModrinthParse<T>
    data class Failure(val reason: String) : ModrinthParse<Nothing>
}

fun <T> ModrinthParse<T>.getOrNull(): T? = (this as? ModrinthParse.Ok)?.value
fun <T> ModrinthParse<T>.reasonOrNull(): String? = (this as? ModrinthParse.Failure)?.reason

/**
 * Modrinth API 的 URL 构造与响应解析。
 *
 * 只做纯字符串/JSON 的事，不发请求 —— 这样解析逻辑能在 core 的单测里跑，
 * 不用联网也不用起桩服务器。发请求的那层在 core/mods/ModrinthHttp.kt。
 *
 * 2026-11-10 备注：原计划的 ui/download/ModrinthClient.kt 没有单独建，请求逻辑并进了 ModInstaller。
 *
 * 为什么不自己爬 CurseForge：CurseForge 的 API 需要 key，而且它要求第三方应用
 * 不得绕过广告下载；Modrinth 官方文档明确允许第三方启动器直接调 API 与 CDN，
 * 对开源启动器是唯一省事且合规的路子。
 */
object ModrinthMeta {

    /**
     * Modrinth 的 v2 接口根。空壳发布包里是用户填的镜像根 + /v2，没填就是空串。
     *
     * 这里是 val 而不是 const val：地址随包与用户设置变。
     */
    val BASE_URL: String get() = Endpoints.join(Endpoints.modrinth(), "/v2")

    /** Modrinth 要求带能标识调用方的 User-Agent；用户配置里会换成带仓库地址的。 */
    const val DEFAULT_USER_AGENT: String = "PlatypusLauncher/0.1 (https://github.com/huang404yan/Platypus-Launcher)"

    /** 一次搜索最多取多少条。界面是滚动列表，40 条够翻一阵子，也不至于拖慢首屏。 */
    const val DEFAULT_SEARCH_LIMIT: Int = 20

    /** 加载器在 Modrinth 的 facet 名。VANILLA 没有加载器，只能不加 facet。 */
    fun loaderName(loader: LoaderKind): String? = when (loader) {
        LoaderKind.FABRIC -> "fabric"
        LoaderKind.QUILT -> "quilt"
        LoaderKind.FORGE -> "forge"
        LoaderKind.NEOFORGE -> "neoforge"
        else -> null
    }

    /**
     * 搜索结果 URL。
     *
     * facets 是 JSON 数组的数组，每一层是 AND、层内是 OR —— 这是 Modrinth 的约定，
     * 所以「mod + 加载器 + 版本」要分成三层写，写进一层会变成「或」的关系。
     */
    fun searchUrl(
        query: String,
        gameVersion: String? = null,
        loader: LoaderKind = LoaderKind.FABRIC,
        limit: Int = DEFAULT_SEARCH_LIMIT,
        offset: Int = 0,
        projectType: String = PROJECT_TYPE_MOD,
    ): String {
        val facets = mutableListOf<String>()
        facets += "[\"project_type:" + projectType + "\"]"
        loaderName(loader)?.let { facets += "[\"categories:" + it + "\"]" }
        gameVersion?.trim()?.takeIf { it.isNotEmpty() }?.let { facets += "[\"versions:" + it + "\"]" }
        val base = BASE_URL
        if (base.isEmpty()) return ""
        val sb = StringBuilder(base)
        sb.append("/search?query=").append(encode(query))
        sb.append("&limit=").append(limit.coerceIn(1, 100))
        sb.append("&offset=").append(offset.coerceAtLeast(0))
        sb.append("&index=relevance")
        if (facets.isNotEmpty()) {
            sb.append("&facets=").append(encode("[" + facets.joinToString(",") + "]"))
        }
        return sb.toString()
    }

    /**
     * 某个模组在指定游戏版本 + 加载器下的全部文件（Modrinth 默认按发布时间倒序）。
     *
     * [loaders] 给了就用它，否则退回 [loaderName]。为什么要这个口子：光影在 Modrinth 上标的
     * 加载器是 `iris` / `optifine`，资源包标的是 `minecraft`，两者都不是 [LoaderKind] 里的值。
     */
    fun versionsUrl(
        slug: String,
        gameVersion: String?,
        loader: LoaderKind,
        loaders: List<String>? = null,
    ): String {
        val base = BASE_URL
        if (base.isEmpty()) return ""
        val sb = StringBuilder(base)
        sb.append("/project/").append(encode(slug.trim())).append("/version")
        val params = mutableListOf<String>()
        gameVersion?.trim()?.takeIf { it.isNotEmpty() }?.let {
            params += "game_versions=" + encode("[\"" + it + "\"]")
        }
        val loaderNames = loaders?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        if (loaderNames.isNotEmpty()) {
            params += "loaders=" + encode("[" + loaderNames.joinToString(",") { "\"" + it + "\"" } + "]")
        } else {
            loaderName(loader)?.let { params += "loaders=" + encode("[\"" + it + "\"]") }
        }
        if (params.isNotEmpty()) sb.append("?").append(params.joinToString("&"))
        return sb.toString()
    }

    /**
     * 「这些文件是哪个模组的哪个版本」——检查更新用的批量查询。
     *
     * Modrinth 收 `{"hashes": [...], "algorithm": "sha1"}`，返回一个以 sha1 为键的对象。
     * 一次能问多少：官方文档没写死，实践中一两百个没问题；界面按 100 个一批发。
     */
    fun versionFilesUrl(): String = Endpoints.join(BASE_URL, "/version_files")

    /** 用 project_id 批量换 slug / 标题（缺依赖与检查更新都要把 id 变成人话）。 */
    fun projectsUrl(ids: List<String>): String {
        val clean = ids.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return Endpoints.join(BASE_URL, "/projects?ids=" + encode("[" + clean.joinToString(",") { "\"" + it + "\"" } + "]"))
    }

    /** 拿某个模组最新版本的查询串要带游戏版本与加载器，否则会挑到给别的版本编译的构建。 */
    fun latestVersionsUrl(slug: String, gameVersion: String?, loader: LoaderKind): String =
        versionsUrl(slug, gameVersion, loader)

    /**
     * 浏览器能打开的 Modrinth 项目版本页。
     *
     * 与 [versionsUrl] 分开：那个是带游戏版本/加载器过滤的 API 查询串，这个是给人在网页上
     * 自己翻全部版本、手动下载的入口（slug 或 project_id 都认）。
     */
    fun projectVersionsPageUrl(slugOrId: String): String =
        "https://modrinth.com/mod/" + encode(slugOrId.trim()) + "/versions"

    /** 搜索时按项目类型过滤的取值：模组 / 光影 / 资源包 / 整合包（Modrinth 的 project_type 就这几种）。 */
    const val PROJECT_TYPE_MOD = "mod"
    const val PROJECT_TYPE_SHADER = "shader"
    const val PROJECT_TYPE_RESOURCEPACK = "resourcepack"
    const val PROJECT_TYPE_MODPACK = "modpack"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parseSearch(text: String, strings: UiStrings = UiStringsZhCn): ModrinthParse<List<ModProject>> {
        if (text.isBlank()) return ModrinthParse.Failure(strings.modrinthSearchEmpty)
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: return ModrinthParse.Failure(strings.modrinthSearchNotJson)
        val hits = root["hits"] as? JsonArray
            ?: return ModrinthParse.Failure(strings.modrinthSearchNoHits)
        val projects = hits.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val slug = stringOf(obj, "slug") ?: return@mapNotNull null
            ModProject(
                slug = slug,
                title = stringOf(obj, "title") ?: slug,
                description = stringOf(obj, "description").orEmpty(),
                author = stringOf(obj, "author"),
                downloads = longOf(obj, "downloads") ?: 0L,
                projectId = stringOf(obj, "project_id").orEmpty(),
                iconUrl = stringOf(obj, "icon_url").orEmpty(),
            )
        }
        return ModrinthParse.Ok(projects)
    }

    fun parseVersions(
        text: String,
        projectSlug: String,
        strings: UiStrings = UiStringsZhCn,
    ): ModrinthParse<List<ModVersionFile>> {
        if (text.isBlank()) return ModrinthParse.Failure(strings.modrinthVersionsEmpty)
        val array = runCatching { json.parseToJsonElement(text).jsonArray }.getOrNull()
            ?: return ModrinthParse.Failure(strings.modrinthVersionsNotJson)
        val versions = array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val files = (obj["files"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            // 一个版本可能挂多个文件（比如 sources jar），只取 primary，没有就取第一个
            val file = files.firstOrNull { boolOf(it, "primary") == true } ?: files.firstOrNull()
                ?: return@mapNotNull null
            val fileName = stringOf(file, "filename") ?: return@mapNotNull null
            val url = stringOf(file, "url") ?: return@mapNotNull null
            val hashes = file["hashes"] as? JsonObject
            val depObjects = (obj["dependencies"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            // 只认 required 当「要装的前置」，但 incompatible 也得留一份 —— 见 incompatibleDependencies
            val deps = depObjects
                .filter { stringOf(it, "dependency_type") == "required" }
                .mapNotNull { stringOf(it, "project_id") }
            val conflicts = depObjects
                .filter { stringOf(it, "dependency_type") == "incompatible" }
                .mapNotNull { stringOf(it, "project_id") }
                .distinct()
            // optional 不自动装，但得单独留一份：依赖树卡片要如实告诉用户「作者建议一起装」
            val optional = depObjects
                .filter { stringOf(it, "dependency_type") == "optional" }
                .mapNotNull { stringOf(it, "project_id") }
                .distinct()
            // embedded：作者的 jar 里已经打了这个库。以前这一类被丢掉，用户会以为缺、再补装一份，
            // 结果 classpath 上同名类打架。留一份只为在卡片上说清「这些不用另装」。
            val embedded = depObjects
                .filter { stringOf(it, "dependency_type") == "embedded" }
                .mapNotNull { stringOf(it, "project_id") }
                .distinct()
            ModVersionFile(
                projectSlug = projectSlug,
                versionNumber = stringOf(obj, "version_number") ?: fileName,
                fileName = fileName,
                url = url,
                sha1 = hashes?.let { stringOf(it, "sha1") },
                size = longOf(file, "size") ?: -1L,
                releaseType = stringOf(obj, "version_type") ?: "release",
                requiredDependencies = deps,
                incompatibleDependencies = conflicts,
                optionalDependencies = optional,
                embeddedDependencies = embedded,
            )
        }
        return ModrinthParse.Ok(versions)
    }


    /**
     * 解析 /version_files 的响应：以 sha1 为键的对象，缺的键就是 Modrinth 不认识这个文件。
     *
     * 一个 sha1 可能对上多个版本（不同加载器打成一样的包），这里取第一个 —— 检查更新只是
     * 「有没有更新的」，不需要列出全部命中。
     */
    fun parseVersionFiles(
        text: String,
        strings: UiStrings = UiStringsZhCn,
    ): ModrinthParse<Map<String, ModVersionLookup>> {
        if (text.isBlank()) return ModrinthParse.Failure(strings.modrinthLookupEmpty)
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: return ModrinthParse.Failure(strings.modrinthLookupNotJson)
        val result = mutableMapOf<String, ModVersionLookup>()
        for ((hash, element) in root) {
            val obj = element as? JsonObject ?: continue
            val projectId = stringOf(obj, "project_id") ?: continue
            val files = (obj["files"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val file = files.firstOrNull { boolOf(it, "primary") == true } ?: files.firstOrNull()
            // /version_files 的响应也带 dependencies（2026-11-14 对 34 个真实 jar 实测确认），
            // 所以「已装的两个模组互相声明不能共存」这种冲突不用再额外发请求。
            val depObjects = (obj["dependencies"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            result[hash.lowercase()] = ModVersionLookup(
                sha1 = hash.lowercase(),
                projectId = projectId,
                versionNumber = stringOf(obj, "version_number") ?: "",
                fileName = file?.let { stringOf(it, "filename") }.orEmpty(),
                gameVersions = stringListOf(obj, "game_versions"),
                loaders = stringListOf(obj, "loaders"),
                incompatibleDependencies = depObjects
                    .filter { stringOf(it, "dependency_type") == "incompatible" }
                    .mapNotNull { stringOf(it, "project_id") }
                    .distinct(),
                requiredDependencies = depObjects
                    .filter { stringOf(it, "dependency_type") == "required" }
                    .mapNotNull { stringOf(it, "project_id") },
                optionalDependencies = depObjects
                    .filter { stringOf(it, "dependency_type") == "optional" }
                    .mapNotNull { stringOf(it, "project_id") }
                    .distinct(),
            )
        }
        return ModrinthParse.Ok(result)
    }

    /**
     * 解析 /version_files 的响应，只取「这个 sha1 能从哪儿下到」。
     *
     * 与 [parseVersionFiles] 分开是因为用途完全不同：那个要的是「哪个模组的哪个版本」，
     * 这个要的是「导出整合包时能不能只写个地址、省下一份文件」。所以这里唯一在意的是 url，
     * 而且**一个 sha1 可能对上多个版本**（同一个文件被多个项目引用过），地址全收着 ——
     * 导出时按可用性排序，多的地址留着当备份源。
     *
     * 响应里 files 的 primary 项优先放在前面：它是官方推荐的那份，
     * 其它项常常是同一构建换了模板或镜像。
     */
    fun parseVersionFileUrls(text: String): Map<String, List<String>> {
        if (text.isBlank()) return emptyMap()
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return emptyMap()
        val result = mutableMapOf<String, List<String>>()
        for ((hash, element) in root) {
            val obj = element as? JsonObject ?: continue
            val files = (obj["files"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
            val primary = files.firstOrNull { boolOf(it, "primary") == true }
            val ordered = listOfNotNull(primary) + files.filter { it !== primary }
            val urls = ordered.mapNotNull { stringOf(it, "url") }
                .filter { it.startsWith("http", ignoreCase = true) }
                .distinct()
            if (urls.isNotEmpty()) result[hash.lowercase()] = urls
        }
        return result
    }

    /** 解析 /projects?ids=[...]：返回 project_id → 项目。只有检查更新与缺依赖清单会用到。 */
    fun parseProjects(text: String, strings: UiStrings = UiStringsZhCn): ModrinthParse<Map<String, ModProject>> {
        if (text.isBlank()) return ModrinthParse.Failure(strings.modrinthProjectsEmpty)
        val array = runCatching { json.parseToJsonElement(text).jsonArray }.getOrNull()
            ?: return ModrinthParse.Failure(strings.modrinthProjectsNotJson)
        val result = mutableMapOf<String, ModProject>()
        for (element in array) {
            val obj = element as? JsonObject ?: continue
            val slug = stringOf(obj, "slug") ?: continue
            val id = stringOf(obj, "id") ?: stringOf(obj, "project_id") ?: continue
            result[id] = ModProject(
                slug = slug,
                title = stringOf(obj, "title") ?: slug,
                description = stringOf(obj, "description").orEmpty(),
                author = null,
                downloads = longOf(obj, "downloads") ?: 0L,
                projectId = id,
                iconUrl = stringOf(obj, "icon_url").orEmpty(),
            )
        }
        return ModrinthParse.Ok(result)
    }

    private fun stringListOf(obj: JsonObject, key: String): List<String> =
        (obj[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()

    /**
     * 从版本列表里挑一个该装的：优先正式版，其次 beta，最后 alpha。
     * Modrinth 返回顺序是新的在前，所以同类里取第一个即可。
     */
    fun pickBest(versions: List<ModVersionFile>): ModVersionFile? =
        versions.firstOrNull { it.releaseType == "release" }
            ?: versions.firstOrNull { it.releaseType == "beta" }
            ?: versions.firstOrNull()

    private fun stringOf(obj: JsonObject, key: String): String? =
        (obj[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() && it != "null" }

    private fun longOf(obj: JsonObject, key: String): Long? =
        (obj[key] as? JsonPrimitive)?.content?.toLongOrNull()

    private fun boolOf(obj: JsonObject, key: String): Boolean? =
        (obj[key] as? JsonPrimitive)?.content?.toBooleanStrictOrNull()

    /**
     * 最小化的查询串编码。
     *
     * 不用 URLEncoder 的理由：它会把空格编成 +，而 Modrinth 的 facets 里空格无意义、
     * 中文搜索词编成 %XX 才是对的；这里手工只保留 RFC 3986 的非保留字符，其余全部 %XX。
     */
    fun encode(text: String): String {
        val sb = StringBuilder()
        for (byte in text.toByteArray(Charsets.UTF_8)) {
            val ch = byte.toInt() and 0xFF
            val c = ch.toChar()
            if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '-' || c == '.' || c == '_' || c == '~') {
                sb.append(c)
            } else {
                sb.append('%').append(HEX[ch shr 4]).append(HEX[ch and 0x0F])
            }
        }
        return sb.toString()
    }

    private const val HEX = "0123456789ABCDEF"

}

/**
 * 一个「按 sha1 反查出来的版本」：本地这个文件在 Modrinth 上是哪个模组的哪个版本。
 *
 * 比 [ModVersionFile] 多了 [projectId] —— 检查更新时要靠它去问「这个模组最新是什么版本」。
 */
data class ModVersionLookup(
    val sha1: String,
    val projectId: String,
    val versionNumber: String,
    val fileName: String,
    val gameVersions: List<String> = emptyList(),
    val loaders: List<String> = emptyList(),
    /** 这个版本声明「不能和这些一起用」的 project_id；检查更新时拿来对已装清单。 */
    val incompatibleDependencies: List<String> = emptyList(),
    /** 这个版本要的前置 project_id（同样只认 required）。 */
    val requiredDependencies: List<String> = emptyList(),
    /** 作者标成「可选」的 project_id。不参与自动安装，只用于提示。 */
    val optionalDependencies: List<String> = emptyList(),
)
