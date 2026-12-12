package io.github.huang404yan.platypus.core.engine.modpack

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.LoaderKind
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.mods.ModProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Technic 平台的整合包来源。
 *
 * 和 FTB 一样没有本地压缩包：一个版本的 mods 列表由接口直接给，装的时候走
 * [io.github.huang404yan.platypus.core.engine.install.ModpackImporter.importFromManifest]。
 *
 * 这个来源只有 9 个包，且平台**不提供搜索**（实测 ?q= 被忽略，永远返 9 个），
 * 所以搜索是在这 9 个里按名字本地过滤，不需要并发拉资料。
 *
 * 三个必须按平台实际情况处理的差异：
 *
 * 1. [ModpackManifest.files] 里只有 md5，没有 sha1 —— [ModpackFile.sha1] 传 null，
 *    下载后不做逐文件校验，并在包警告里说清楚。
 * 2. 版本列表 builds 的顺序**不可靠**（实测 hexxit 的列表里 2.0.1c 排在 1.0.11 前面），
 *    所以「最新」只认平台自己给的 recommended / latest，不认列表末项。
 * 3. 没有发布时间，[ModpackRemoteVersion.released] 只能是 0 —— 界面不该用它排序。
 */
object TechnicModpacks {

    private const val STAGE_LIST = "list"
    private const val STAGE_DETAIL = "detail"
    private const val STAGE_VERSIONS = "versions"
    private const val STAGE_MANIFEST = "manifest"

    private val JSON = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun apiRoot(): String = Endpoints.join(Endpoints.technicSolder(), "/api")

    // ---------------------------------------------------------------- 搜索

