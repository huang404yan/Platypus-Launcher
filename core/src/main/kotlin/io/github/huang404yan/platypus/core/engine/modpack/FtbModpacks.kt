package io.github.huang404yan.platypus.core.engine.modpack

import io.github.huang404yan.platypus.core.Endpoints
import io.github.huang404yan.platypus.core.contract.FailureReason
import io.github.huang404yan.platypus.core.contract.LoaderKind
import io.github.huang404yan.platypus.core.contract.Outcome
import io.github.huang404yan.platypus.core.engine.i18n.UiStrings
import io.github.huang404yan.platypus.core.engine.i18n.UiStringsZhCn
import io.github.huang404yan.platypus.core.engine.mods.ModProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Feed The Beast 官方平台的整合包来源。
 *
 * 三条取数动作：列包（搜索）、列版本、按版本取文件清单。全部返回 [Outcome]，不抛异常。
 *
 * 与 [ModpackBrowser]（Modrinth）的根本差别：**这里没有「下载一个 .mrpack 再导入」这一步**。
 * FTB 的包不在压缩包里，文件清单是接口一个 JSON 直接给的，所以装的时候走
 * [io.github.huang404yan.platypus.core.engine.install.ModpackImporter.importFromManifest]，
 * 没有压缩包、没有 overrides 段。
 *
 * 一处必须按版本分别算的事：**同一个包的加载器会变**。实测 Direwolf20 1.20 的第一版是
 * NeoForge 47.1.76，最新一版却换成了 Forge 47.4.16。所以「这个包用什么加载器」不能缓存在
 * 包一级，只能每个版本自己从 targets 里读。
 */
object FtbModpacks {

    private const val STAGE_LIST = "list"
    private const val STAGE_DETAIL = "detail"
    private const val STAGE_VERSIONS = "versions"
    private const val STAGE_MANIFEST = "manifest"

    /**
     * 一次同时取几个包。
     *
     * 平台的列表接口只给一串数字 id，名称、简介、版本都要逐个再取一次（14–40 KB 一个，
     * 实测 95 个包）。串行取要几十秒，全放开了对人家服务器不客气，6 路是折中。
     */
    private const val DETAIL_CONCURRENCY = 6

    private val JSON = Json { ignoreUnknownKeys = true; isLenient = true }

    /** 路径里的分隔符，统一成斜杠。 */
    private val SEPARATORS = Regex("[/\\\\]+")

    /**
     * 包资料的进程内缓存。
     *
     * 搜索一次要把 95 个包的资料拉一遍，用户接着往往再搜一两次（换关键词），
     * 没有缓存就是每次都重拉 95 个请求。进程退出即失效，不落盘。
     */
    private val detailCache = HashMap<String, FtbPack>()

    private fun apiRoot(): String = Endpoints.join(Endpoints.ftbApi(), "/v1/modpacks")

    // ---------------------------------------------------------------- 搜索