    /**
     * 在平台上现有的几个包里按名字找。
     *
     * 没有服务端搜索，也做不到按游戏版本 / 加载器筛 —— 那两样要逐个版本详情才知道，
     * 而详情是按 build 取的（一个包几十个 build）。所以这里只按关键词过滤，
     * 版本与加载器的筛选交给后面的版本列表。
     */
    suspend fun search(
        query: String,
        limit: Int = 24,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<List<ModProject>> =
        withContext(Dispatchers.IO) {
            val slugs = when (val listed = listSlugs(strings)) {
                is Outcome.Ok -> listed.value
                is Outcome.Failed -> return@withContext listed
                Outcome.Cancelled -> return@withContext Outcome.Cancelled
            }
            val words = query.trim().lowercase().split(' ', '\t', ',', '，').filter { it.isNotBlank() }
            val hits = slugs.filter { (slug, display) ->
                words.isEmpty() || words.all { word ->
                    display.lowercase().contains(word) || slug.lowercase().contains(word)
                }
            }
            if (hits.isEmpty()) {
                return@withContext Outcome.Ok(emptyList())
            }
            val projects = hits.map { (slug, display) ->
                ModProject(
                    slug = slug,
                    title = display,
                    description = "",
                    projectId = slug,
                )
            }
            Outcome.Ok(projects.take(limit.coerceAtLeast(1)))
        }

    /**
     * 平台上的全部包：slug → 显示名。
     *
     * 实测响应是 {"modpacks":{"vanilla":"Vanilla",…},"mirror_url":"…"} ——
     * **对象映射，不是数组**，顺序就是平台自己排的。
     */
    internal fun parseSlugs(text: String): List<Pair<String, String>> {
        val root = runCatching { JSON.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return emptyList()
        val packs = root["modpacks"] as? JsonObject ?: return emptyList()
        return packs.entries.mapNotNull { (slug, value) ->
            val display = (value as? JsonPrimitive)?.contentOrNull
            if (slug.isBlank() || display.isNullOrBlank()) null else slug to display
        }
    }

    private suspend fun listSlugs(strings: UiStrings): Outcome<List<Pair<String, String>>> {
        // 带一个空的 q：不带参数时平台同样返全部，带上是为了跟文档里写的调用方式一致。
        val body = when (val fetched = ModpackFetch.text(STAGE_LIST, apiRoot() + "/modpack?q=", strings)) {
            is Outcome.Ok -> fetched.value
            is Outcome.Failed -> return fetched
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        val slugs = parseSlugs(body)
        if (slugs.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_LIST,
                    message = strings.technicEmptyList,
                    hint = strings.modpackFetchHintNetwork,
                ),
            )
        }
        return Outcome.Ok(slugs)
    }

    // ---------------------------------------------------------------- 版本

    /**
     * 一个包的全部版本，新的在前。
     *
     * 「新」的判据是平台给的 recommended / latest 两个字段，不是 builds 的排列顺序 ——
     * 实测 hexxit 的 builds 是 […, "2.0.1c", "1.0.11"]，末项反而是旧的。
     */
    suspend fun versionsOf(slug: String, strings: UiStrings = UiStringsZhCn): Outcome<List<ModpackRemoteVersion>> =
        withContext(Dispatchers.IO) {
            val body = when (val fetched = ModpackFetch.text(STAGE_DETAIL, apiRoot() + "/modpack/" + slug, strings)) {
                is Outcome.Ok -> fetched.value
                is Outcome.Failed -> return@withContext fetched
                Outcome.Cancelled -> return@withContext Outcome.Cancelled
            }
            val detail = parseDetail(body)
            if (detail == null) {
                return@withContext Outcome.Failed(
                    FailureReason(
                        stage = STAGE_VERSIONS,
                        message = strings.technicVersionsUnreadable,
                        hint = strings.technicVersionsUnreadableHint,
                    ),
                )
            }
            if (detail.builds.isEmpty()) {
                return@withContext Outcome.Failed(
                    FailureReason(
                        stage = STAGE_VERSIONS,
                        message = strings.modpackNoVersions(detail.displayName),
                        hint = strings.modpackTryAnotherPack,
                    ),
                )
            }
            // 倒着给出（新的在前），把平台认定的那个版本标成 recommended。
            val preferred = detail.recommended.ifBlank { detail.latest }
            val versions = detail.builds.asReversed().map { build ->
                ModpackRemoteVersion(
                    id = build,
                    name = build,
                    // 游戏版本与加载器要按 build 单独取，列表这层不知道 —— 留给 manifest。
                    gameVersion = "",
                    loader = LoaderKind.VANILLA,
                    loaderVersion = null,
                    // 平台不给发布时间，排序不能用它；界面也别显示成 1970。
                    released = 0L,
                    recommended = build == preferred,
                )
            }
            Outcome.Ok(versions)
        }

    internal fun parseDetail(text: String): TechnicDetail? {
        val root = runCatching { JSON.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return null
        val slug = (root["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val display = (root["display_name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        if (slug.isBlank() && display.isBlank()) return null
        return TechnicDetail(
            slug = slug,
            displayName = display.ifBlank { slug },
            recommended = (root["recommended"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            latest = (root["latest"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            builds = (root["builds"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { b -> b.isNotBlank() } }
                .orEmpty(),
            iconUrl = "",
        )
    }

    // ---------------------------------------------------------------- 文件清单

    /**
     * 某个版本要落到磁盘上的全部文件。
     *
     * mods 里每条只给 name / version / md5 / url / filesize，落盘位置平台不问自取地约定在
     * mods/ 下，文件名从 url 尾部取（实测就是 <name>-<version>.zip）。
     */
    suspend fun manifest(
        slug: String,
        build: String,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<ModpackManifest> =
        withContext(Dispatchers.IO) {
            val body = when (
                val fetched = ModpackFetch.text(STAGE_MANIFEST, apiRoot() + "/modpack/" + slug + "/" + build, strings)
            ) {
                is Outcome.Ok -> fetched.value
                is Outcome.Failed -> return@withContext fetched
                Outcome.Cancelled -> return@withContext Outcome.Cancelled
            }
            val manifest = parseManifest(body, slug, build, strings)
            if (manifest == null) {
                return@withContext Outcome.Failed(
                    FailureReason(
                        stage = STAGE_MANIFEST,
                        message = strings.modpackManifestUnreadable,
                        hint = strings.modpackTryAnotherVersion,
                    ),
                )
            }
            if (manifest.files.isEmpty()) {
                return@withContext Outcome.Failed(
                    FailureReason(
                        stage = STAGE_MANIFEST,
                        message = strings.modpackManifestEmpty,
                        hint = strings.modpackTryAnotherVersion,
                    ),
                )
            }
            Outcome.Ok(manifest)
        }

    /**
     * 把 build 详情折成 [ModpackManifest]。
     *
     * 只有 md5、没有 sha1：不硬把 md5 塞进 [ModpackFile.sha1]（长度对不上，校验必失败），
     * 而是传 null 并写一条包警告 —— 让用户知道这批文件不会被逐个校验。
     */
    internal fun parseManifest(
        text: String,
        slug: String,
        build: String,
        strings: UiStrings = UiStringsZhCn,
    ): ModpackManifest? {
        val root = runCatching { JSON.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return null
        val mods = root["mods"] as? JsonArray ?: return null
        val gameVersion = (root["minecraft"] as? JsonPrimitive)?.contentOrNull.orEmpty()

        val out = ArrayList<ModpackFile>(mods.size)
        var withoutUrl = 0
        for (element in mods) {
            val item = element as? JsonObject ?: continue
            val name = (item["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val version = (item["version"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val url = (item["url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (url.isBlank()) {
                withoutUrl++
                continue
            }
            val size = (item["filesize"] as? JsonPrimitive)?.longOrNull ?: -1L
            val fileName = fileNameOf(url).ifBlank { (name + "-" + version).trim('-') + ".zip" }
            val safe = ModpackMeta.safeRelativePath("mods/" + fileName) ?: continue
            out += ModpackFile(path = safe, url = url, sha1 = null, size = size)
        }
        if (out.isEmpty()) return null

        val warnings = mutableListOf<String>()
        warnings += strings.technicWarnMd5Only
        if (withoutUrl > 0) warnings += strings.technicWarnNoUrl(withoutUrl)
        if (gameVersion.isBlank()) warnings += strings.modpackWarnNoGameVersion

        return ModpackManifest(
            kind = ModpackKind.TECHNIC,
            name = slug,
            versionId = build,
            gameVersion = gameVersion,
            // 平台这一层给的是 null（老包连加载器都没写），交给导入流程按推荐版本装。
            loader = LoaderKind.FORGE,
            loaderVersion = null,
            files = out,
            overrideDirs = emptyList(),
            warnings = warnings,
        )
    }

    /** url 的最后一段当文件名；没有就是空串。 */
    internal fun fileNameOf(url: String): String {
        val path = url.substringBefore('?').substringBefore('#')
        return path.substringAfterLast('/').trim()
    }
}

/** Technic 平台上一个包的资料（列表 + 版本页共用的形状）。 */
internal data class TechnicDetail(
    val slug: String,
    val displayName: String,
    val recommended: String,
    val latest: String,
    val builds: List<String>,
    val iconUrl: String,
)