    /**
     * 按关键词找一个包。
     *
     * 平台**没有服务端搜索**（?q=、?search=、/all/full、/search 实测都不认，全 404 或忽略），
     * 只能把全部包拉下来本地过滤。关键词为空时返回全部，按安装量排序 —— 那是「看看有什么」
     * 这一屏真正想给的东西。
     *
     * @param gameVersion 只要含这个游戏版本的包；空表示不限
     * @param loader 只要含这个加载器的包；[LoaderKind.VANILLA] 表示不限
     */
    suspend fun search(
        query: String,
        gameVersion: String? = null,
        loader: LoaderKind = LoaderKind.VANILLA,
        limit: Int = 24,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<List<ModProject>> = withContext(Dispatchers.IO) {
        val ids = when (val listed = listIds(strings)) {
            is Outcome.Ok -> listed.value
            is Outcome.Failed -> return@withContext listed
            Outcome.Cancelled -> return@withContext Outcome.Cancelled
        }
        val packs = loadAll(ids, strings) ?: return@withContext Outcome.Failed(
            FailureReason(
                stage = STAGE_DETAIL,
                message = strings.ftbNoDetail,
                hint = strings.modpackFetchHintNetwork,
            ),
        )
        Outcome.Ok(filterAndRank(packs, query, gameVersion, loader, limit))
    }

    /**
     * 全部包的 id。
     *
     * 实测响应：{"status":"success","total":95,"packs":[135,134,…]} —— packs 是**数字**数组，
     * 不是对象数组；名字要另取。顺序由新到旧，这里不动它。
     */
    internal fun parseIds(text: String): List<String> {
        val root = runCatching { JSON.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return emptyList()
        val packs = root["packs"] as? JsonArray ?: return emptyList()
        return packs.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { id -> id.isNotBlank() } }
    }

    private suspend fun listIds(strings: UiStrings): Outcome<List<String>> {
        val body = when (val fetched = ModpackFetch.text(STAGE_LIST, apiRoot() + "/public/modpack/all", strings)) {
            is Outcome.Ok -> fetched.value
            is Outcome.Failed -> return fetched
            Outcome.Cancelled -> return Outcome.Cancelled
        }
        val ids = parseIds(body)
        if (ids.isEmpty()) {
            return Outcome.Failed(
                FailureReason(
                    stage = STAGE_LIST,
                    message = strings.ftbEmptyList,
                    hint = strings.modpackFetchHintNetwork,
                ),
            )
        }
        return Outcome.Ok(ids)
    }

    /** 并发把全部包资料取下来；缓存命中就不再请求。一个都取不到时返回 null。 */
    private suspend fun loadAll(ids: List<String>, strings: UiStrings): List<FtbPack>? {
        val missing = ids.filterNot { detailCache.containsKey(it) }
        if (missing.isNotEmpty()) {
            val gate = Semaphore(DETAIL_CONCURRENCY)
            val fetched = coroutineScope {
                missing.map { id ->
                    async {
                        // 单个包取失败不算整体失败：95 个里坏一个，不该让整屏空白。
                        gate.withPermit { fetchPack(id, strings) }
                    }
                }.awaitAll()
            }
            fetched.filterNotNull().forEach { detailCache[it.id] = it }
        }
        val all = ids.mapNotNull { detailCache[it] }
        return all.takeIf { it.isNotEmpty() }
    }

    private suspend fun fetchPack(id: String, strings: UiStrings): FtbPack? {
        val body = when (val fetched = ModpackFetch.text(STAGE_DETAIL, apiRoot() + "/public/modpack/" + id, strings)) {
            is Outcome.Ok -> fetched.value
            else -> return null
        }
        return parsePack(body)
    }

    /**
     * 本地过滤 + 排序。
     *
     * 抽成纯函数是为了能在单测里直接喂解析结果验，不用联网。
     */
    internal fun filterAndRank(
        packs: List<FtbPack>,
        query: String,
        gameVersion: String?,
        loader: LoaderKind,
        limit: Int,
    ): List<ModProject> {
        val words = query.trim().lowercase().split(' ', '\t', ',', '，').filter { it.isNotBlank() }
        val version = gameVersion?.trim()?.takeIf { it.isNotBlank() }
        return packs.asSequence()
            .filter { pack ->
                version == null || pack.versions.any { it.gameVersion == version }
            }
            .filter { pack ->
                loader == LoaderKind.VANILLA || pack.versions.any { it.loader == loader }
            }
            .filter { pack -> words.isEmpty() || words.all { pack.matches(it) } }
            // 安装量高的在前：这一屏没有相关度分数可用，热度是唯一有意义的排序。
            .sortedByDescending { it.installs }
            .take(limit.coerceAtLeast(1))
            .map { it.toProject() }
            .toList()
    }

    // ---------------------------------------------------------------- 版本

    /** 一个包的全部版本，新的在前。取的是包资料里已经带好的 versions，不再多发请求。 */
    suspend fun versionsOf(
        packId: String,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<List<ModpackRemoteVersion>> = withContext(Dispatchers.IO) {
        val pack = detailCache[packId] ?: fetchPack(packId, strings)
        if (pack == null) {
            return@withContext Outcome.Failed(
                FailureReason(
                    stage = STAGE_VERSIONS,
                    message = strings.ftbVersionsFailed,
                    hint = strings.modpackFetchHintNetwork,
                ),
            )
        }
        detailCache[pack.id] = pack
        if (pack.versions.isEmpty()) {
            return@withContext Outcome.Failed(
                FailureReason(
                    stage = STAGE_VERSIONS,
                    message = strings.modpackNoVersions(pack.name),
                    hint = strings.modpackTryAnotherPack,
                ),
            )
        }
        Outcome.Ok(pack.versions.sortedByDescending { it.released })
    }

    // ---------------------------------------------------------------- 文件清单

    /**
     * 某个版本要落到磁盘上的全部文件。
     *
     * 一次请求拿到，不再有「下载压缩包」这一步。返回的 [ModpackManifest.kind] 是
     * [ModpackKind.FTB]，[ModpackManifest.overrideDirs] 恒为空 —— 这个来源没有压缩包，
     * 配置与实际内容都在 [ModpackManifest.files] 里。
     */
    suspend fun manifest(
        packId: String,
        versionId: String,
        strings: UiStrings = UiStringsZhCn,
    ): Outcome<ModpackManifest> =
        withContext(Dispatchers.IO) {
            val url = apiRoot() + "/public/modpack/" + packId + "/" + versionId
            val body = when (val fetched = ModpackFetch.text(STAGE_MANIFEST, url, strings)) {
                is Outcome.Ok -> fetched.value
                is Outcome.Failed -> return@withContext fetched
                Outcome.Cancelled -> return@withContext Outcome.Cancelled
            }
            val pack = detailCache[packId]
            val manifest = parseManifest(body, pack?.name ?: ("FTB " + packId), versionId, strings)
            if (manifest == null) {
                return@withContext Outcome.Failed(
                    FailureReason(
                        stage = STAGE_MANIFEST,
                        message = strings.modpackManifestUnreadable,
                        hint = strings.ftbManifestUnreadableHint,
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
     * 把版本详情响应折成 [ModpackManifest]。
     *
     * 两处容易写错的地方都收在这里：
     *
     * 1. files[].path 是**目录**且不带末尾斜杠（./mods、./config/ars_nouveau），
     *    文件名在另一个字段里，落盘路径要自己拼。个别条目 path 是 ./（根目录），
     *    这时不能拼出「/文件名」这种绝对路径。
     * 2. clientonly=false 不代表「服务端专用」—— 实测 1026 条里 1009 条是 false，
     *    那只是没写。真正该跳过的是 serveronly=true。
     */
    internal fun parseManifest(
        text: String,
        packName: String,
        versionId: String,
        strings: UiStrings = UiStringsZhCn,
    ): ModpackManifest? {
        val root = runCatching { JSON.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return null
        val files = root["files"] as? JsonArray ?: return null
        val targets = root["targets"] as? JsonArray
        val gameVersion = targetVersion(targets, "minecraft").orEmpty()
        val loader = loaderKindOf(targetName(targets, "modloader"))
        val loaderVersion = targetVersion(targets, "modloader")

        val out = ArrayList<ModpackFile>(files.size)
        var skipped = 0
        for (element in files) {
            val item = element as? JsonObject ?: continue
            if ((item["serveronly"] as? JsonPrimitive)?.contentOrNull == "true") {
                skipped++
                continue
            }
            val dir = (item["path"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val fileName = (item["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (fileName.isBlank()) continue
            val safe = ModpackMeta.safeRelativePath(joinDir(dir, fileName)) ?: continue
            val url = (item["url"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (url.isBlank()) continue
            val size = (item["size"] as? JsonPrimitive)?.longOrNull ?: -1L
            val sha1 = (item["sha1"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            val mirrors = (item["mirrors"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { m -> m.isNotBlank() } }
                .orEmpty()
            out += ModpackFile(path = safe, url = url, sha1 = sha1, size = size, mirrors = mirrors)
        }
        if (out.isEmpty()) return null

        val warnings = mutableListOf<String>()
        if (skipped > 0) warnings += strings.ftbWarnServerOnly(skipped)
        if (gameVersion.isBlank()) warnings += strings.modpackWarnNoGameVersion

        return ModpackManifest(
            kind = ModpackKind.FTB,
            name = packName,
            versionId = versionId,
            gameVersion = gameVersion,
            loader = loader,
            loaderVersion = loaderVersion,
            files = out,
            // 没有压缩包，也就没有覆盖层 —— 内容全在 files 里。
            overrideDirs = emptyList(),
            warnings = warnings,
        )
    }

    /** ./mods + a.jar → mods/a.jar；./ + a.jar → a.jar。 */
    internal fun joinDir(dir: String, fileName: String): String {
        val clean = dir.replace(SEPARATORS, "/").trim().trimEnd('/')
        val head = clean.removePrefix("./").trim('/')
        return if (head.isEmpty() || head == ".") fileName else head + "/" + fileName
    }

    private fun targetOf(targets: JsonArray?, type: String): JsonObject? =
        targets?.firstOrNull {
            val obj = it as? JsonObject ?: return@firstOrNull false
            (obj["type"] as? JsonPrimitive)?.contentOrNull == type
        } as? JsonObject

    private fun targetName(targets: JsonArray?, type: String): String? =
        (targetOf(targets, type)?.get("name") as? JsonPrimitive)?.contentOrNull

    private fun targetVersion(targets: JsonArray?, type: String): String? =
        (targetOf(targets, type)?.get("version") as? JsonPrimitive)?.contentOrNull

    /** FTB 的 targets 里 modloader 的 name 是 forge / neoforge / fabric / quilt。 */
    internal fun loaderKindOf(name: String?): LoaderKind = when (name?.trim()?.lowercase()) {
        "forge" -> LoaderKind.FORGE
        "neoforge" -> LoaderKind.NEOFORGE
        "fabric" -> LoaderKind.FABRIC
        "quilt" -> LoaderKind.QUILT
        "optifine" -> LoaderKind.OPTIFINE
        else -> LoaderKind.VANILLA
    }

    // ---------------------------------------------------------------- 包资料

    /**
     * 解析一个包的资料。
     *
     * versions 在同一个响应里（不用二次请求），但每条只给目标与时间，不给文件清单 ——
     * 那要等用户真选定了才单独拉，否则 95 个包 × 几十个版本的文件清单会一起堆在内存里。
     */
    internal fun parsePack(text: String): FtbPack? {
        val root = runCatching { JSON.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return null
        val id = (root["id"] as? JsonPrimitive)?.contentOrNull ?: return null
        val name = (root["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        if (name.isBlank()) return null

        val versions = ArrayList<ModpackRemoteVersion>()
        (root["versions"] as? JsonArray)?.forEach { element ->
            val v = element as? JsonObject ?: return@forEach
            val vid = (v["id"] as? JsonPrimitive)?.contentOrNull ?: return@forEach
            val vname = (v["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val targets = v["targets"] as? JsonArray
            // released 是 **Unix 秒**（实测 1696353509），界面按毫秒算，这里统一换过来。
            val releasedSeconds = (v["released"] as? JsonPrimitive)?.longOrNull ?: 0L
            versions += ModpackRemoteVersion(
                id = vid,
                name = vname.ifBlank { vid },
                gameVersion = targetVersion(targets, "minecraft").orEmpty(),
                loader = loaderKindOf(targetName(targets, "modloader")),
                loaderVersion = targetVersion(targets, "modloader"),
                released = releasedSeconds * 1000L,
            )
        }

        val artUrl = (root["art"] as? JsonArray)
            ?.mapNotNull { element ->
                val art = element as? JsonObject ?: return@mapNotNull null
                val url = (art["url"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                ((art["type"] as? JsonPrimitive)?.contentOrNull.orEmpty()) to url
            }
            // 封面用方形图；没有就用第一张。
            ?.let { arts -> (arts.firstOrNull { it.first == "square" } ?: arts.firstOrNull())?.second }
            .orEmpty()

        return FtbPack(
            id = id,
            name = name,
            slug = (root["slug"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            description = (root["synopsis"] as? JsonPrimitive)?.contentOrNull
                ?: (root["description"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            tags = (root["tags"] as? JsonArray)
                ?.mapNotNull { e -> ((e as? JsonObject)?.get("name") as? JsonPrimitive)?.contentOrNull }
                .orEmpty(),
            authors = (root["authors"] as? JsonArray)
                ?.mapNotNull { e -> ((e as? JsonObject)?.get("name") as? JsonPrimitive)?.contentOrNull }
                .orEmpty(),
            iconUrl = artUrl,
            installs = (root["installs"] as? JsonPrimitive)?.longOrNull
                ?: (root["plays"] as? JsonPrimitive)?.longOrNull ?: 0L,
            versions = versions,
        )
    }
}

/** FTB 平台上的一个整合包（列表与资料共用的形状）。 */
internal data class FtbPack(
    val id: String,
    val name: String,
    val slug: String,
    val description: String,
    val tags: List<String>,
    val authors: List<String>,
    val iconUrl: String,
    val installs: Long,
    val versions: List<ModpackRemoteVersion>,
) {
    /** 关键词是否命中这个包。名字、slug、简介、标签、作者都算。 */
    fun matches(word: String): Boolean =
        name.lowercase().contains(word) ||
            slug.lowercase().contains(word) ||
            description.lowercase().contains(word) ||
            tags.any { it.lowercase().contains(word) } ||
            authors.any { it.lowercase().contains(word) }

    fun toProject(): ModProject = ModProject(
        // 界面按 slug 认「正在准备哪一个」；FTB 的包有的没写 slug，退回 id。
        slug = slug.ifBlank { id },
        title = name,
        description = description,
        author = authors.firstOrNull(),
        downloads = installs,
        projectId = id,
        iconUrl = iconUrl,
    )
}
